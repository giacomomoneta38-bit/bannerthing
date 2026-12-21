package com.example.utilitypack.entity;

import com.example.utilitypack.core.Homing;
import com.example.utilitypack.module.CombatStaffs;
import com.example.utilitypack.registry.ModEntities;
import com.example.utilitypack.registry.ModItems;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Staff projectiles. One class, three kinds (by entity type):
 * - Void Bolt: fast, 12 blocks of range, 3 hearts of magic damage.
 * - Seeker Missile: slow, steers (not very well) toward its target, lives 15 s; walls kill it.
 * - Frost Shard: quick, short range, 1.5 hearts + Slowness II.
 * All of them stop on blocks and can be dodged.
 */
public class StaffBolt extends ThrowableItemProjectile {
    private int targetId = -1;
    private int life;

    public StaffBolt(EntityType<? extends StaffBolt> type, Level level) {
        super(type, level);
    }

    public StaffBolt(EntityType<? extends StaffBolt> type, LivingEntity owner, Level level) {
        super(type, owner, level);
    }

    public void setTarget(Entity target) {
        this.targetId = target == null ? -1 : target.getId();
    }

    private boolean is(EntityType<?> t) {
        return getType() == t;
    }

    @Override
    protected Item getDefaultItem() {
        if (is(ModEntities.SEEKER_MISSILE.get())) return ModItems.SEEKER_MISSILE.get();
        if (is(ModEntities.FROST_SHARD.get())) return ModItems.FROST_SHARD.get();
        if (is(ModEntities.MICRO_MISSILE.get())) return ModItems.MICRO_MISSILE.get();
        if (is(ModEntities.METEOR.get())) return ModItems.METEOR.get();
        if (is(ModEntities.GRAPPLE_HOOK.get())) return ModItems.GRAPPLE_HOOK.get();
        if (is(ModEntities.SUN_BOLT.get())) return ModItems.SUN_BOLT.get();
        if (is(ModEntities.ECLIPSE_ORB.get())) return ModItems.ECLIPSE_ORB.get();
        return ModItems.VOID_BOLT.get();
    }

    @Override
    protected boolean canHitEntity(Entity e) {
        // the meteor only bursts on the ground; its blast does the damage
        if (is(ModEntities.METEOR.get())) return false;
        return super.canHitEntity(e);
    }

    @Override
    protected float getGravity() {
        return 0f;
    }

    private int maxLife() {
        if (is(ModEntities.SEEKER_MISSILE.get())) return 300;  // 15 s
        if (is(ModEntities.FROST_SHARD.get())) return 13;      // ~20 blocks
        if (is(ModEntities.MICRO_MISSILE.get())) return 50;    // ~65 blocks
        if (is(ModEntities.METEOR.get())) return 60;
        if (is(ModEntities.GRAPPLE_HOOK.get())) return 13;     // ~30 blocks of rope
        if (is(ModEntities.SUN_BOLT.get())) return 25;
        if (is(ModEntities.ECLIPSE_ORB.get())) return 30;      // ~45 blocks
        return 8;                                              // 12 blocks at 1.5 blocks/tick
    }

    private ParticleOptions trail() {
        if (is(ModEntities.SEEKER_MISSILE.get())) return ParticleTypes.ELECTRIC_SPARK;
        if (is(ModEntities.FROST_SHARD.get())) return ParticleTypes.SNOWFLAKE;
        if (is(ModEntities.MICRO_MISSILE.get())) return ParticleTypes.SMOKE;
        if (is(ModEntities.METEOR.get())) return ParticleTypes.LARGE_SMOKE;
        if (is(ModEntities.GRAPPLE_HOOK.get())) return ParticleTypes.CRIT;
        if (is(ModEntities.SUN_BOLT.get())) return com.example.utilitypack.module.Swords.GOLD;
        if (is(ModEntities.ECLIPSE_ORB.get())) return com.example.utilitypack.module.Swords.BLACK;
        return ParticleTypes.REVERSE_PORTAL;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl) || isRemoved()) return;
        if (++life > maxLife()) {
            puff(sl);
            discard();
            return;
        }
        sl.sendParticles(trail(), getX(), getY(), getZ(), 2, 0.04, 0.04, 0.04, 0.0);
        if (is(ModEntities.SEEKER_MISSILE.get())) steer(sl);
        if (is(ModEntities.SUN_BOLT.get())) seekNearest(sl);
        if (is(ModEntities.ECLIPSE_ORB.get())) {
            sl.sendParticles(com.example.utilitypack.module.Swords.VIOLET, getX(), getY(), getZ(), 3, 0.15, 0.15, 0.15, 0);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 2, 0.1, 0.1, 0.1, 0.02);
        }
        if (is(ModEntities.SUN_BOLT.get())) sl.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        if (is(ModEntities.MICRO_MISSILE.get())) sl.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 1, 0.02, 0.02, 0.02, 0.0);
        if (is(ModEntities.METEOR.get())) {
            sl.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 8, 0.3, 0.3, 0.3, 0.02);
            sl.sendParticles(ParticleTypes.LAVA, getX(), getY(), getZ(), 1, 0.2, 0.2, 0.2, 0);
        }
        if (is(ModEntities.GRAPPLE_HOOK.get()) && getOwner() != null) rope(sl, getOwner().position().add(0, 1.2, 0), position());
    }

    /** Solstice motes: drift toward the nearest thing worth hitting. */
    private void seekNearest(ServerLevel sl) {
        if (!(getOwner() instanceof net.minecraft.world.entity.player.Player owner)) return;
        Entity t = targetId < 0 ? null : sl.getEntity(targetId);
        if (!(t instanceof LivingEntity lt) || !lt.isAlive()) {
            LivingEntity best = null;
            double bd = 12 * 12;
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12),
                    e -> com.example.utilitypack.module.Swords.canHit(e, owner))) {
                double d = e.distanceToSqr(this);
                if (d < bd) {
                    bd = d;
                    best = e;
                }
            }
            if (best == null) return;
            targetId = best.getId();
            t = best;
        }
        Vec3 v = getDeltaMovement();
        Vec3 to = t.getBoundingBox().getCenter().subtract(position());
        double[] n = Homing.steer(v.x, v.y, v.z, to.x, to.y, to.z, 0.15);
        setDeltaMovement(new Vec3(n[0], n[1], n[2]));
        hasImpulse = true;
    }

    /** Clumsy homing: it turns a few degrees a tick, so sharp jukes and walls beat it. */
    private void steer(ServerLevel sl) {
        Entity t = targetId < 0 ? null : sl.getEntity(targetId);
        Vec3 v = getDeltaMovement();
        double speed = CombatStaffs.SEEKER_SPEED;
        if (t instanceof LivingEntity target && target.isAlive()) {
            Vec3 to = target.getBoundingBox().getCenter().subtract(position());
            double[] n = Homing.steer(v.x, v.y, v.z, to.x, to.y, to.z, CombatStaffs.SEEKER_TURN);
            v = new Vec3(n[0], n[1], n[2]);
        }
        if (v.lengthSqr() > 1e-6) v = v.normalize().scale(speed);
        setDeltaMovement(v);
        hasImpulse = true;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!(level() instanceof ServerLevel sl)) return;
        Entity e = hit.getEntity();
        Entity owner = getOwner();
        if (is(ModEntities.MICRO_MISSILE.get()) || is(ModEntities.METEOR.get())) return; // they blow up in onHit
        if (is(ModEntities.SUN_BOLT.get())) {
            if (owner instanceof net.minecraft.world.entity.player.Player op && e instanceof LivingEntity le && !com.example.utilitypack.module.Swords.canHit(le, op)) return;
            e.hurt(CombatStaffs.magic(sl, this, owner), 3f);
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.1);
            sl.playSound(null, getX(), getY(), getZ(), com.example.utilitypack.registry.ModSounds.DAWN_HIT.get(), SoundSource.PLAYERS, 0.5f, 1.6f);
            return;
        }
        if (is(ModEntities.ECLIPSE_ORB.get())) {
            if (e instanceof LivingEntity le) com.example.utilitypack.module.Swords.eclipseHit(sl, this, owner, le);
            return;
        }
        if (is(ModEntities.GRAPPLE_HOOK.get())) {
            // hooked a creature: yank it toward you
            if (owner != null && e instanceof LivingEntity le) {
                Vec3 pull = owner.position().subtract(le.position()).normalize();
                le.setDeltaMovement(pull.scale(1.1).add(0, 0.35, 0));
                le.hurtMarked = true;
                e.hurt(damageSources().thrown(this, owner), 1f);
            }
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1f, 0.8f);
            return;
        }
        if (is(ModEntities.VOID_BOLT.get())) {
            e.hurt(CombatStaffs.magic(sl, this, owner), 6f);
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_HURT, SoundSource.PLAYERS, 0.6f, 1.6f);
        } else if (is(ModEntities.SEEKER_MISSILE.get())) {
            e.hurt(damageSources().thrown(this, owner), 3f);
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.8f, 1.4f);
        } else {
            if (e.hurt(damageSources().thrown(this, owner), 3f) && e instanceof LivingEntity le) {
                le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                le.setTicksFrozen(Math.max(le.getTicksFrozen(), 100));
            }
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.6f, 1.7f);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel sl) {
            Entity owner = getOwner();
            net.minecraft.world.entity.player.Player op = owner instanceof net.minecraft.world.entity.player.Player pl ? pl : null;
            if (is(ModEntities.MICRO_MISSILE.get())) {
                CombatStaffs.blast(sl, position(), op, this, 3.5, 7f, 0); // up to 3.5 hearts
                sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 3, 0.5, 0.5, 0.5, 0);
                sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1f, 1.3f);
            }
            if (is(ModEntities.METEOR.get())) {
                CombatStaffs.blast(sl, position(), op, this, 4.5, 8f, 80); // up to 4 hearts + 4 s of fire
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
                sl.sendParticles(ParticleTypes.LAVA, getX(), getY(), getZ(), 30, 1.5, 0.5, 1.5, 0);
                sl.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.2, getZ(), 80, 2.5, 0.2, 2.5, 0.05);
                sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 2f, 0.7f);
                sl.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.5f, 0.5f);
            }
            if (is(ModEntities.GRAPPLE_HOOK.get()) && hit.getType() == HitResult.Type.BLOCK && owner instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.example.utilitypack.module.FunStaffs.anchor(sp, hit.getLocation());
            }
            puff(sl);
            discard();
        }
    }

    private static void rope(ServerLevel sl, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        int n = (int) Math.min(60, d.length() * 2);
        for (int i = 0; i <= n; i++) {
            Vec3 q = a.add(d.scale((double) i / Math.max(1, n)));
            sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.75f, 0.65f, 0.45f), 0.5f), q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }

    public static void ropeLine(ServerLevel sl, Vec3 a, Vec3 b) {
        rope(sl, a, b);
    }

    private void puff(ServerLevel sl) {
        if (is(ModEntities.VOID_BOLT.get())) sl.sendParticles(ParticleTypes.PORTAL, getX(), getY(), getZ(), 20, 0.2, 0.2, 0.2, 0.4);
        else if (is(ModEntities.SEEKER_MISSILE.get())) sl.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.2);
        else sl.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.05);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Life", life);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        life = tag.getInt("Life");
    }
}
