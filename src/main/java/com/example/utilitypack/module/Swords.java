package com.example.utilitypack.module;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.entity.StaffBolt;
import com.example.utilitypack.item.sword.CrownItem;
import com.example.utilitypack.item.sword.DawnwalkerItem;
import com.example.utilitypack.item.sword.LegendSword;
import com.example.utilitypack.item.sword.NightfallItem;
import com.example.utilitypack.item.sword.TrophyItem;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModEntities;
import com.example.utilitypack.registry.ModItems;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Everything Dawnwalker and Nightfall do on the server, plus their duel. */
public class Swords {
    public static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1f, 0.78f, 0.25f), 1.2f);
    public static final DustParticleOptions PALE_GOLD = new DustParticleOptions(new Vector3f(1f, 0.95f, 0.7f), 0.8f);
    public static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.55f, 0.2f, 0.9f), 1.3f);
    public static final DustParticleOptions BLACK = new DustParticleOptions(new Vector3f(0.05f, 0.0f, 0.08f), 1.5f);

    private static final UUID REACH_ID = UUID.fromString("3f1c6a2e-8b1d-4d6e-9a51-6d2c0b7e9a10");
    private static final UUID DUEL_HP_ID = UUID.fromString("a5d0b8c4-2e71-4b9b-8c3f-1e2d4f6a7b20");
    public static final double RESONANCE_RANGE = 12;

    // ------------------------------------------------------------------ state

    private static final class Wave {
        final ServerLevel level;
        final UUID owner;
        Vec3 pos;
        final Vec3 dir, side;
        final double half;
        int ticks;
        final float damage;
        final boolean dark, umbral;
        final Set<Integer> hit = new HashSet<>();

        Wave(ServerLevel level, UUID owner, Vec3 pos, Vec3 dir, double half, int ticks, float damage, boolean dark, boolean umbral) {
            this.level = level;
            this.owner = owner;
            this.pos = pos;
            this.dir = dir;
            this.side = new Vec3(-dir.z, 0, dir.x);
            this.half = half;
            this.ticks = ticks;
            this.damage = damage;
            this.dark = dark;
            this.umbral = umbral;
        }
    }

    private record Light(ServerLevel level, BlockPos pos, long until) {}

    private record Field(ServerLevel level, UUID owner, Vec3 center, double radius, long until) {}

    private static final class Heat {
        float heat;
        long last;
    }

    /** One Dawnwalker vs Nightfall duel. */
    private static final class Duel {
        final UUID dawn, night;
        final ServerLevel level;
        final Vec3 center;
        final long start;
        boolean fighting;

        Duel(UUID dawn, UUID night, ServerLevel level, Vec3 center, long start) {
            this.dawn = dawn;
            this.night = night;
            this.level = level;
            this.center = center;
            this.start = start;
        }

        boolean has(UUID id) {
            return dawn.equals(id) || night.equals(id);
        }

        UUID other(UUID id) {
            return dawn.equals(id) ? night : dawn;
        }
    }

    private record Pending(UUID target, long time) {}

    private static final List<Wave> WAVES = new ArrayList<>();
    private static final List<Light> LIGHTS = new ArrayList<>();
    private static final List<Field> FIELDS = new ArrayList<>();
    private static final Map<UUID, Heat> HEAT = new HashMap<>();
    private static final Map<UUID, Boolean> HELD = new HashMap<>();
    private static final Map<UUID, Boolean> FULL_NOTICE = new HashMap<>();
    private static final List<Duel> DUELS = new ArrayList<>();
    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final Map<UUID, Long> CLASH_COOLDOWN = new HashMap<>();

    // ------------------------------------------------------------------ helpers

    public static boolean canHit(LivingEntity e, Player owner) {
        if (e == owner || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand) return false;
        if (e instanceof Player pl && (pl.isCreative())) return false;
        if (e instanceof OwnableEntity o && owner.getUUID().equals(o.getOwnerUUID())) return false;
        return true;
    }

    public static boolean hasHeart(Player p) {
        for (ItemStack s : p.getInventory().items) if (s.getItem() instanceof TrophyItem t && t.heart()) return true;
        return p.getOffhandItem().getItem() instanceof TrophyItem t && t.heart();
    }

    private static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    private static void ring(ServerLevel l, ParticleOptions p, Vec3 c, double r, int n, double dy) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            l.sendParticles(p, c.x + Math.cos(a) * r, c.y + dy, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    private static Vec3 flatLook(Player p) {
        Vec3 l = p.getLookAngle();
        Vec3 f = new Vec3(l.x, 0, l.z);
        return f.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : f.normalize();
    }

    // ------------------------------------------------------------------ per-tick sword upkeep

    /** Called from LegendSword.inventoryTick on the server. */
    public static void tickSword(ServerPlayer p, ItemStack stack, LegendSword sword, boolean held) {
        long now = p.level().getGameTime();
        // the duel lock only holds while that duel is running
        if (LegendSword.inDuel(stack) && duelOf(p.getUUID()) == null) {
            stack.getOrCreateTag().remove("Duel");
            stack.getOrCreateTag().remove("Awake");
            LegendSword.setEnergy(stack, 0);
        }
        int awake = LegendSword.awake(stack);
        if (awake > 0 && !LegendSword.inDuel(stack)) {
            awake--;
            if (awake == 0) {
                stack.getOrCreateTag().remove("Awake");
                LegendSword.setEnergy(stack, 0);
                sound(p.serverLevel(), p.position(), sword.dawn() ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), 1f, sword.dawn() ? 1.4f : 0.7f);
            } else if (awake % 10 == 0) {
                stack.getOrCreateTag().putInt("Awake", awake);
                LegendSword.setEnergy(stack, (int) Math.ceil((double) awake * LegendSword.MAX / ultimateTicks(p, sword, stack)));
            } else {
                stack.getOrCreateTag().putInt("Awake", awake); // cheap: equipment only resyncs on visible change
            }
            return;
        }
        if (!held) return;
        // First Light: Dawnwalker charges just from being held
        if (sword instanceof DawnwalkerItem && now % (com.example.utilitypack.item.sword.RegaliaArmor.fullSet(p) == 1 ? 5 : hasHeart(p) ? 6 : 8) == 0 && LegendSword.energy(stack) < LegendSword.MAX) {
            LegendSword.setEnergy(stack, LegendSword.energy(stack) + 1);
        }
        boolean full = LegendSword.energy(stack) >= LegendSword.MAX;
        if (full && !Boolean.TRUE.equals(FULL_NOTICE.get(p.getUUID()))) {
            p.displayClientMessage(Component.literal(sword.dawn() ? "\u2600 Solstice ready - press " : "\u263D Eternal Night ready - press ")
                    .append(Component.keybind("key.utilitypack.sword_ultimate")).withStyle(sword.dawn() ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE), true);
            sound(p.serverLevel(), p.position(), sword.dawn() ? ModSounds.DAWN_HIT.get() : ModSounds.NIGHT_SWING.get(), 0.7f, 1.6f);
        }
        FULL_NOTICE.put(p.getUUID(), full);
    }

    private static int ultimateTicks(Player p, LegendSword sword, ItemStack stack) {
        int t = sword.ultimateTicks();
        if (hasHeart(p)) t = t * 5 / 4;
        if (sword instanceof NightfallItem && LegendSword.flag(stack, "Radiant")) t += 100;
        return t;
    }

    private static void addEnergy(Player p, ItemStack stack, int amount) {
        if (LegendSword.isAwake(stack)) return;
        if (hasHeart(p)) amount = Math.round(amount * 1.25f);
        int set = com.example.utilitypack.item.sword.RegaliaArmor.fullSet(p);
        if ((set == 1 && stack.getItem() instanceof DawnwalkerItem) || (set == 2 && stack.getItem() instanceof NightfallItem)) amount = Math.round(amount * 1.5f);
        LegendSword.setEnergy(stack, LegendSword.energy(stack) + amount);
    }

    // ------------------------------------------------------------------ Dawnwalker

    public static boolean sunrise(ServerPlayer p, ItemStack stack) {
        boolean awake = LegendSword.isAwake(stack);
        if (p.getCooldowns().isOnCooldown(stack.getItem())) return false;
        if (!awake && LegendSword.energy(stack) < 5) {
            p.displayClientMessage(Component.literal("Not enough Dawn").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (!awake) LegendSword.setEnergy(stack, LegendSword.energy(stack) - 5);
        // spamming it weakens it: each quick cast in a row costs 20% (down to 40%)
        long now = p.level().getGameTime();
        Heat h = HEAT.computeIfAbsent(p.getUUID(), k -> new Heat());
        h.heat = Math.max(0, h.heat - (now - h.last) / 20f);
        float mult = com.example.utilitypack.item.sword.RegaliaArmor.fullSet(p) == 1 ? 1f : Math.max(0.4f, 1f - 0.2f * h.heat);
        h.heat += 1;
        h.last = now;
        float dmg = (awake ? 8f : 6f) * mult;
        Vec3 dir = flatLook(p);
        Vec3 start = p.position().add(0, 0.9, 0).add(dir.scale(0.8));
        WAVES.add(new Wave(p.serverLevel(), p.getUUID(), start, dir, awake ? 2.2 : 1.6, 14, dmg, false, LegendSword.flag(stack, "Umbral")));
        sound(p.serverLevel(), p.position(), ModSounds.DAWN_SUNRISE.get(), 1f, 0.9f + p.getRandom().nextFloat() * 0.2f + (1 - mult) * 0.3f);
        p.getCooldowns().addCooldown(stack.getItem(), 8);
        return true;
    }

    public static boolean daybreak(ServerPlayer p, ItemStack stack) {
        boolean awake = LegendSword.isAwake(stack);
        if (p.getCooldowns().isOnCooldown(stack.getItem())) return false;
        int e = awake ? LegendSword.MAX : LegendSword.energy(stack);
        if (e < 40) {
            p.displayClientMessage(Component.literal("Daybreak needs 40 Dawn").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (!awake) LegendSword.setEnergy(stack, e / 4); // consumes most of it
        ServerLevel l = p.serverLevel();
        double radius = 4 + e * 0.04;           // 5.6 .. 8 blocks
        float damage = 3f + e * 0.07f;          // 5.8 .. 10
        Vec3 c = p.position();
        boolean umbral = LegendSword.flag(stack, "Umbral");
        for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius), x -> canHit(x, p))) {
            double d = t.distanceTo(p);
            if (d > radius) continue;
            if (t.hurt(CombatStaffs.magic(l, p, p), damage)) {
                Vec3 away = t.position().subtract(c);
                away = new Vec3(away.x, 0, away.z);
                if (away.lengthSqr() > 1e-4) away = away.normalize();
                t.knockback(1.6 * (1 - d / radius) + 0.5, -away.x, -away.z);
                t.setDeltaMovement(t.getDeltaMovement().add(0, 0.45, 0));
                t.hurtMarked = true;
                if (umbral) t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
            }
        }
        for (int r = 1; r <= (int) radius; r++) ring(l, r % 2 == 0 ? GOLD : PALE_GOLD, c, r, 10 + r * 6, 0.2);
        l.sendParticles(ParticleTypes.FLASH, c.x, c.y + 1, c.z, 2, 0, 0, 0, 0);
        l.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1, c.z, 80, 0.4, 0.4, 0.4, 0.45);
        sound(l, c, ModSounds.DAWN_DAYBREAK.get(), 2f, 1f);
        // a bright flash for everyone nearby, strongest at the centre
        for (ServerPlayer o : l.players()) {
            double d = o.distanceTo(p);
            if (d < 32) Net.toPlayer(o, new Net.SwordFx((byte) 0, (float) (1 - d / 32)));
        }
        p.getCooldowns().addCooldown(stack.getItem(), awake ? 100 : 200);
        return true;
    }

    // ------------------------------------------------------------------ Nightfall

    public static boolean eclipse(ServerPlayer p, ItemStack stack) {
        if (p.getCooldowns().isOnCooldown(stack.getItem())) return false;
        boolean awake = LegendSword.isAwake(stack);
        ServerLevel l = p.serverLevel();
        StaffBolt orb = new StaffBolt(ModEntities.ECLIPSE_ORB.get(), p, l);
        Vec3 eye = p.getEyePosition();
        orb.setPos(eye.x, eye.y - 0.25, eye.z);
        orb.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, 1.5f, 0f);
        if (awake) orb.getPersistentData().putBoolean("Big", true);
        if (LegendSword.flag(stack, "Radiant")) orb.getPersistentData().putBoolean("Radiant", true);
        l.addFreshEntity(orb);
        sound(l, p.position(), ModSounds.NIGHT_ECLIPSE.get(), 1f, 0.9f + p.getRandom().nextFloat() * 0.2f);
        p.getCooldowns().addCooldown(stack.getItem(), awake ? 20 : 50);
        return true;
    }

    /** Called by the Eclipse orb when it hits something. */
    public static void eclipseHit(ServerLevel l, Entity orb, Entity owner, LivingEntity t) {
        boolean big = orb.getPersistentData().getBoolean("Big");
        if (t.hurt(CombatStaffs.magic(l, orb, owner), big ? 9f : 6f)) {
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, big ? 1 : 0));
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
            if (owner instanceof Player p) {
                ItemStack s = p.getMainHandItem();
                if (s.getItem() instanceof NightfallItem) addEnergy(p, s, 4);
                if (orb.getPersistentData().getBoolean("Radiant")) p.heal(2f);
            }
        }
        l.sendParticles(BLACK, t.getX(), t.getY(0.5), t.getZ(), 25, 0.4, 0.5, 0.4, 0);
        l.sendParticles(ParticleTypes.REVERSE_PORTAL, t.getX(), t.getY(0.5), t.getZ(), 20, 0.3, 0.4, 0.3, 0.1);
        sound(l, t.position(), SoundEvents.WARDEN_SONIC_BOOM, 0.4f, 1.8f);
    }

    public static boolean eventide(ServerPlayer p, ItemStack stack) {
        if (p.getCooldowns().isOnCooldown(stack.getItem())) return false;
        boolean awake = LegendSword.isAwake(stack);
        ServerLevel l = p.serverLevel();
        // centred where you look, up to 10 blocks away
        Vec3 eye = p.getEyePosition();
        var hit = l.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(p.getLookAngle().scale(10)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        Vec3 c = hit.getLocation();
        FIELDS.add(new Field(l, p.getUUID(), c, awake ? 9 : 6, l.getGameTime() + 120));
        sound(l, c, ModSounds.NIGHT_EVENTIDE.get(), 1.5f, 1f);
        p.getCooldowns().addCooldown(stack.getItem(), awake ? 200 : 360);
        return true;
    }

    // ------------------------------------------------------------------ ultimates

    /** The ultimate key. */
    public static void ultimate(ServerPlayer p) {
        ItemStack stack = p.getMainHandItem();
        if (stack.getItem() instanceof com.example.utilitypack.item.sword.ChronosItem) {
            Chronos.ultimate(p);
            return;
        }
        if (!(stack.getItem() instanceof LegendSword sword)) return;
        if (LegendSword.isAwake(stack)) return;
        if (LegendSword.energy(stack) < LegendSword.MAX) {
            p.displayClientMessage(Component.literal(sword.energyName() + " " + LegendSword.energy(stack) + "/" + LegendSword.MAX)
                    .withStyle(ChatFormatting.GRAY), true);
            return;
        }
        int ticks = ultimateTicks(p, sword, stack);
        stack.getOrCreateTag().putInt("Awake", ticks);
        ServerLevel l = p.serverLevel();
        Vec3 c = p.position();
        if (sword.dawn()) {
            sound(l, c, ModSounds.DAWN_SOLSTICE.get(), 2f, 1f);
            l.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1, c.z, 120, 0.3, 1.2, 0.3, 0.3);
            for (int r = 1; r <= 4; r++) ring(l, GOLD, c, r, 16 + r * 6, 0.1);
            p.displayClientMessage(Component.literal("\u2600 SOLSTICE").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        } else {
            sound(l, c, ModSounds.NIGHT_ULTIMATE.get(), 3f, 1f);
            l.sendParticles(BLACK, c.x, c.y + 1, c.z, 150, 2.5, 1.5, 2.5, 0);
            l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 1, c.z, 120, 1.5, 1.5, 1.5, 0.3);
            p.displayClientMessage(Component.literal("\u263D ETERNAL NIGHT").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD), true);
        }
    }

    // ------------------------------------------------------------------ events

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof LegendSword sword)) return;
        ServerLevel l = p.serverLevel();
        Entity target = event.getTarget();

        // the two blades meeting: intercept and maybe start the duel
        if (target instanceof ServerPlayer tp && !com.example.utilitypack.world.Underthrone.is(l) && counterpart(stack, tp.getMainHandItem()) && duelOf(p.getUUID()) == null
                && duelOf(tp.getUUID()) == null && p.distanceTo(tp) <= RESONANCE_RANGE) {
            if (intercept(p, tp)) {
                event.setCanceled(true);
                return;
            }
        }

        float strength = p.getAttackStrengthScale(0.5f);
        Vec3 dir = flatLook(p);
        Vec3 c = p.position().add(0, 1.1, 0);
        // a crescent of particles where the blade went
        for (int i = -4; i <= 4; i++) {
            double a = i * 0.22;
            Vec3 d = new Vec3(dir.x * Math.cos(a) - dir.z * Math.sin(a), 0, dir.x * Math.sin(a) + dir.z * Math.cos(a));
            Vec3 q = c.add(d.scale(1.8)).add(0, i * 0.06, 0);
            l.sendParticles(sword.dawn() ? GOLD : VIOLET, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
        sound(l, p.position(), sword.dawn() ? ModSounds.DAWN_SWING.get() : ModSounds.NIGHT_SWING.get(), 0.8f, 0.9f + p.getRandom().nextFloat() * 0.25f);
        if (target instanceof LivingEntity le && le.isAlive()) {
            if (sword.dawn()) {
                addEnergy(p, stack, 3);
                sound(l, le.position(), ModSounds.DAWN_HIT.get(), 0.7f, 0.9f + p.getRandom().nextFloat() * 0.3f);
            } else {
                addEnergy(p, stack, strength > 0.9f ? 8 : 3);
            }
        }
        if (!LegendSword.isAwake(stack) || strength < 0.8f) return;
        if (sword.dawn()) {
            // Solstice: three seeking motes of light
            for (int i = -1; i <= 1; i++) {
                StaffBolt b = new StaffBolt(ModEntities.SUN_BOLT.get(), p, l);
                Vec3 eye = p.getEyePosition();
                b.setPos(eye.x, eye.y - 0.3, eye.z);
                b.shootFromRotation(p, p.getXRot() - 4, p.getYRot() + i * 14, 0f, 1.3f, 0f);
                l.addFreshEntity(b);
            }
        } else {
            // Eternal Night: a wave of darkness rolls out
            WAVES.add(new Wave(l, p.getUUID(), p.position().add(0, 0.9, 0).add(dir.scale(1.2)), dir, 2.4, 9, 5f, true, false));
            sound(l, p.position(), ModSounds.NIGHT_WAVE.get(), 1f, 0.9f + p.getRandom().nextFloat() * 0.2f);
        }
    }

    @SubscribeEvent
    public void onHurt(LivingHurtEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof Player p) || event.getSource().getEntity() != p) return;
        ItemStack s = p.getMainHandItem();
        if (s.getItem() instanceof NightfallItem && com.example.utilitypack.item.sword.RegaliaArmor.fullSet(p) == 2) p.heal(event.getAmount() * 0.1f);
        if (!(s.getItem() instanceof LegendSword sword) || !LegendSword.isAwake(s)) return;
        event.setAmount(event.getAmount() + (sword.dawn() ? 2f : 4f));
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        ServerLevel l = p.serverLevel();
        long now = l.getGameTime();
        ItemStack main = p.getMainHandItem();
        boolean legend = main.getItem() instanceof LegendSword;
        boolean dawn = main.getItem() instanceof DawnwalkerItem;

        // equip: the blade forms from light (or shadow)
        boolean was = Boolean.TRUE.equals(HELD.get(p.getUUID()));
        if (legend && !was) {
            Vec3 h = p.getEyePosition().add(flatLook(p).scale(0.5)).add(0, -0.5, 0);
            l.sendParticles(dawn ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL, h.x, h.y, h.z, 25, 0.25, 0.4, 0.25, 0.05);
            l.sendParticles(dawn ? GOLD : VIOLET, h.x, h.y, h.z, 15, 0.3, 0.5, 0.3, 0);
            sound(l, p.position(), dawn ? ModSounds.DAWN_EQUIP.get() : ModSounds.NIGHT_EQUIP.get(), 0.8f, 1f);
        }
        HELD.put(p.getUUID(), legend);

        // Eternal Night reach
        AttributeInstance reach = p.getAttribute(ForgeMod.ENTITY_REACH.get());
        boolean big = legend && !dawn && LegendSword.isAwake(main);
        if (reach != null) {
            boolean has = reach.getModifier(REACH_ID) != null;
            if (big && !has) reach.addTransientModifier(new AttributeModifier(REACH_ID, "Void greatsword", 1.5, AttributeModifier.Operation.ADDITION));
            if (!big && has) reach.removeModifier(REACH_ID);
        }

        // awakened ambience
        if (legend && LegendSword.isAwake(main) && now % 3 == 0) {
            if (dawn) {
                double a = now * 0.15;
                for (int i = 0; i < 2; i++) {
                    double b = a + i * Math.PI;
                    l.sendParticles(GOLD, p.getX() + Math.cos(b) * 1.1, p.getY() + 1.0 + Math.sin(now * 0.1 + i) * 0.3, p.getZ() + Math.sin(b) * 1.1, 1, 0, 0, 0, 0);
                }
            } else {
                l.sendParticles(BLACK, p.getX(), p.getY() + 0.2, p.getZ(), 4, 1.2, 0.1, 1.2, 0);
                l.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 2, 0.6, 0.8, 0.6, 0.02);
            }
        }

        // Dawnguard / Duskborne full-set effects
        int set = com.example.utilitypack.item.sword.RegaliaArmor.fullSet(p);
        if (set == 1) {
            p.removeEffect(MobEffects.BLINDNESS);
            p.removeEffect(MobEffects.DARKNESS);
            if (now % 5 == 0) l.sendParticles(PALE_GOLD, p.getX(), p.getY() + 0.1, p.getZ(), 1, 0.3, 0, 0.3, 0);
        } else if (set == 2) {
            p.removeEffect(MobEffects.WITHER);
            p.removeEffect(MobEffects.DARKNESS);
            if (now % 40 == 0) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
            if (now % 4 == 0) l.sendParticles(BLACK, p.getX(), p.getY() + 0.1, p.getZ(), 1, 0.3, 0, 0.3, 0);
        }

        // crown auras
        if (now % 4 == 0 && p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem() instanceof CrownItem crown && !p.isInvisible()) {
            double a = now * 0.08;
            for (int i = 0; i < 3; i++) {
                double b = a + i * Math.PI * 2 / 3;
                double x = p.getX() + Math.cos(b) * 0.55, z = p.getZ() + Math.sin(b) * 0.55, y = p.getY() + p.getBbHeight() + 0.25;
                if (crown.solar()) {
                    l.sendParticles(GOLD, x, y, z, 1, 0, 0, 0, 0);
                    if (i == 0) l.sendParticles(ParticleTypes.END_ROD, x, y, z, 1, 0, 0.02, 0, 0.01);
                } else {
                    l.sendParticles(VIOLET, x, y, z, 1, 0, 0, 0, 0);
                    if (i == 0) l.sendParticles(ParticleTypes.SQUID_INK, x, y, z, 1, 0, 0, 0, 0.005);
                }
            }
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        tickWaves(server);
        tickFields(server);
        tickLights();
        tickDuels(server);
        long now = server.overworld().getGameTime();
        PENDING.values().removeIf(pd -> now - pd.time() > 30);
    }

    private static void tickWaves(MinecraftServer server) {
        Iterator<Wave> it = WAVES.iterator();
        while (it.hasNext()) {
            Wave w = it.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(w.owner);
            if (owner == null || owner.level() != w.level || --w.ticks < 0) {
                it.remove();
                continue;
            }
            boolean blocked = false;
            for (int sub = 0; sub < 3 && !blocked; sub++) {
                w.pos = w.pos.add(w.dir.scale(0.4));
                BlockPos bp = BlockPos.containing(w.pos);
                if (!w.level.getBlockState(bp).getCollisionShape(w.level, bp).isEmpty()) {
                    blocked = true;
                    break;
                }
                Vec3 a = w.pos.add(w.side.scale(w.half)), b = w.pos.subtract(w.side.scale(w.half));
                AABB box = new AABB(a, b).inflate(0.3, 0.8, 0.3);
                for (LivingEntity t : w.level.getEntitiesOfClass(LivingEntity.class, box, x -> canHit(x, owner))) {
                    if (!w.hit.add(t.getId())) continue;
                    if (t.hurt(CombatStaffs.magic(w.level, owner, owner), w.damage)) {
                        t.knockback(0.5, -w.dir.x, -w.dir.z);
                        t.hurtMarked = true;
                        if (w.dark) t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
                        if (w.umbral) t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
                    }
                }
            }
            // the crescent itself
            int n = (int) (w.half * 7);
            for (int i = -n; i <= n; i++) {
                double f = (double) i / n;
                Vec3 q = w.pos.add(w.side.scale(f * w.half)).add(w.dir.scale(-0.5 * f * f));
                if (w.dark) {
                    w.level.sendParticles(i % 2 == 0 ? BLACK : VIOLET, q.x, q.y, q.z, 1, 0, 0.05, 0, 0);
                } else {
                    w.level.sendParticles(i % 2 == 0 ? GOLD : PALE_GOLD, q.x, q.y, q.z, 1, 0, 0.05, 0, 0);
                }
            }
            if (w.dark) w.level.sendParticles(ParticleTypes.SQUID_INK, w.pos.x, w.pos.y, w.pos.z, 2, w.half * 0.4, 0.1, w.half * 0.4, 0);
            else {
                w.level.sendParticles(ParticleTypes.END_ROD, w.pos.x, w.pos.y, w.pos.z, 2, w.half * 0.4, 0.1, w.half * 0.4, 0.01);
                // the trail of light it leaves behind
                if (w.ticks % 2 == 0) placeLight(w.level, BlockPos.containing(w.pos));
            }
            if (blocked) {
                w.level.sendParticles(w.dark ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.END_ROD, w.pos.x, w.pos.y, w.pos.z, 15, 0.3, 0.3, 0.3, 0.1);
                it.remove();
            }
        }
    }

    private static void placeLight(ServerLevel l, BlockPos pos) {
        if (!l.getBlockState(pos).isAir()) return;
        l.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13), 3);
        LIGHTS.add(new Light(l, pos, l.getGameTime() + 50));
    }

    private static void tickLights() {
        LIGHTS.removeIf(li -> {
            if (li.level().getGameTime() < li.until()) return false;
            clearLight(li);
            return true;
        });
    }

    private static void clearLight(Light li) {
        BlockState s = li.level().getBlockState(li.pos());
        if (s.is(Blocks.LIGHT)) li.level().setBlock(li.pos(), Blocks.AIR.defaultBlockState(), 3);
    }

    private static void tickFields(MinecraftServer server) {
        FIELDS.removeIf(f -> {
            long now = f.level().getGameTime();
            if (now > f.until()) return true;
            ServerPlayer owner = server.getPlayerList().getPlayer(f.owner());
            if (owner == null) return true;
            Vec3 c = f.center();
            for (LivingEntity t : f.level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(f.radius()), x -> canHit(x, owner))) {
                Vec3 to = c.subtract(t.position());
                double d = to.length();
                if (d > f.radius()) continue;
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 1, false, false));
                if (d > 0.8) {
                    Vec3 pull = to.normalize().scale(0.09);
                    t.setDeltaMovement(t.getDeltaMovement().add(pull.x, 0, pull.z));
                    t.hurtMarked = true;
                }
            }
            // a swirling disc of darkness
            double a = now * 0.25;
            for (int arm = 0; arm < 3; arm++) {
                for (int k = 1; k <= 6; k++) {
                    double r = f.radius() * k / 6;
                    double b = a + arm * Math.PI * 2 / 3 + k * 0.45;
                    f.level().sendParticles(k % 2 == 0 ? VIOLET : BLACK, c.x + Math.cos(b) * r, c.y + 0.15, c.z + Math.sin(b) * r, 1, 0, 0, 0, 0);
                }
            }
            if (now % 4 == 0) ring(f.level(), VIOLET, c, f.radius(), 28, 0.15);
            f.level().sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 0.5, c.z, 3, 0.3, 0.3, 0.3, 0.05);
            return false;
        });
    }

    // ------------------------------------------------------------------ the duel

    private static boolean counterpart(ItemStack a, ItemStack b) {
        return (a.getItem() instanceof DawnwalkerItem && b.getItem() instanceof NightfallItem)
                || (a.getItem() instanceof NightfallItem && b.getItem() instanceof DawnwalkerItem);
    }

    private static Duel duelOf(UUID id) {
        for (Duel d : DUELS) if (d.has(id)) return d;
        return null;
    }

    public static boolean dueling(Player p) {
        return duelOf(p.getUUID()) != null;
    }

    /**
     * First strike between the counterparts is caught by the blades themselves. If the other
     * strikes back within 1.5 s, they collide and the duel starts. Returns true to cancel the hit.
     */
    private static boolean intercept(ServerPlayer a, ServerPlayer b) {
        long now = a.level().getGameTime();
        Pending theirs = PENDING.get(b.getUUID());
        if (theirs != null && theirs.target().equals(a.getUUID()) && now - theirs.time() <= 30) {
            PENDING.remove(b.getUUID());
            collide(a, b);
            return true;
        }
        Long cd = CLASH_COOLDOWN.get(a.getUUID());
        if (cd != null && now < cd) return false;
        PENDING.put(a.getUUID(), new Pending(b.getUUID(), now));
        CLASH_COOLDOWN.put(a.getUUID(), now + 200);
        ServerLevel l = a.serverLevel();
        Vec3 mid = a.getEyePosition().add(b.getEyePosition()).scale(0.5);
        l.sendParticles(ParticleTypes.FLASH, mid.x, mid.y, mid.z, 1, 0, 0, 0, 0);
        l.sendParticles(ParticleTypes.END_ROD, mid.x, mid.y, mid.z, 12, 0.1, 0.1, 0.1, 0.2);
        l.sendParticles(VIOLET, mid.x, mid.y, mid.z, 12, 0.2, 0.2, 0.2, 0);
        sound(l, mid, ModSounds.DAWN_HIT.get(), 1.2f, 0.5f);
        sound(l, mid, SoundEvents.ANVIL_LAND, 0.4f, 1.6f);
        b.displayClientMessage(Component.literal("The blades recognize each other... strike back to answer.")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
        a.displayClientMessage(Component.literal("Your blade stops itself.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
        return true;
    }

    private static void collide(ServerPlayer a, ServerPlayer b) {
        ServerPlayer dawn = a.getMainHandItem().getItem() instanceof DawnwalkerItem ? a : b;
        ServerPlayer night = dawn == a ? b : a;
        ServerLevel l = a.serverLevel();
        Vec3 center = a.position().add(b.position()).scale(0.5);
        Duel d = new Duel(dawn.getUUID(), night.getUUID(), l, center, l.getGameTime());
        DUELS.add(d);
        // both thrown apart
        for (ServerPlayer p : new ServerPlayer[]{a, b}) {
            Vec3 away = p.position().subtract(center);
            away = new Vec3(away.x, 0, away.z);
            away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
            p.setDeltaMovement(away.scale(1.6).add(0, 0.55, 0));
            p.hurtMarked = true;
        }
        Vec3 mid = center.add(0, 1.2, 0);
        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, mid.x, mid.y, mid.z, 1, 0, 0, 0, 0);
        l.sendParticles(ParticleTypes.END_ROD, mid.x, mid.y, mid.z, 80, 0.2, 0.2, 0.2, 0.6);
        l.sendParticles(ParticleTypes.REVERSE_PORTAL, mid.x, mid.y, mid.z, 80, 0.2, 0.2, 0.2, 0.6);
        sound(l, mid, ModSounds.DUEL_CLASH.get(), 4f, 1f);
        broadcastDuel(d, (byte) 1);
        for (ServerPlayer p : new ServerPlayer[]{a, b}) {
            title(p, Component.literal("\u2600 \u2694 \u263D").withStyle(ChatFormatting.WHITE),
                    Component.literal("The ancient counterparts collide").withStyle(ChatFormatting.GRAY), 10, 50, 10);
        }
    }

    private static void title(ServerPlayer p, Component title, Component sub, int in, int stay, int out) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    /** Tell everyone within 128 blocks about the duel: 1 = collision, 2 = fighting, 0 = over. */
    private static void broadcastDuel(Duel d, byte phase) {
        for (ServerPlayer o : d.level.players()) {
            if (o.position().distanceTo(d.center) < 128 || d.has(o.getUUID()))
                Net.toPlayer(o, new Net.DuelState(phase, d.center.x, d.center.y, d.center.z));
        }
    }

    private static void tickDuels(MinecraftServer server) {
        for (Duel d : new ArrayList<>(DUELS)) {
            ServerPlayer dawn = server.getPlayerList().getPlayer(d.dawn), night = server.getPlayerList().getPlayer(d.night);
            if (dawn == null || night == null) {
                // someone left: the one who stayed wins
                end(server, d, dawn != null ? dawn : night, dawn != null ? d.night : d.dawn);
                continue;
            }
            long now = d.level.getGameTime();
            if (!d.fighting && now - d.start >= 60) {
                d.fighting = true;
                for (ServerPlayer p : new ServerPlayer[]{dawn, night}) {
                    AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
                    if (hp != null && hp.getModifier(DUEL_HP_ID) == null)
                        hp.addTransientModifier(new AttributeModifier(DUEL_HP_ID, "Duel", 20, AttributeModifier.Operation.ADDITION));
                    p.setHealth(p.getMaxHealth());
                    lockSword(p);
                    title(p, Component.literal("FIGHT TO THE DEATH").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                            Component.literal("No regeneration. Only one walks away.").withStyle(ChatFormatting.GRAY), 5, 40, 10);
                }
                sound(d.level, d.center, ModSounds.DAWN_SOLSTICE.get(), 3f, 1f);
                sound(d.level, d.center, ModSounds.NIGHT_ULTIMATE.get(), 3f, 1f);
                broadcastDuel(d, (byte) 2);
            }
            if (d.fighting) {
                // keep the forms locked even if they swap away and back
                if (now % 20 == 0) {
                    lockSword(dawn);
                    lockSword(night);
                    broadcastDuel(d, (byte) 2); // late arrivals see it too
                }
                // the eclipse between them
                Vec3 mid = dawn.position().add(night.position()).scale(0.5).add(0, 6, 0);
                if (now % 2 == 0) {
                    double a = now * 0.1;
                    for (int i = 0; i < 6; i++) {
                        double b = a + i * Math.PI / 3;
                        d.level.sendParticles(i % 2 == 0 ? GOLD : VIOLET, mid.x + Math.cos(b) * 2.5, mid.y + Math.sin(b) * 2.5, mid.z, 1, 0, 0, 0, 0);
                    }
                }
            }
        }
    }

    private static void lockSword(ServerPlayer p) {
        for (ItemStack s : p.getInventory().items) {
            if (s.getItem() instanceof LegendSword) {
                s.getOrCreateTag().putBoolean("Duel", true);
                LegendSword.setEnergy(s, LegendSword.MAX);
            }
        }
    }

    @SubscribeEvent
    public void onHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            Duel d = duelOf(p.getUUID());
            if (d != null && d.fighting) event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer loser)) return;
        Duel d = duelOf(loser.getUUID());
        if (d == null) return;
        ServerPlayer winner = loser.server.getPlayerList().getPlayer(d.other(loser.getUUID()));
        end(loser.server, d, winner, loser.getUUID());
    }

    private static void end(MinecraftServer server, Duel d, ServerPlayer winner, UUID loserId) {
        DUELS.remove(d);
        broadcastDuel(d, (byte) 0);
        ServerPlayer loser = server.getPlayerList().getPlayer(loserId);
        for (ServerPlayer p : new ServerPlayer[]{winner, loser}) {
            if (p == null) continue;
            AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) hp.removeModifier(DUEL_HP_ID);
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
            for (ItemStack s : p.getInventory().items) {
                if (s.getItem() instanceof LegendSword && s.hasTag()) {
                    s.getTag().remove("Duel");
                    s.getTag().remove("Awake");
                    LegendSword.setEnergy(s, 0);
                }
            }
        }
        if (winner == null || !d.fighting) return; // left during the collision: no prize
        boolean dawnWon = winner.getUUID().equals(d.dawn);
        reward(winner, dawnWon);
        sound(d.level, winner.position(), ModSounds.DUEL_WIN.get(), 3f, 1f);
        Component msg = Component.literal(dawnWon ? "\u2600 " : "\u263D ").append(winner.getDisplayName())
                .append(Component.literal(dawnWon ? " is the Last Sovereign. One light remains." : " is the Last Sovereign. One darkness remains."))
                .withStyle(dawnWon ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE);
        server.getPlayerList().broadcastSystemMessage(msg, false);
        title(winner, Component.literal("THE LAST SOVEREIGN").withStyle(dawnWon ? ChatFormatting.GOLD : ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD),
                Component.literal(dawnWon ? "One light remains." : "One darkness remains.").withStyle(ChatFormatting.GRAY), 10, 70, 20);
    }

    private static void reward(ServerPlayer winner, boolean dawnWon) {
        ItemStack[] prizes = dawnWon
                ? new ItemStack[]{new ItemStack(ModItems.HEART_OF_DUSK.get()), new ItemStack(ModItems.SOLAR_CROWN.get()), new ItemStack(ModItems.UMBRAL_ESSENCE.get())}
                : new ItemStack[]{new ItemStack(ModItems.HEART_OF_DAWN.get()), new ItemStack(ModItems.VOID_CROWN.get()), new ItemStack(ModItems.RADIANT_ESSENCE.get())};
        for (ItemStack s : prizes) {
            if (!winner.getInventory().add(s)) winner.drop(s, false);
        }
        Advancement adv = winner.server.getAdvancements().getAdvancement(
                new ResourceLocation(UtilityPack.MODID, dawnWon ? "last_sovereign_dawn" : "last_sovereign_night"));
        if (adv != null) winner.getAdvancements().award(adv, "won");
    }

    // ------------------------------------------------------------------ cleanup

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        HEAT.remove(id);
        HELD.remove(id);
        FULL_NOTICE.remove(id);
        PENDING.remove(id);
        CLASH_COOLDOWN.remove(id);
        // a duel with them in it is settled by tickDuels on the next tick
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        for (Light li : LIGHTS) clearLight(li);
        LIGHTS.clear();
        WAVES.clear();
        FIELDS.clear();
        DUELS.clear();
        PENDING.clear();
        CLASH_COOLDOWN.clear();
        HEAT.clear();
        HELD.clear();
        FULL_NOTICE.clear();
    }
}
