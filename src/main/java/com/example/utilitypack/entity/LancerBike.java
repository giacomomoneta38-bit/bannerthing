package com.example.utilitypack.entity;

import com.example.utilitypack.registry.ModItems;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Lancer's bike. Right-click to get on, right-click again to honk, sneak to get off.
 * Steers where you look, W/S to pedal and brake. Quick downhill.
 */
public class LancerBike extends Entity {
    private static final double MAX = 0.55, ACCEL = 0.035;
    private int lerpSteps;
    private double lx, ly, lz;
    private float lyr;
    private int honkCooldown;
    /** Wheel spin, client side only. */
    public float wheel, prevWheel;

    public LancerBike(EntityType<? extends LancerBike> type, Level level) {
        super(type, level);
        setMaxUpStep(1.0f);
        blocksBuilding = true;
    }

    public void honk() {
        if (honkCooldown > 0) return;
        honkCooldown = 5;
        level().playSound(null, getX(), getY(), getZ(), ModSounds.BIKE_HONK.get(), SoundSource.NEUTRAL, 1.5f, 0.95f + random.nextFloat() * 0.1f);
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (p.isSecondaryUseActive()) return InteractionResult.PASS;
        if (hasPassenger(p)) {
            if (!level().isClientSide()) honk();
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        if (!getPassengers().isEmpty()) return InteractionResult.PASS;
        if (!level().isClientSide()) return p.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (isInvulnerableTo(src)) return false;
        if (!level().isClientSide() && !isRemoved() && src.getEntity() instanceof Player p && !hasPassenger(p)) {
            if (!p.getAbilities().instabuild) spawnAtLocation(new ItemStack(ModItems.LANCER_BIKE.get()));
            ejectPassengers();
            discard();
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (honkCooldown > 0) honkCooldown--;
        tickLerp();
        if (isControlledByLocalInstance()) {
            Vec3 v = getDeltaMovement();
            double vy = v.y;
            Vec3 look = Vec3.directionFromRotation(0, getYRot());
            double sp = new Vec3(v.x, 0, v.z).dot(look);
            LivingEntity rider = getControllingPassenger();
            if (rider instanceof Player p) {
                setYRot(Mth.rotLerp(0.35f, getYRot(), p.getYRot()));
                look = Vec3.directionFromRotation(0, getYRot());
                float fwd = p.zza;
                if (fwd > 0) sp = Math.min(MAX, sp + ACCEL);
                else if (fwd < 0) sp = Math.max(-0.12, sp - ACCEL * 1.6);
                else sp *= 0.97;
            } else sp *= 0.8;
            if (onGround()) {
                vy = 0;
                // free speed going downhill
                if (sp > 0.05 && level().getBlockState(blockPosition().offset((int) Math.round(look.x), -1, (int) Math.round(look.z))).isAir())
                    sp = Math.min(MAX * 1.4, sp + 0.02);
            }
            vy -= 0.08;
            setDeltaMovement(look.x * sp, vy, look.z * sp);
            move(MoverType.SELF, getDeltaMovement());
            if (horizontalCollision) setDeltaMovement(getDeltaMovement().multiply(0.3, 1, 0.3));
            setDeltaMovement(getDeltaMovement().x, getDeltaMovement().y * 0.98, getDeltaMovement().z);
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
        if (level().isClientSide()) {
            prevWheel = wheel;
            double moved = Math.sqrt(Math.pow(getX() - xo, 2) + Math.pow(getZ() - zo, 2));
            wheel += (float) (moved / 0.3);
        }
    }

    private void tickLerp() {
        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
        }
        if (lerpSteps > 0) {
            double x = getX() + (lx - getX()) / lerpSteps;
            double y = getY() + (ly - getY()) / lerpSteps;
            double z = getZ() + (lz - getZ()) / lerpSteps;
            setYRot(getYRot() + (float) Mth.wrapDegrees(lyr - getYRot()) / lerpSteps);
            --lerpSteps;
            setPos(x, y, z);
            setRot(getYRot(), getXRot());
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        lx = x;
        ly = y;
        lz = z;
        lyr = yRot;
        lerpSteps = 10;
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    protected boolean canAddPassenger(Entity e) {
        return getPassengers().isEmpty();
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0.62;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.LANCER_BIKE.get());
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
