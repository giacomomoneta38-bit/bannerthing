package com.example.utilitypack.roaring;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Darkner Husk (common: a distorted shadow that flickers short distances toward you) and the
 * Titan's Herald (mini-boss: big, guards the Fountain, calls more husks). Neither attacks the Usurper.
 */
public class RoaringMob extends Monster {
    private final boolean herald;
    private final ServerBossEvent bar;
    private int blink = 60, summon = 200;

    public RoaringMob(EntityType<? extends RoaringMob> type, Level level, boolean herald) {
        super(type, level);
        this.herald = herald;
        this.xpReward = herald ? 120 : 8;
        this.bar = herald ? new ServerBossEvent(Component.literal("Titan's Herald").withStyle(ChatFormatting.DARK_PURPLE),
                BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10) : null;
        if (herald) setPersistenceRequired();
    }

    public static RoaringMob husk(EntityType<? extends RoaringMob> t, Level l) {
        return new RoaringMob(t, l, false);
    }

    public static RoaringMob herald(EntityType<? extends RoaringMob> t, Level l) {
        return new RoaringMob(t, l, true);
    }

    public boolean isHerald() {
        return herald;
    }

    public static AttributeSupplier.Builder huskAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.MOVEMENT_SPEED, 0.29).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ARMOR, 4);
    }

    public static AttributeSupplier.Builder heraldAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ATTACK_DAMAGE, 11)
                .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.ARMOR, 10)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
    }

    private boolean notUsurper(LivingEntity e) {
        return !(e instanceof Player p) || !Roaring.isUsurper(p);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, RoaringMob.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::notUsurper));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return notUsurper(target) && super.canAttack(target);
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return !herald && d > 96 * 96;
    }

    @Override
    public boolean fireImmune() {
        return herald;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel l)) return;
        if (tickCount % 3 == 0) l.sendParticles(Roaring.DARK, getX(), getY(0.5), getZ(), herald ? 4 : 1, 0.3, getBbHeight() * 0.3, 0.3, 0);
        LivingEntity t = getTarget();
        // the unsettling bit: they skip forward in short flickers
        if (t != null && --blink <= 0) {
            blink = 50 + random.nextInt(60);
            double d = distanceTo(t);
            if (d > 4 && d < 16) {
                Vec3 to = t.position().subtract(position()).normalize().scale(Math.min(4, d - 2));
                Vec3 dest = position().add(to);
                if (l.noCollision(this, getBoundingBox().move(to))) {
                    l.sendParticles(Roaring.DARK, getX(), getY(0.5), getZ(), 12, 0.2, 0.5, 0.2, 0);
                    teleportTo(dest.x, dest.y, dest.z);
                    l.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.5f, 0.4f);
                }
            }
        }
        if (herald) {
            if (bar != null) bar.setProgress(getHealth() / getMaxHealth());
            // never wander far from the Fountain
            RoaringData d = Roaring.data(l.getServer());
            if (d.fountain != null && tickCount % 20 == 0 && distanceToSqr(Vec3.atCenterOf(d.fountain)) > 20 * 20) {
                BlockPos f = d.fountain;
                getNavigation().moveTo(f.getX() + 0.5, f.getY() + 1, f.getZ() + 0.5, 1.2);
                setTarget(null);
            }
            if (t != null && --summon <= 0) {
                summon = 240;
                for (int i = 0; i < 3; i++) Roaring.spawnNear(l, this, com.example.utilitypack.registry.ModEntities.DARKNER_HUSK.get().create(l), false);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 2f, 0.5f);
                l.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 2, getZ(), 60, 1, 1.5, 1, 0.2);
            }
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        if (bar != null) bar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        if (bar != null) bar.removePlayer(p);
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return com.example.utilitypack.registry.ModSounds.HUSK_IDLE.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource src) {
        return com.example.utilitypack.registry.ModSounds.HUSK_HURT.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return com.example.utilitypack.registry.ModSounds.HUSK_DEATH.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return herald ? 140 : 100;
    }

    @Override
    protected float getSoundVolume() {
        return herald ? 2.0f : 1.0f;
    }

    @Override
    public float getVoicePitch() {
        // the Herald is the same thing, only far bigger and deeper
        return (herald ? 0.55f : 1.0f) + (random.nextFloat() - 0.5f) * 0.12f;
    }
}
