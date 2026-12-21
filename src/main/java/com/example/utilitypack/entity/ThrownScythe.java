package com.example.utilitypack.entity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/** Devilsknife's Chaos Throw: spins out, cuts through whatever it passes, then flies back. */
public class ThrownScythe extends Projectile {
    private static final int OUT_TICKS = 14;
    private static final DustParticleOptions[] SUITS = {
            new DustParticleOptions(new Vector3f(0.75f, 0.35f, 1f), 1.1f),
            new DustParticleOptions(new Vector3f(0.6f, 1f, 0.15f), 1.1f),
            new DustParticleOptions(new Vector3f(1f, 0.15f, 0.2f), 1.1f)};
    private final Set<Integer> hitOut = new HashSet<>(), hitBack = new HashSet<>();
    private boolean returning;

    public ThrownScythe(EntityType<? extends ThrownScythe> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public void tick() {
        super.tick();
        Entity owner = getOwner();
        if (level().isClientSide()) return;
        ServerLevel l = (ServerLevel) level();
        if (owner == null || !owner.isAlive() || owner.level() != level() || tickCount > 120) {
            discard();
            return;
        }
        if (!returning) {
            if (tickCount >= OUT_TICKS) returning = true;
            // bounce back early off walls
            Vec3 next = position().add(getDeltaMovement());
            if (l.clip(new ClipContext(position(), next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
                returning = true;
            }
        }
        if (returning) {
            Vec3 to = owner.getEyePosition().subtract(0, 0.4, 0).subtract(position());
            if (to.length() < 1.4) {
                discard();
                l.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1f, 1.4f);
                return;
            }
            setDeltaMovement(to.normalize().scale(1.5));
        }
        setPos(position().add(getDeltaMovement()));
        Set<Integer> hit = returning ? hitBack : hitOut;
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.6),
                x -> x != owner && x.isAlive() && !(x instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            if (!hit.add(e.getId())) continue;
            e.hurt(damageSources().thrown(this, owner), 6f);
            l.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, 1.3f);
        }
        if (tickCount % 2 == 0) l.sendParticles(SUITS[(tickCount / 2) % 3], getX(), getY(), getZ(), 2, 0.25, 0.25, 0.25, 0);
        if (tickCount % 4 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.35f, 1.8f);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 128 * 128;
    }

}
