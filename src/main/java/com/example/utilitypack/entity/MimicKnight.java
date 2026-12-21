package com.example.utilitypack.entity;

import com.example.utilitypack.item.sword.ChronosItem;
import com.example.utilitypack.item.sword.DawnwalkerItem;
import com.example.utilitypack.item.sword.LegendSword;
import com.example.utilitypack.item.sword.NightfallItem;
import com.example.utilitypack.item.staff.StaffItem;
import com.example.utilitypack.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Optional;
import java.util.UUID;

/**
 * The Mimic Knight: a grey copy of one player. It hunts only that player, copies whatever they're
 * holding (and fights like it: sweeps with swords, arrows with bows, tridents, sword skills), and
 * turns on anyone else who hits it. Others deal it half damage and take +25% from it.
 */
public class MimicKnight extends Monster {
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(MimicKnight.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> OWNER_NAME = SynchedEntityData.defineId(MimicKnight.class, EntityDataSerializers.STRING);
    private static final DustParticleOptions GREY = new DustParticleOptions(new Vector3f(0.6f, 0.6f, 0.62f), 1.2f);

    private int skill = 60, offline;

    public MimicKnight(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 60;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 60)
                .add(Attributes.ATTACK_DAMAGE, 3)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 64)
                .add(Attributes.ARMOR, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(OWNER, Optional.empty());
        entityData.define(OWNER_NAME, "");
    }

    public static MimicKnight spawnFor(ServerPlayer p, Vec3 at) {
        MimicKnight m = ModEntities.MIMIC_KNIGHT.get().create(p.serverLevel());
        if (m == null) return null;
        m.entityData.set(OWNER, Optional.of(p.getUUID()));
        m.entityData.set(OWNER_NAME, p.getGameProfile().getName());
        m.setCustomName(net.minecraft.network.chat.Component.literal("Mimic Knight").withStyle(net.minecraft.ChatFormatting.GRAY));
        // mirror the original's toughness
        var armor = m.getAttribute(Attributes.ARMOR);
        if (armor != null) armor.setBaseValue(Math.max(6, p.getArmorValue()));
        var hp = m.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(Math.max(60, p.getMaxHealth() * 2));
        m.setHealth(m.getMaxHealth());
        m.moveTo(at.x, at.y, at.z, p.getYRot() + 180, 0);
        m.copyWeapon(p);
        p.serverLevel().addFreshEntity(m);
        return m;
    }

    public Optional<UUID> owner() {
        return entityData.get(OWNER);
    }

    public String ownerName() {
        return entityData.get(OWNER_NAME);
    }

    public boolean isOwner(Entity e) {
        return e != null && owner().map(u -> u.equals(e.getUUID())).orElse(false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, this::isOwner));
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    // ------------------------------------------------------------------ copying

    private ServerPlayer ownerPlayer() {
        if (!(level() instanceof ServerLevel l)) return null;
        return owner().map(u -> l.getServer().getPlayerList().getPlayer(u)).orElse(null);
    }

    private void copyWeapon(ServerPlayer p) {
        ItemStack held = p.getMainHandItem().copy();
        held.setCount(1);
        if (!ItemStack.matches(held, getMainHandItem())) {
            setItemSlot(EquipmentSlot.MAINHAND, held);
            setDropChance(EquipmentSlot.MAINHAND, 0f); // a copy, never loot
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource src, int looting, boolean hit) {
        // drops nothing it copied
    }

    // ------------------------------------------------------------------ combat rules

    @Override
    public boolean hurt(DamageSource src, float amount) {
        Entity e = src.getEntity();
        if (e != null && !isOwner(e) && !(e instanceof MimicKnight)) amount *= 0.5f;
        return super.hurt(src, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean crit = onGround() && random.nextFloat() < 0.25f;
        boolean ok = super.doHurtTarget(target);
        if (ok && target instanceof LivingEntity le && level() instanceof ServerLevel l) {
            ItemStack w = getMainHandItem();
            if (crit) {
                le.hurtTime = 0;
                le.invulnerableTime = 0;
                le.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5f);
                l.sendParticles(ParticleTypes.CRIT, le.getX(), le.getY(0.6), le.getZ(), 10, 0.3, 0.3, 0.3, 0.2);
            }
            if (w.getItem() instanceof SwordItem) {
                // sweeping edge, like the original's
                for (LivingEntity o : l.getEntitiesOfClass(LivingEntity.class, le.getBoundingBox().inflate(1.0, 0.25, 1.0), x -> x != this && x != le)) {
                    if (o instanceof MimicKnight) continue;
                    o.knockback(0.4, Math.sin(getYRot() * Math.PI / 180), -Math.cos(getYRot() * Math.PI / 180));
                    o.hurt(damageSources().mobAttack(this), 1f + (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.3f);
                }
                l.sendParticles(ParticleTypes.SWEEP_ATTACK, le.getX(), le.getY(0.5), le.getZ(), 1, 0, 0, 0, 0);
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1f, 0.8f);
            }
        }
        return ok;
    }

    /** +25% against anyone who isn't its original. */
    public float scaleOutgoing(LivingEntity target, float amount) {
        return isOwner(target) ? amount : amount * 1.25f;
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel l)) return;
        if (tickCount % 4 == 0) l.sendParticles(GREY, getX(), getY(0.5), getZ(), 1, 0.25, 0.6, 0.25, 0);
        ServerPlayer o = ownerPlayer();
        if (o == null || o.level() != level()) {
            // its original left: it fades away
            if (++offline > 1200) vanish(l);
            return;
        }
        offline = 0;
        if (tickCount % 20 == 0) copyWeapon(o);
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive()) return;
        if (--skill > 0) return;
        ItemStack w = getMainHandItem();
        double d = distanceTo(t);
        if (w.getItem() instanceof BowItem || w.getItem() instanceof CrossbowItem) {
            if (d > 4) shootArrow(l, t, w.getItem() instanceof CrossbowItem);
            skill = w.getItem() instanceof CrossbowItem ? 35 : 25;
        } else if (w.getItem() instanceof TridentItem) {
            if (d > 5) throwTrident(l, t);
            skill = 50;
        } else if (w.getItem() instanceof DawnwalkerItem) {
            shoot(l, t, ModEntities.SUN_BOLT.get(), 1.3f, 3);
            skill = 40;
        } else if (w.getItem() instanceof NightfallItem) {
            shoot(l, t, ModEntities.ECLIPSE_ORB.get(), 1.4f, 1);
            skill = 70;
        } else if (w.getItem() instanceof ChronosItem || w.getItem() instanceof LegendSword) {
            // a slowing pulse
            for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6), x -> x != this && !(x instanceof MimicKnight)))
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1f, 0.5f);
            skill = 160;
        } else if (w.getItem() instanceof StaffItem) {
            shoot(l, t, ModEntities.VOID_BOLT.get(), 1.6f, 1);
            skill = 80;
        } else if (w.getItem() instanceof AxeItem && d < 3) {
            // overhead chop that knocks shields aside
            t.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.2f);
            if (t instanceof Player p) p.disableShield(true);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1f, 0.8f);
            skill = 100;
        } else if (d > 6 && d < 14 && onGround()) {
            // lunge, like a player sprint-jumping in
            Vec3 to = t.position().subtract(position()).multiply(1, 0, 1).normalize();
            setDeltaMovement(to.scale(0.9).add(0, 0.42, 0));
            hasImpulse = true;
            skill = 60;
        } else {
            skill = 20;
        }
    }

    private void shoot(ServerLevel l, LivingEntity t, EntityType<StaffBolt> type, float speed, int n) {
        for (int i = 0; i < n; i++) {
            StaffBolt b = new StaffBolt(type, this, l);
            Vec3 eye = getEyePosition();
            b.setPos(eye.x, eye.y - 0.2, eye.z);
            Vec3 v = t.getEyePosition().subtract(eye).normalize();
            double spread = (i - (n - 1) / 2.0) * 0.15;
            b.shoot(v.x + spread * v.z, v.y, v.z - spread * v.x, speed, 0f);
            l.addFreshEntity(b);
        }
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1f, 1.2f);
    }

    private void shootArrow(ServerLevel l, LivingEntity t, boolean crossbow) {
        Arrow a = new Arrow(l, this);
        a.pickup = AbstractArrow.Pickup.DISALLOWED;
        double dx = t.getX() - getX(), dz = t.getZ() - getZ();
        double dy = t.getY(0.33) - a.getY();
        double dist = Math.sqrt(dx * dx + dz * dz);
        a.shoot(dx, dy + dist * 0.2, dz, crossbow ? 3.0f : 2.4f, 2f);
        a.setBaseDamage(crossbow ? 3.5 : 2.5);
        l.addFreshEntity(a);
        l.playSound(null, getX(), getY(), getZ(), crossbow ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.ARROW_SHOOT, SoundSource.HOSTILE, 1f, 1f);
    }

    private void throwTrident(ServerLevel l, LivingEntity t) {
        ThrownTrident tr = new ThrownTrident(l, this, getMainHandItem().copy());
        tr.pickup = AbstractArrow.Pickup.DISALLOWED;
        double dx = t.getX() - getX(), dz = t.getZ() - getZ();
        double dy = t.getY(0.33) - tr.getY();
        double dist = Math.sqrt(dx * dx + dz * dz);
        tr.shoot(dx, dy + dist * 0.15, dz, 2.2f, 2f);
        l.addFreshEntity(tr);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_THROW, SoundSource.HOSTILE, 1f, 1f);
    }

    public void vanish(ServerLevel l) {
        l.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(1), getZ(), 30, 0.3, 0.8, 0.3, 0.02);
        discard();
    }

    @Override
    public void die(DamageSource src) {
        super.die(src);
        if (level() instanceof ServerLevel l) {
            l.sendParticles(GREY, getX(), getY(1), getZ(), 60, 0.4, 0.9, 0.4, 0);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.2f, 0.6f);
            ServerPlayer o = ownerPlayer();
            if (o != null) o.displayClientMessage(net.minecraft.network.chat.Component.literal("Your reflection shatters. For now.")
                    .withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC), false);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        owner().ifPresent(u -> tag.putUUID("Owner", u));
        tag.putString("OwnerName", ownerName());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) entityData.set(OWNER, Optional.of(tag.getUUID("Owner")));
        entityData.set(OWNER_NAME, tag.getString("OwnerName"));
    }
}
