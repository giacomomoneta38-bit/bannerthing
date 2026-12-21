package com.example.utilitypack.roaring;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/** Roaring Wings: circle overhead, swoop, and leave pools of withering dark on the ground. Never burn. */
public class RoaringWing extends Phantom {
    private int drop = 80;

    public RoaringWing(EntityType<? extends Phantom> type, Level level) {
        super(type, level);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    public boolean canAttack(LivingEntity e, TargetingConditions c) {
        if (e instanceof Player p && Roaring.isUsurper(p)) return false;
        return super.canAttack(e, c);
    }

    @Override
    protected boolean isSunBurnTick() {
        return false;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel l)) return;
        if (tickCount % 3 == 0) l.sendParticles(Roaring.VIOLET, getX(), getY(), getZ(), 1, 0.4, 0.1, 0.4, 0);
        LivingEntity t = getTarget();
        if (t != null && --drop <= 0) {
            drop = 100 + random.nextInt(60);
            AreaEffectCloud cloud = new AreaEffectCloud(l, t.getX(), t.getY(), t.getZ());
            cloud.setRadius(2.5f);
            cloud.setDuration(100);
            cloud.setRadiusPerTick(0f);
            cloud.setWaitTime(15);
            cloud.setOwner(this);
            cloud.setParticle(new DustParticleOptions(new Vector3f(0.4f, 0.05f, 0.5f), 1.5f));
            cloud.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
            l.addFreshEntity(cloud);
            l.sendParticles(ParticleTypes.SQUID_INK, t.getX(), t.getY() + 0.1, t.getZ(), 30, 1.2, 0.05, 1.2, 0);
            l.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.PHANTOM_BITE, SoundSource.HOSTILE, 1f, 0.5f);
        }
    }

    @Override
    public float getVoicePitch() {
        return 0.5f;
    }
}
