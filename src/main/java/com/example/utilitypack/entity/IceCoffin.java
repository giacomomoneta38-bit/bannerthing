package com.example.utilitypack.entity;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Snowgrave's ending: a crystal of ice with its victim's shadow inside. Shatters after a while. */
public class IceCoffin extends Entity {
    private static final EntityDataAccessor<Float> W = SynchedEntityData.defineId(IceCoffin.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> H = SynchedEntityData.defineId(IceCoffin.class, EntityDataSerializers.FLOAT);
    private int life = 160;

    public IceCoffin(EntityType<? extends IceCoffin> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public void setup(float width, float height, int life) {
        entityData.set(W, Math.max(0.4f, Math.min(width, 4f)));
        entityData.set(H, Math.max(0.5f, Math.min(height, 6f)));
        this.life = tickCount + life;
    }

    public float victimWidth() {
        return entityData.get(W);
    }

    public float victimHeight() {
        return entityData.get(H);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(W, 0.6f);
        entityData.define(H, 1.8f);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        if (tickCount % 15 == 0) l.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + victimHeight() / 2, getZ(), 2, victimWidth() / 2, victimHeight() / 2, victimWidth() / 2, 0.01);
        if (tickCount >= life) {
            double cy = getY() + victimHeight() / 2;
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), getX(), cy, getZ(), 120, victimWidth() / 2 + 0.3, victimHeight() / 2, victimWidth() / 2 + 0.3, 0.2);
            l.sendParticles(ParticleTypes.SNOWFLAKE, getX(), cy, getZ(), 40, 0.6, 0.8, 0.6, 0.08);
            l.playSound(null, getX(), cy, getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2f, 0.8f);
            l.playSound(null, getX(), cy, getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 2f, 0.5f);
            discard();
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
