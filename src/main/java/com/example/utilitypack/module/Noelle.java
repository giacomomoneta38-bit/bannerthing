package com.example.utilitypack.module;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.entity.IceCoffin;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModEntities;
import com.example.utilitypack.registry.ModItems;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Noelle's magic.
 * Ice Shock: a quick freezing hit on what you look at.
 * Snowgrave: hold on one target for 10 s. They're locked in place while the storm plays out, then take
 * 75 % of their max health + 50 hearts and end up sealed in a block of ice.
 */
public class Noelle {
    public static final ResourceKey<DamageType> SNOWGRAVE =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UtilityPack.MODID, "snowgrave"));
    public static final ResourceKey<DamageType> ICE_SHOCK =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UtilityPack.MODID, "ice_shock"));

    public static final int TAP = 8;            // released before this = Ice Shock
    public static final int LOCK = 200;         // 10 s on the target
    private static final int HIT_AT = 96;       // the storm's peak (snowgrave.ogg is 5.1 s)
    private static final int HELD_AFTER = 60;   // a survivor stays frozen in the ice this long
    private static final double RANGE = 32;

    private record Aim(int targetId, int ticks, int lost) {}

    private static final class Grave {
        final ServerLevel level;
        final LivingEntity victim;
        final UUID caster;
        final Vec3 at;
        final boolean hadNoAi;
        int t;
        IceCoffin coffin;

        Grave(ServerLevel level, LivingEntity victim, ServerPlayer caster) {
            this.level = level;
            this.victim = victim;
            this.caster = caster.getUUID();
            this.at = victim.position();
            this.hadNoAi = victim instanceof Mob m && m.isNoAi();
        }
    }

    private static final Map<UUID, Aim> AIMING = new HashMap<>();
    private static final List<Grave> GRAVES = new ArrayList<>();

    // ------------------------------------------------------------------ Ice Shock

    public static void iceShock(ServerPlayer p) {
        if (p.getCooldowns().isOnCooldown(ModItems.NOELLE.get())) return;
        LivingEntity t = lookedAt(p);
        ServerLevel l = p.serverLevel();
        p.getCooldowns().addCooldown(ModItems.NOELLE.get(), 14);
        if (t == null) {
            Vec3 e = p.getEyePosition().add(p.getLookAngle().scale(2));
            l.sendParticles(ParticleTypes.SNOWFLAKE, e.x, e.y, e.z, 8, 0.2, 0.2, 0.2, 0.02);
            return;
        }
        Vec3 c = t.getBoundingBox().getCenter();
        l.playSound(null, c.x, c.y, c.z, ModSounds.ICE_SHOCK.get(), SoundSource.PLAYERS, 1.6f, 1f);
        // three shards close in on the target
        for (int i = 0; i < 3; i++) {
            double a = i * Math.PI * 2 / 3;
            l.sendParticles(ParticleTypes.SNOWFLAKE, c.x + Math.cos(a) * 0.9, c.y + 0.4, c.z + Math.sin(a) * 0.9, 12, 0.1, 0.1, 0.1, 0.04);
        }
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), c.x, c.y, c.z, 30, 0.3, 0.4, 0.3, 0.1);
        l.sendParticles(ParticleTypes.ITEM_SNOWBALL, c.x, c.y, c.z, 20, 0.3, 0.4, 0.3, 0.1);
        t.invulnerableTime = 0;
        t.hurt(new DamageSource(l.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ICE_SHOCK), p), 9f);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
        t.setTicksFrozen(Math.max(t.getTicksFrozen(), t.getTicksRequiredToFreeze() + 60));
    }

    // ------------------------------------------------------------------ the lock-on

    /** One tick of holding. Returns true when Snowgrave fires (stop using the item). */
    public static boolean aimTick(ServerPlayer p, int elapsed) {
        if (p.getCooldowns().isOnCooldown(ModItems.NOELLE.get()) && elapsed == TAP) {
            p.displayClientMessage(Component.literal("...").withStyle(ChatFormatting.DARK_GRAY), true);
        }
        ServerLevel l = p.serverLevel();
        LivingEntity looked = lookedAt(p);
        Aim aim = AIMING.get(p.getUUID());
        Entity target = aim == null ? null : l.getEntity(aim.targetId());
        if (aim != null && (!(target instanceof LivingEntity le) || !le.isAlive() || isGraved(le))) {
            AIMING.remove(p.getUUID());
            aim = null;
            target = null;
        }
        if (aim == null) {
            if (looked == null || isGraved(looked)) {
                p.displayClientMessage(Component.literal("Snowgrave: look at a target").withStyle(ChatFormatting.DARK_AQUA), true);
                return false;
            }
            aim = new Aim(looked.getId(), 0, 0);
            target = looked;
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.5f);
        }
        boolean on = looked != null && looked.getId() == aim.targetId();
        aim = on ? new Aim(aim.targetId(), aim.ticks() + 1, 0) : new Aim(aim.targetId(), aim.ticks(), aim.lost() + 1);
        if (aim.lost() > 20) {
            AIMING.remove(p.getUUID());
            p.displayClientMessage(Component.literal("Lock lost").withStyle(ChatFormatting.GRAY), true);
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1f, 0.6f);
            return false;
        }
        AIMING.put(p.getUUID(), aim);
        LivingEntity le = (LivingEntity) target;

        int n = aim.ticks();
        int bars = n * 20 / LOCK;
        String bar = "\u2588".repeat(bars) + "\u2591".repeat(20 - bars);
        p.displayClientMessage(Component.literal("SNOWGRAVE  ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                .append(Component.literal(bar).withStyle(on ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY))
                .append(Component.literal("  " + le.getName().getString()).withStyle(ChatFormatting.BLUE)), true);
        if (n > 0 && n % 20 == 0 && on) p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2f, 0.5f + n / (float) LOCK);

        // the cold gathers: a shrinking ring of snow on the target, flurries around you
        Vec3 c = le.getBoundingBox().getCenter();
        double r = 0.6 + le.getBbWidth() + 2.0 * (1 - n / (double) LOCK);
        for (int i = 0; i < 6; i++) {
            double a = n * 0.15 + i * Math.PI / 3;
            l.sendParticles(ParticleTypes.SNOWFLAKE, c.x + Math.cos(a) * r, le.getY() + 0.1 + (i % 3) * le.getBbHeight() * 0.4, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
        if (n % 3 == 0) l.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 1.2, p.getZ(), 3, 0.6, 0.5, 0.6, 0.01);

        if (n >= LOCK) {
            AIMING.remove(p.getUUID());
            snowgrave(p, le);
            p.getCooldowns().addCooldown(ModItems.NOELLE.get(), 100);
            return true;
        }
        return false;
    }

    public static void cancelAim(ServerPlayer p) {
        if (AIMING.remove(p.getUUID()) != null) p.displayClientMessage(Component.empty(), true);
    }

    // ------------------------------------------------------------------ Snowgrave

    private static boolean isGraved(LivingEntity e) {
        for (Grave g : GRAVES) if (g.victim == e) return true;
        return false;
    }

    public static void snowgrave(ServerPlayer caster, LivingEntity victim) {
        ServerLevel l = caster.serverLevel();
        Grave g = new Grave(l, victim, caster);
        GRAVES.add(g);
        if (victim instanceof Mob m) m.setNoAi(true);
        l.playSound(null, victim.getX(), victim.getY(), victim.getZ(), ModSounds.SNOWGRAVE.get(), SoundSource.PLAYERS, 4f, 1f);
        Net.toLevel(victim, new Net.SnowgraveFx(victim.getId(), Net.SnowgraveFx.START));
        caster.displayClientMessage(Component.literal("SNOWGRAVE").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), true);
        if (victim instanceof ServerPlayer vp) vp.displayClientMessage(Component.literal("You can't move.").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC), true);
    }

    private static void hold(Grave g) {
        LivingEntity v = g.victim;
        v.setDeltaMovement(Vec3.ZERO);
        if (v instanceof ServerPlayer sp) {
            if (sp.position().distanceToSqr(g.at) > 0.01) sp.teleportTo(g.at.x, g.at.y, g.at.z);
            sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 255, false, false, false));
            sp.addEffect(new MobEffectInstance(MobEffects.JUMP, 5, 250, false, false, false));
            sp.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 5, 255, false, false, false));
            sp.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 5, 255, false, false, false));
        } else {
            v.teleportTo(g.at.x, g.at.y, g.at.z);
        }
        v.setTicksFrozen(v.getTicksRequiredToFreeze() + 2);
    }

    private static void release(Grave g) {
        if (g.victim instanceof Mob m && !g.hadNoAi) m.setNoAi(false);
        Net.toLevel(g.victim, new Net.SnowgraveFx(g.victim.getId(), Net.SnowgraveFx.END));
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || GRAVES.isEmpty()) return;
        Iterator<Grave> it = GRAVES.iterator();
        while (it.hasNext()) {
            Grave g = it.next();
            int t = g.t++;
            LivingEntity v = g.victim;
            ServerLevel l = g.level;
            if (v.isRemoved() && t < HIT_AT) {
                Net.toLevel(v, new Net.SnowgraveFx(v.getId(), Net.SnowgraveFx.END));
                it.remove();
                continue;
            }
            if (v.isAlive()) hold(g);
            Vec3 c = g.at.add(0, v.getBbHeight() / 2, 0);
            if (t < HIT_AT) {
                // the storm: snow pours in from every side and a pillar of flakes climbs out of them
                double rad = 0.4 + v.getBbWidth() + 3.5 * (1 - t / (double) HIT_AT);
                for (int i = 0; i < 10; i++) {
                    double a = t * 0.25 + i * Math.PI / 5;
                    l.sendParticles(ParticleTypes.SNOWFLAKE, g.at.x + Math.cos(a) * rad, g.at.y + l.random.nextDouble() * (v.getBbHeight() + 4),
                            g.at.z + Math.sin(a) * rad, 1, 0, 0.05, 0, 0.02);
                }
                l.sendParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 3, c.z, 20, 4, 3, 4, 0.03);
                if (t % 10 == 0) l.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 6, 0.3, 1.5, 0.3, 0.05);
            }
            if (t == HIT_AT) {
                ServerPlayer caster = l.getServer().getPlayerList().getPlayer(g.caster);
                DamageSource src = new DamageSource(l.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SNOWGRAVE), caster);
                float amount = v.getMaxHealth() * 0.75f + 100f;
                l.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 2, 0, 0, 0, 0);
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()), c.x, c.y, c.z, 80, 0.5, 0.8, 0.5, 0.2);
                l.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2f, 0.5f);
                l.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 3f, 0.6f);
                // the ice goes up first, so the body is inside it when the hit lands
                IceCoffin ice = ModEntities.ICE_COFFIN.get().create(l);
                if (ice != null) {
                    ice.setup(v.getBbWidth(), v.getBbHeight(), 160);
                    ice.moveTo(g.at.x, g.at.y, g.at.z, v.getYRot(), 0);
                    l.addFreshEntity(ice);
                    g.coffin = ice;
                }
                v.invulnerableTime = 0;
                v.hurt(src, amount);
                release(g); // the storm's over (the HUD snow clears), the ice still holds a survivor
                if (!v.isAlive()) {
                    it.remove();
                    continue;
                }
                if (g.coffin != null) g.coffin.setup(v.getBbWidth(), v.getBbHeight(), HELD_AFTER);
            }
            if (t > HIT_AT && (t >= HIT_AT + HELD_AFTER || !v.isAlive())) {
                if (v instanceof Mob m && !g.hadNoAi) m.setNoAi(false);
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        AIMING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        for (Grave g : GRAVES) if (g.victim instanceof Mob m && !g.hadNoAi) m.setNoAi(false);
        GRAVES.clear();
        AIMING.clear();
    }

    /** The living thing under your crosshair, within range and not behind a wall. */
    private static LivingEntity lookedAt(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(RANGE));
        HitResult wall = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        AABB box = p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, box,
                e -> e instanceof LivingEntity le && le.isAlive() && !e.isSpectator() && e != p, end.distanceToSqr(eye));
        return hit != null && hit.getEntity() instanceof LivingEntity le ? le : null;
    }
}
