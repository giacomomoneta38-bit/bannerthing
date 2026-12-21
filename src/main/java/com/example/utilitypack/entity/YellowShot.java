package com.example.utilitypack.entity;

import com.example.utilitypack.registry.ModEntities;
import com.example.utilitypack.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** The Salesman's yellow pellet. The [BIG SHOT] version is bigger and hits harder. */
public class YellowShot extends ThrowableItemProjectile {
    public YellowShot(EntityType<? extends YellowShot> type, Level level) {
        super(type, level);
    }

    public YellowShot(EntityType<? extends YellowShot> type, LivingEntity owner, Level level) {
        super(type, owner, level);
    }

    public boolean big() {
        return getType() == ModEntities.BIG_SHOT.get();
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.YELLOW_SHOT.get();
    }

    @Override
    protected float getGravity() {
        return 0f;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > 80) discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        hit.getEntity().hurt(damageSources().thrown(this, getOwner()), big() ? 9f : 3f);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.WAX_ON, getX(), getY(), getZ(), big() ? 16 : 6, 0.15, 0.15, 0.15, 0.2);
            if (big()) sl.sendParticles(ParticleTypes.FLASH, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            discard();
        }
    }
}
