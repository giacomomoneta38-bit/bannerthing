package com.example.utilitypack.module;

import com.example.utilitypack.entity.StaffBolt;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Installed cyberware (admin items). Installing uses up the item; what's installed is kept on the
 * player through death and relogs. /cyberware remove takes it out again.
 *
 * - Mantis Blades: see Mantis.
 * - Optical Camo: ~8 s of near-invisibility (a faint shimmer), mobs lose you. Attacking or getting
 *   hurt breaks it. 30 s cooldown.
 * - Kiroshi Optics: a scan pulse; for 10 s you see everything within 40 blocks outlined through
 *   walls, with its health. 20 s cooldown.
 * - Reinforced Tendons: double jump in mid-air; crouch 1 s then jump for a super jump. No fall
 *   damage from short falls.
 * - Projectile Launch System: an arm micro-missile that explodes on impact (no block damage).
 *   12 s cooldown.
 */
public class Cyberware {
    public static final String MANTIS = "mantis_blades", CAMO = "optical_camo", KIROSHI = "kiroshi_optics",
            TENDONS = "reinforced_tendons", LAUNCHER = "projectile_launcher";
    public static final String[] ALL = {MANTIS, CAMO, KIROSHI, TENDONS, LAUNCHER};
    public static final byte PART_MANTIS = 0, PART_CAMO = 1;
    public static final byte KEY_MANTIS = 0, KEY_CAMO = 1, KEY_SCAN = 2, KEY_LAUNCH = 3, KEY_JUMP = 4, KEY_SUPERJUMP = 5;

    private static final String TAG = "utilitypack_cyberware";
    private static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(0.3f, 0.95f, 0.9f), 0.8f);

    private static final Map<UUID, Map<String, Long>> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> CAMO_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> NO_FALL_UNTIL = new HashMap<>();

    // ------------------------------------------------------------------ install

    public static boolean installed(Player p, String id) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(TAG).getBoolean(id);
    }

    private static void set(ServerPlayer p, String id, boolean on) {
        CompoundTag root = p.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag mine = persisted.getCompound(TAG);
        if (on) mine.putBoolean(id, true);
        else mine.remove(id);
        persisted.put(TAG, mine);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    public static String label(String id) {
        return switch (id) {
            case MANTIS -> "Mantis Blades";
            case CAMO -> "Optical Camo";
            case KIROSHI -> "Kiroshi Optics";
            case TENDONS -> "Reinforced Tendons";
            case LAUNCHER -> "Projectile Launch System";
            default -> id;
        };
    }

    public static boolean install(ServerPlayer p, String id) {
        if (installed(p, id)) {
            p.displayClientMessage(Component.literal(label(id) + " is already installed.").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        set(p, id, true);
        ServerLevel l = p.serverLevel();
        l.playSound(null, p, SoundEvents.ARMOR_EQUIP_NETHERITE, SoundSource.PLAYERS, 1f, 0.6f);
        l.playSound(null, p, SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.4f, 1.8f);
        l.sendParticles(CYAN, p.getX(), p.getY(1.0), p.getZ(), 30, 0.4, 0.5, 0.4, 0.02);
        p.displayClientMessage(Component.literal("// " + label(id).toUpperCase() + " INSTALLED").withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    public static boolean remove(ServerPlayer p, String id) {
        if (!installed(p, id)) return false;
        if (id.equals(MANTIS)) Mantis.removed(p);
        if (id.equals(CAMO)) endCamo(p);
        set(p, id, false);
        return true;
    }

    // ------------------------------------------------------------------ keys

    /** A cyberware key from the client. Silent when that piece isn't installed. */
    public static void key(ServerPlayer p, byte key) {
        if (TimeSlow.isFrozen(p) || !p.isAlive()) return;
        switch (key) {
            case KEY_MANTIS -> Mantis.toggle(p);
            case KEY_CAMO -> { if (installed(p, CAMO) && ready(p, CAMO)) camo(p); }
            case KEY_SCAN -> { if (installed(p, KIROSHI) && ready(p, KIROSHI)) scan(p); }
            case KEY_LAUNCH -> { if (installed(p, LAUNCHER) && ready(p, LAUNCHER)) launch(p); }
            case KEY_JUMP -> { if (installed(p, TENDONS)) jumped(p, false); }
            case KEY_SUPERJUMP -> { if (installed(p, TENDONS)) jumped(p, true); }
            default -> { }
        }
    }

    private static boolean ready(ServerPlayer p, String id) {
        Long until = COOLDOWNS.getOrDefault(p.getUUID(), Map.of()).get(id);
        long now = p.level().getGameTime();
        if (until != null && now < until) {
            p.displayClientMessage(Component.literal(label(id) + ": " + (until - now + 19) / 20 + " s").withStyle(ChatFormatting.DARK_GRAY), true);
            return false;
        }
        return true;
    }

    private static void cooldown(ServerPlayer p, String id, int ticks) {
        COOLDOWNS.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(id, p.level().getGameTime() + ticks);
    }

    // ------------------------------------------------------------------ Optical Camo

    public static boolean camoActive(Player p) {
        Long until = CAMO_UNTIL.get(p.getUUID());
        return until != null && p.level().getGameTime() < until;
    }

    private static void camo(ServerPlayer p) {
        CAMO_UNTIL.put(p.getUUID(), p.level().getGameTime() + 160);
        cooldown(p, CAMO, 600);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 160, 0, false, false, true));
        Net.toLevel(p, new Net.CyberState(p.getId(), PART_CAMO, true));
        ServerLevel l = p.serverLevel();
        l.playSound(null, p, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8f, 2.0f);
        l.playSound(null, p, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.8f, 1.2f);
        l.sendParticles(CYAN, p.getX(), p.getY(1.0), p.getZ(), 25, 0.3, 0.6, 0.3, 0.01);
        for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.getTarget() == p)) m.setTarget(null);
    }

    private static void endCamo(ServerPlayer p) {
        if (CAMO_UNTIL.remove(p.getUUID()) == null) return;
        p.removeEffect(MobEffects.INVISIBILITY);
        Net.toLevel(p, new Net.CyberState(p.getId(), PART_CAMO, false));
        p.serverLevel().playSound(null, p, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.6f, 0.7f);
        p.serverLevel().sendParticles(CYAN, p.getX(), p.getY(1.0), p.getZ(), 15, 0.3, 0.6, 0.3, 0.01);
    }

    /** Mobs can't pick you as a target while you're cloaked. */
    @SubscribeEvent
    public void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewTarget() instanceof ServerPlayer p && camoActive(p)) event.setCanceled(true);
    }

    /** Attacking or getting hurt breaks the camo. */
    @SubscribeEvent
    public void onAttack(LivingAttackEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer p && camoActive(p)) endCamo(p);
        if (event.getEntity() instanceof ServerPlayer p && camoActive(p)) endCamo(p);
    }

    // ------------------------------------------------------------------ Kiroshi Optics

    private static void scan(ServerPlayer p) {
        cooldown(p, KIROSHI, 400);
        Net.toPlayer(p, new Net.Scan(200, 40));
        p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 2.0f);
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.6f);
    }

    // ------------------------------------------------------------------ Reinforced Tendons

    private static void jumped(ServerPlayer p, boolean superJump) {
        NO_FALL_UNTIL.put(p.getUUID(), p.level().getGameTime() + 60);
        p.fallDistance = 0;
        ServerLevel l = p.serverLevel();
        l.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), superJump ? 14 : 6, 0.3, 0.02, 0.3, 0.02);
        l.sendParticles(CYAN, p.getX(), p.getY() + 0.1, p.getZ(), 8, 0.25, 0.05, 0.25, 0);
        l.playSound(null, p.getX(), p.getY(), p.getZ(), superJump ? SoundEvents.PISTON_EXTEND : SoundEvents.ARMOR_EQUIP_CHAIN,
                SoundSource.PLAYERS, 0.8f, superJump ? 0.7f : 1.6f);
    }

    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !installed(p, TENDONS)) return;
        Long until = NO_FALL_UNTIL.get(p.getUUID());
        if (until != null && p.level().getGameTime() < until) {
            event.setDamageMultiplier(0);
            return;
        }
        event.setDistance(Math.max(0, event.getDistance() - 4)); // shock absorbers: 4 extra blocks before it hurts
    }

    // ------------------------------------------------------------------ Projectile Launch System

    private static void launch(ServerPlayer p) {
        cooldown(p, LAUNCHER, 240);
        ServerLevel l = p.serverLevel();
        StaffBolt m = new StaffBolt(ModEntities.MICRO_MISSILE.get(), p, l);
        Vec3 eye = p.getEyePosition();
        Vec3 right = p.getLookAngle().cross(new Vec3(0, 1, 0)).normalize();
        Vec3 from = eye.add(right.scale(0.35)).add(0, -0.4, 0); // out of the right forearm
        m.setPos(from.x, from.y, from.z);
        m.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, 1.3f, 0.3f);
        l.addFreshEntity(m);
        l.playSound(null, p, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1f, 0.6f);
        l.playSound(null, p, SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.6f, 1.6f);
        l.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 8, 0.1, 0.1, 0.1, 0.02);
    }

    // ------------------------------------------------------------------ upkeep

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        Long until = CAMO_UNTIL.get(p.getUUID());
        if (until != null && p.level().getGameTime() >= until) endCamo(p);
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        for (Map.Entry<UUID, Long> en : CAMO_UNTIL.entrySet()) {
            ServerPlayer o = p.server.getPlayerList().getPlayer(en.getKey());
            if (o != null && o.level() == p.level() && camoActive(o)) Net.toPlayer(p, new Net.CyberState(o.getId(), PART_CAMO, true));
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        CAMO_UNTIL.remove(id);
        NO_FALL_UNTIL.remove(id);
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) endCamo(p);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        COOLDOWNS.clear();
        CAMO_UNTIL.clear();
        NO_FALL_UNTIL.clear();
    }
}
