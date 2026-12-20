package com.example.utilitypack.module;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Flowery's Jarona (Deltarune Chapter 5): shout "JARONA!", flash white, then ram forward leaving
 * pastel-rainbow afterimages. The first thing hit takes a percent of max health that ignores armor
 * (and doesn't wear it down), and gets launched.
 */
public class Jarona {
    public static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UtilityPack.MODID, "jarona"));

    private static final int WINDUP = 6;        // 0.3 s
    private static final int DASH = 9;          // ticks of rushing
    private static final float SPEED = 1.35f;   // blocks per tick (about 12 blocks)

    private static final class Run {
        final Vec3 dir;
        int age;
        boolean hit;

        Run(Vec3 dir) {
            this.dir = dir;
        }
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    public static boolean start(ServerPlayer p) {
        if (RUNS.containsKey(p.getUUID()) || TimeSlow.isFrozen(p)) return false;
        RUNS.put(p.getUUID(), new Run(direction(p)));
        p.level().playSound(null, p, ModSounds.JARONA.get(), SoundSource.PLAYERS, 1.5f, 1.0f); // follows the player
        Net.toTrackingAndSelf(p, new Net.Trail(p.getId(), Net.Trail.FLASH, WINDUP));
        return true;
    }

    /** Where you look, but kept fairly flat so you don't drill into the floor. */
    private static Vec3 direction(ServerPlayer p) {
        Vec3 look = p.getLookAngle();
        double y = Math.max(-0.35, Math.min(0.35, look.y));
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-4) flat = Vec3.directionFromRotation(0, p.getYRot());
        flat = flat.normalize().scale(Math.sqrt(1 - y * y));
        return new Vec3(flat.x, y, flat.z);
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        Run r = RUNS.get(p.getUUID());
        if (r == null) return;
        r.age++;
        ServerLevel level = p.serverLevel();

        if (r.age < WINDUP) {
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY(1.0), p.getZ(), 2, 0.3, 0.5, 0.3, 0.02);
            return;
        }
        if (r.age == WINDUP) {
            Net.toPlayer(p, new Net.Dash((float) r.dir.x, (float) r.dir.y, (float) r.dir.z, SPEED, DASH));
            Net.toTrackingAndSelf(p, new Net.Trail(p.getId(), Net.Trail.JARONA, DASH + 2));
            level.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY(1.0), p.getZ(), 1, 0, 0, 0, 0);
        }
        p.fallDistance = 0;

        if (!r.hit) {
            AABB box = p.getBoundingBox().inflate(0.9).expandTowards(r.dir.scale(SPEED));
            List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != p && e.isAlive() && !e.isSpectator() && !p.isPassengerOfSameVehicle(e));
            LivingEntity first = null;
            double best = Double.MAX_VALUE;
            for (LivingEntity e : targets) {
                double d = e.distanceToSqr(p);
                if (d < best) {
                    best = d;
                    first = e;
                }
            }
            if (first != null) {
                r.hit = true;
                hit(p, first, r.dir);
                Net.toPlayer(p, new Net.Dash(0, 0, 0, 0, 0)); // stop on impact
            }
        }

        if (r.age > WINDUP + DASH + 1) RUNS.remove(p.getUUID());
    }

    private static void hit(ServerPlayer p, LivingEntity target, Vec3 dir) {
        ServerLevel level = p.serverLevel();
        float base = UtilityConfig.jaronaFromUser() ? p.getMaxHealth() : target.getMaxHealth();
        float amount = (float) (base * UtilityConfig.jaronaFraction());
        DamageSource src = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE), p);

        target.invulnerableTime = 0;
        target.hurt(src, amount);
        target.knockback(3.0, -dir.x, -dir.z);
        target.setDeltaMovement(target.getDeltaMovement().add(0, 0.55, 0));
        target.hurtMarked = true;

        Vec3 at = target.getBoundingBox().getCenter();
        level.playSound(null, at.x, at.y, at.z, ModSounds.JARONA_HIT.get(), SoundSource.PLAYERS, 1.5f, 1.0f);
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 30, 0.2, 0.2, 0.2, 0.45);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);

        // a small bounce back, like the clash in the fight
        p.setDeltaMovement(dir.scale(-0.4).add(0, 0.25, 0));
        p.hurtMarked = true;
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        RUNS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        RUNS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        RUNS.clear();
    }
}
