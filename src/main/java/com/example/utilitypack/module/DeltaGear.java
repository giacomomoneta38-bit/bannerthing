package com.example.utilitypack.module;

import com.example.utilitypack.entity.ThrownScythe;
import com.example.utilitypack.item.delta.DeltaWeapon;
import com.example.utilitypack.item.delta.GreenHatItem;
import com.example.utilitypack.item.delta.ManeAxItem;
import com.example.utilitypack.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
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

/** Devilsknife, Heroes Blade, Mane Ax and the Green Hat. */
public class DeltaGear {
    private static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(1f, 0.6f, 0.65f), 1.1f);
    private static final DustParticleOptions WHITE = new DustParticleOptions(new Vector3f(1f, 0.95f, 0.95f), 0.9f);
    private static final DustParticleOptions RUDE = new DustParticleOptions(new Vector3f(0.6f, 0.25f, 0.95f), 1.6f);
    private static final DustParticleOptions RUDE_PINK = new DustParticleOptions(new Vector3f(1f, 0.35f, 0.75f), 1.2f);
    private static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.35f, 0.95f, 0.55f), 1.0f);
    private static final DustParticleOptions[] SUITS = {
            new DustParticleOptions(new Vector3f(0.75f, 0.35f, 1f), 1.2f),
            new DustParticleOptions(new Vector3f(0.6f, 1f, 0.15f), 1.2f),
            new DustParticleOptions(new Vector3f(1f, 0.15f, 0.2f), 1.2f),
            new DustParticleOptions(new Vector3f(1f, 0.85f, 0.2f), 1.2f)};

    private static final class Wave {
        final ServerLevel level;
        final UUID owner;
        Vec3 pos;
        final Vec3 dir, side;
        final double half;
        int ticks;
        final float damage;
        final ParticleOptions a, b;
        final Set<Integer> hit = new HashSet<>();

        Wave(ServerLevel level, UUID owner, Vec3 pos, Vec3 dir, double half, int ticks, float damage, ParticleOptions a, ParticleOptions b) {
            this.level = level;
            this.owner = owner;
            this.pos = pos;
            this.dir = dir;
            this.side = new Vec3(-dir.z, 0, dir.x);
            this.half = half;
            this.ticks = ticks;
            this.damage = damage;
            this.a = a;
            this.b = b;
        }
    }

    private static final List<Wave> WAVES = new ArrayList<>();
    private static final Map<UUID, Long> LAST_SWING = new HashMap<>();

    private static Vec3 flatLook(Player p) {
        Vec3 l = p.getLookAngle();
        Vec3 f = new Vec3(l.x, 0, l.z);
        return f.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : f.normalize();
    }

    // ------------------------------------------------------------------ Devilsknife

    public static boolean throwScythe(ServerPlayer p, ItemStack stack, InteractionHand hand) {
        if (p.getCooldowns().isOnCooldown(stack.getItem())) return false;
        ThrownScythe s = new ThrownScythe(ModEntities.THROWN_SCYTHE.get(), p.level());
        s.setOwner(p);
        Vec3 eye = p.getEyePosition();
        s.setPos(eye.x, eye.y - 0.3, eye.z);
        s.setDeltaMovement(p.getLookAngle().scale(1.3));
        p.level().addFreshEntity(s);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 1f, 0.7f);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WITCH_CELEBRATE, SoundSource.PLAYERS, 0.6f, 1.6f);
        p.getCooldowns().addCooldown(stack.getItem(), 80);
        p.swing(hand, true);
        return true;
    }

    /** One random bit of chaos on whatever the Devilsknife cuts. */
    private static void chaos(ServerLevel l, LivingEntity t, Entity owner) {
        int roll = l.random.nextInt(10);
        Vec3 c = t.getBoundingBox().getCenter();
        String what;
        switch (roll) {
            case 0 -> { t.setSecondsOnFire(4); what = "flame"; }
            case 1 -> { t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 1)); what = "float"; }
            case 2 -> { t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2)); what = "slow"; }
            case 3 -> { t.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1)); what = "poison"; }
            case 4 -> {
                // a short random hop sideways
                for (int i = 0; i < 8; i++) {
                    double x = t.getX() + (l.random.nextDouble() - 0.5) * 8, z = t.getZ() + (l.random.nextDouble() - 0.5) * 8;
                    BlockPos bp = BlockPos.containing(x, t.getY(), z);
                    if (l.noCollision(t, t.getBoundingBox().move(x - t.getX(), 0, z - t.getZ())) && !l.getBlockState(bp.below()).isAir()) {
                        t.teleportTo(x, t.getY(), z);
                        break;
                    }
                }
                l.playSound(null, c.x, c.y, c.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.4f);
                what = "shuffle";
            }
            case 5 -> {
                if (owner instanceof LivingEntity o) o.heal(2f);
                what = "steal";
            }
            case 6 -> {
                t.setDeltaMovement(t.getDeltaMovement().add(0, 0.9, 0));
                t.hurtMarked = true;
                what = "launch";
            }
            case 7 -> {
                t.invulnerableTime = 0;
                t.hurt(l.damageSources().magic(), 4f);
                what = "card";
            }
            case 8 -> {
                t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0));
                t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0));
                what = "mark";
            }
            default -> {
                if (t instanceof Player pl) pl.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80, 0));
                else t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                what = "dizzy";
            }
        }
        l.sendParticles(SUITS[roll % 4], c.x, c.y, c.z, 14, 0.4, 0.5, 0.4, 0);
        l.sendParticles(ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0.1);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_BELL.get(), SoundSource.PLAYERS, 0.7f, 0.5f + l.random.nextFloat());
        if (owner instanceof ServerPlayer sp) sp.displayClientMessage(net.minecraft.network.chat.Component.literal("CHAOS: " + what.toUpperCase())
                .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
    }

    // ------------------------------------------------------------------ Heroes Blade

    public static void chargeTick(ServerPlayer p, int ticks) {
        ServerLevel l = p.serverLevel();
        float k = Math.min(1f, ticks / 40f);
        if (ticks % 2 == 0) {
            double a = ticks * 0.5;
            for (int i = 0; i < 2; i++) {
                double b = a + i * Math.PI;
                double r = 1.4 - k * 0.8;
                l.sendParticles(k >= 1 ? WHITE : PINK, p.getX() + Math.cos(b) * r, p.getY() + 0.9 + k * 0.4, p.getZ() + Math.sin(b) * r, 1, 0, 0, 0, 0);
            }
        }
        if (ticks == 20) l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_CHIME.get(), SoundSource.PLAYERS, 0.8f, 1.2f);
        if (ticks == 40) {
            l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_CHIME.get(), SoundSource.PLAYERS, 1f, 1.8f);
            l.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.2, p.getZ(), 15, 0.3, 0.3, 0.3, 0.08);
        }
    }

    public static void heroSlash(ServerPlayer p, ItemStack stack, int ticks) {
        if (ticks < 10 || p.getCooldowns().isOnCooldown(stack.getItem())) return;
        float k = Math.min(1f, ticks / 40f);
        ServerLevel l = p.serverLevel();
        Vec3 dir = flatLook(p);
        WAVES.add(new Wave(l, p.getUUID(), p.position().add(0, 1.0, 0).add(dir.scale(1.0)), dir,
                1.4 + 1.6 * k, (int) (10 + 8 * k), 4f + 10f * k, k >= 1 ? WHITE : PINK, PINK));
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2f, 0.6f);
        if (k >= 1) l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 1f, 1.5f);
        p.swing(InteractionHand.MAIN_HAND, true);
        p.getCooldowns().addCooldown(stack.getItem(), 40);
    }

    // ------------------------------------------------------------------ Mane Ax

    public static boolean rudeBuster(ServerPlayer p, ItemStack stack, InteractionHand hand) {
        if (p.getCooldowns().isOnCooldown(stack.getItem())) return false;
        ServerLevel l = p.serverLevel();
        Vec3 dir = flatLook(p);
        WAVES.add(new Wave(l, p.getUUID(), p.position().add(0, 1.0, 0).add(dir.scale(1.2)), dir, 2.2, 16, 8f, RUDE, RUDE_PINK));
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.2f, 0.7f);
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2f, 0.5f);
        p.getCooldowns().addCooldown(stack.getItem(), 120);
        p.swing(hand, true);
        return true;
    }

    // ------------------------------------------------------------------ events

    @SubscribeEvent
    public void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel l)) return;
        LivingEntity t = event.getEntity();
        Entity direct = event.getSource().getDirectEntity(), owner = event.getSource().getEntity();
        if (direct instanceof ThrownScythe) {
            if (l.random.nextInt(3) == 0) chaos(l, t, owner);
            return;
        }
        if (!(direct instanceof Player p) || owner != p) return;
        ItemStack held = p.getMainHandItem();
        if (held.getItem() instanceof DeltaWeapon w && w.kind() == DeltaWeapon.Kind.DEVILSKNIFE) {
            if (l.random.nextInt(3) == 0) chaos(l, t, p);
        } else if (held.getItem() instanceof ManeAxItem && p.getAttackStrengthScale(0.5f) > 0.9f) {
            // a heavy, ground-shaking hit
            Vec3 away = t.position().subtract(p.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? flatLook(p) : away.normalize();
            t.knockback(1.6, -away.x, -away.z);
            t.setDeltaMovement(t.getDeltaMovement().add(0, 0.35, 0));
            t.hurtMarked = true;
            Vec3 c = t.position();
            for (LivingEntity o : l.getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(2.0, 0.5, 2.0), x -> x != p && x != t && x.isAlive())) {
                o.hurt(l.damageSources().playerAttack(p), event.getAmount() * 0.3f);
                o.knockback(0.7, -(o.getX() - c.x), -(o.getZ() - c.z));
            }
            l.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, 1, 0, 0, 0, 0);
            l.sendParticles(RUDE, c.x, c.y + 0.2, c.z, 20, 1.2, 0.1, 1.2, 0);
            l.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6f, 0.5f);
            l.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.5f, 1.3f);
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        ServerLevel l = p.serverLevel();
        long now = l.getGameTime();
        // Heroes Blade: a trail of light whenever you swing it
        ItemStack held = p.getMainHandItem();
        if (held.getItem() instanceof DeltaWeapon w && w.kind() == DeltaWeapon.Kind.HEROES_BLADE && p.swinging && p.swingTime <= 1) {
            Long last = LAST_SWING.get(p.getUUID());
            if (last == null || now - last > 4) {
                LAST_SWING.put(p.getUUID(), now);
                Vec3 dir = flatLook(p), side = new Vec3(-dir.z, 0, dir.x);
                Vec3 c = p.position().add(0, 1.2, 0);
                for (int i = -5; i <= 5; i++) {
                    double f = i / 5.0;
                    Vec3 q = c.add(dir.scale(1.6 - 0.5 * f * f)).add(side.scale(f * 1.4)).add(0, -f * 0.35, 0);
                    l.sendParticles(i % 2 == 0 ? PINK : WHITE, q.x, q.y, q.z, 1, 0, 0, 0, 0);
                }
                l.sendParticles(ParticleTypes.END_ROD, c.x + dir.x * 1.5, c.y, c.z + dir.z * 1.5, 2, 0.3, 0.2, 0.3, 0.01);
            }
        }
        // Green Hat: Heal Prayer
        if (now % 160 == 0 && p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof GreenHatItem) {
            for (ServerPlayer o : l.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(6))) {
                if (o.getHealth() < o.getMaxHealth()) {
                    o.heal(1f);
                    l.sendParticles(GREEN, o.getX(), o.getY() + 1, o.getZ(), 8, 0.35, 0.5, 0.35, 0);
                    l.sendParticles(ParticleTypes.HEART, o.getX(), o.getY() + 2.1, o.getZ(), 1, 0, 0, 0, 0);
                }
            }
            l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, 1.6f);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || WAVES.isEmpty()) return;
        Iterator<Wave> it = WAVES.iterator();
        while (it.hasNext()) {
            Wave w = it.next();
            ServerPlayer owner = event.getServer().getPlayerList().getPlayer(w.owner);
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
                AABB box = new AABB(w.pos.add(w.side.scale(w.half)), w.pos.subtract(w.side.scale(w.half))).inflate(0.3, 0.9, 0.3);
                for (LivingEntity t : w.level.getEntitiesOfClass(LivingEntity.class, box, x -> Swords.canHit(x, owner))) {
                    if (!w.hit.add(t.getId())) continue;
                    if (t.hurt(CombatStaffs.magic(w.level, owner, owner), w.damage)) {
                        t.knockback(0.6, -w.dir.x, -w.dir.z);
                        t.hurtMarked = true;
                    }
                }
            }
            int n = (int) (w.half * 7);
            for (int i = -n; i <= n; i++) {
                double f = (double) i / n;
                Vec3 q = w.pos.add(w.side.scale(f * w.half)).add(w.dir.scale(-0.5 * f * f));
                w.level.sendParticles(i % 2 == 0 ? w.a : w.b, q.x, q.y, q.z, 1, 0, 0.08, 0, 0);
            }
            if (blocked) it.remove();
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_SWING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        WAVES.clear();
        LAST_SWING.clear();
    }
}
