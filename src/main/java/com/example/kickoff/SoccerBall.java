package com.example.kickoff;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * The ball. The server owns its movement (BallPhysics); clients just draw it, rolling.
 * Possession: walk into a slow ball and it sticks to your feet while you dribble. Sprint into someone's ball to
 * tackle. Shots and passes come in from the client (Net.KickPacket).
 */
public class SoccerBall extends Entity {
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(SoccerBall.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> RED = SynchedEntityData.defineId(SoccerBall.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BLUE = SynchedEntityData.defineId(SoccerBall.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FROZEN = SynchedEntityData.defineId(SoccerBall.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STRONG = SynchedEntityData.defineId(SoccerBall.class, EntityDataSerializers.BOOLEAN);
    /** 0 none, 1 power (sparks), 2 perfect (flames), 3 SUPER (fire storm) */
    private static final EntityDataAccessor<Integer> TRAIL = SynchedEntityData.defineId(SoccerBall.class, EntityDataSerializers.INT);

    private final BallPhysics.State state = new BallPhysics.State(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO);
    private Vec3 home;
    private UUID lastKicker;
    private String lastKickerName = "";
    private int noTrap, ownedFor, stealCooldown, trailTicks;
    private ServerPlayer kicker;
    private ServerPlayer owner;
    /** Moved by the Former Striker cutscene, not by physics. */
    private boolean scripted;

    private double lx, ly, lz;
    private int lerpSteps;

    /** Client: how the ball is turned, for drawing it rolling. */
    public final Quaternionf orient = new Quaternionf(), prevOrient = new Quaternionf();

    public SoccerBall(EntityType<? extends SoccerBall> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** x, y, z = where the ball's centre goes. */
    public void placeAt(double x, double y, double z) {
        home = new Vec3(x, y, z);
        state.pos = home;
        setPos(x, y - BallPhysics.R, z);
    }

    /** The centre of the ball. */
    public Vec3 center() {
        return position().add(0, BallPhysics.R, 0);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(OWNER, -1);
        entityData.define(RED, 0);
        entityData.define(BLUE, 0);
        entityData.define(FROZEN, 0);
        entityData.define(STRONG, false);
        entityData.define(TRAIL, 0);
    }

    public boolean strong() {
        return entityData.get(STRONG);
    }

    public void setStrong(boolean s) {
        entityData.set(STRONG, s);
        state.magnus = s ? BallPhysics.STRONG_SPIN : 1;
    }

    public int trail() {
        return entityData.get(TRAIL);
    }

    public int ownerId() {
        return entityData.get(OWNER);
    }

    public int redScore() {
        return entityData.get(RED);
    }

    public int blueScore() {
        return entityData.get(BLUE);
    }

    public boolean frozen() {
        return entityData.get(FROZEN) > 0;
    }

    private void setOwner(ServerPlayer p) {
        owner = p;
        ownedFor = 0;
        entityData.set(OWNER, p == null ? -1 : p.getId());
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            clientRoll();
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (home == null) home = center();
        state.pos = center();
        state.magnus = strong() ? BallPhysics.STRONG_SPIN : 1;
        if (noTrap > 0) noTrap--;
        if (stealCooldown > 0) stealCooldown--;

        int frozen = entityData.get(FROZEN);
        if (frozen > 0) {
            // caught in the net after a goal; then back to the kickoff spot
            state.vel = state.vel.scale(0.6);
            state.spin = Vec3.ZERO;
            if (--frozen == 0) {
                state.pos = home;
                state.vel = Vec3.ZERO;
                level.sendParticles(ParticleTypes.POOF, home.x, home.y, home.z, 12, 0.2, 0.2, 0.2, 0.02);
                level.playSound(null, home.x, home.y, home.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 1f, 1.2f);
            } else BallPhysics.step(level, state);
            entityData.set(FROZEN, frozen);
            commit();
            return;
        }

        if (scripted) {
            commit();
            return;
        }
        if (owner != null) dribble(level);
        else trap(level);

        BallPhysics.step(level, state, new BallPhysics.Events() {
            @Override
            public void bounce(BlockPos at, double impact, boolean post, boolean net) {
                if (net) level.playSound(null, at, SoundEvents.WOOL_PLACE, SoundSource.NEUTRAL, 1f, 0.7f);
                else if (post) level.playSound(null, at, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, (float) Math.min(0.6, impact), 1.9f);
                else level.playSound(null, state.pos.x, state.pos.y, state.pos.z, SoundEvents.SLIME_BLOCK_STEP, SoundSource.NEUTRAL,
                        (float) Math.min(1.0, impact * 1.5), 1.3f);
            }
        });

        bodies(level);
        trails(level);

        BlockPos goal = BallPhysics.inGoal(level, state.pos);
        if (goal != null) scored(level, goal);
        if (state.pos.y < level.getMinBuildHeight() - 10) {
            state.pos = home;
            state.vel = Vec3.ZERO;
            setOwner(null);
        }
        commit();
    }

    private void commit() {
        setPos(state.pos.x, state.pos.y - BallPhysics.R, state.pos.z);
        setDeltaMovement(state.vel);
    }

    /**
     * Players get in the way: a fast ball cannons off whoever it hits (blocks, saves). A SUPER SHOT from the
     * Strong Ball doesn't stop: it bowls them over and keeps going.
     */
    private void bodies(ServerLevel level) {
        double speed = state.vel.length();
        if (speed < 0.35) return;
        var box = new net.minecraft.world.phys.AABB(state.pos, state.pos).inflate(BallPhysics.R + 0.1);
        for (Player o : level.getEntitiesOfClass(Player.class, box, pl -> !pl.isSpectator())) {
            if (o == kicker && noTrap > 3) continue; // not your own foot as it leaves
            Vec3 c = o.getBoundingBox().getCenter();
            Vec3 n = state.pos.subtract(c);
            n = new Vec3(n.x, n.y * 0.5, n.z);
            if (n.lengthSqr() < 1e-6) n = state.vel.scale(-1);
            n = n.normalize();
            Vec3 push = state.vel.normalize().scale(Math.min(2.0, speed * (strong() ? 1.1 : 0.5))).add(0, 0.25, 0);
            if (trail() == 3) {
                o.push(push.x * 1.6, push.y + 0.3, push.z * 1.6);
                o.hurtMarked = true;
                level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.6f);
                level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
                continue;
            }
            double vn = state.vel.dot(n);
            if (vn < 0) state.vel = state.vel.subtract(n.scale(1.4 * vn)).scale(0.6);
            if (strong()) {
                o.push(push.x, push.y, push.z);
                o.hurtMarked = true;
            }
            state.spin = state.spin.scale(0.3);
            noTrap = 4;
            setTrail(0, 0);
            level.playSound(null, state.pos.x, state.pos.y, state.pos.z, SoundEvents.WOOL_HIT, SoundSource.PLAYERS, 1.2f, 0.8f);
            break;
        }
    }

    private void setTrail(int kind, int ticks) {
        entityData.set(TRAIL, kind);
        trailTicks = ticks;
    }

    private void trails(ServerLevel level) {
        int kind = trail();
        Vec3 c = state.pos;
        if (kind > 0) {
            if (--trailTicks <= 0 || state.vel.lengthSqr() < 0.09) setTrail(0, 0);
            switch (kind) {
                case 1 -> level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 3, 0.05, 0.05, 0.05, 0.02);
                case 2 -> {
                    level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 4, 0.06, 0.06, 0.06, 0.01);
                    level.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 1, 0.05, 0.05, 0.05, 0.0);
                }
                case 3 -> {
                    level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 10, 0.12, 0.12, 0.12, 0.03);
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y, c.z, 6, 0.1, 0.1, 0.1, 0.02);
                    level.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 1, 0.05, 0.05, 0.05, 0);
                    if (tickCount % 3 == 0) level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 2, 0.1, 0.1, 0.1, 0.01);
                }
                default -> {
                }
            }
        } else if (state.vel.lengthSqr() > 1.0) {
            level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    /** The ball at your feet, running ahead of you as you move. */
    private void dribble(ServerLevel level) {
        ServerPlayer p = owner;
        if (p.isRemoved() || !p.isAlive() || p.isSpectator() || p.level() != level || p.distanceToSqr(state.pos) > 9) {
            setOwner(null);
            return;
        }
        ownedFor++;
        double yr = Math.toRadians(p.getYRot());
        Vec3 f = new Vec3(-Math.sin(yr), 0, Math.cos(yr));
        double ahead = p.isSprinting() ? 1.25 : 0.85;
        Vec3 target = p.position().add(f.scale(ahead));
        Vec3 pull = target.subtract(state.pos);
        Vec3 v = new Vec3(pull.x * 0.45, state.vel.y, pull.z * 0.45);
        // a jump with the ball pops it up a little
        if (p.getDeltaMovement().y > 0.3 && state.onGround) v = v.add(0, 0.25, 0);
        state.vel = v;
        state.spin = Vec3.ZERO;
        // someone sprinting into it takes it
        if (stealCooldown == 0 && ownedFor > 10) {
            for (Player o : level.players()) {
                if (o == p || o.isSpectator() || !o.isSprinting()) continue;
                if (o.position().distanceToSqr(state.pos) < 0.9 * 0.9 && o instanceof ServerPlayer sp) {
                    setOwner(sp);
                    stealCooldown = 30;
                    level.playSound(null, state.pos.x, state.pos.y, state.pos.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7f, 1.4f);
                    sp.displayClientMessage(Component.literal("Tackled!").withStyle(s -> s.withColor(0x55FF55)), true);
                    p.displayClientMessage(Component.literal(sp.getGameProfile().getName() + " took the ball").withStyle(s -> s.withColor(0xFF5555)), true);
                    return;
                }
            }
        }
    }

    /** Nobody has it: a player walking into a slowish ball takes control of it. */
    private void trap(ServerLevel level) {
        if (noTrap > 0) return;
        double speed = new Vec3(state.vel.x, 0, state.vel.z).length();
        if (speed > 0.75 || state.pos.y - groundBelow() > 1.2) return;
        for (Player o : level.players()) {
            if (o.isSpectator() || !(o instanceof ServerPlayer sp)) continue;
            Vec3 d = o.position().subtract(state.pos);
            if (d.x * d.x + d.z * d.z < 0.75 * 0.75 && Math.abs(o.getY() - (state.pos.y - BallPhysics.R)) < 1.0) {
                setOwner(sp);
                level.playSound(null, state.pos.x, state.pos.y, state.pos.z, SoundEvents.WOOL_STEP, SoundSource.PLAYERS, 0.8f, 1.2f);
                return;
            }
        }
    }

    private double groundBelow() {
        return state.onGround ? state.pos.y - BallPhysics.R : state.pos.y - 99;
    }

    // ------------------------------------------------------------------ Former Striker

    public void beginScript() {
        scripted = true;
        setOwner(null);
        state.vel = Vec3.ZERO;
        state.spin = Vec3.ZERO;
    }

    public void scriptTo(Vec3 c) {
        state.vel = c.subtract(state.pos);
        state.pos = c;
        commit();
    }

    public void endScript() {
        scripted = false;
    }

    /** The strike: dead straight, no spin, faster than anything else. */
    public void formerStrike(ServerPlayer p, Vec3 vel) {
        scripted = false;
        setOwner(null);
        state.vel = vel;
        state.spin = Vec3.ZERO;
        state.onGround = false;
        noTrap = 20;
        kicker = p;
        lastKicker = p.getUUID();
        lastKickerName = p.getGameProfile().getName();
        setTrail(3, 120);
        ServerLevel level = (ServerLevel) level();
        Vec3 c = state.pos;
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        for (Player o : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(5), pl -> pl != p && !pl.isSpectator())) {
            Vec3 away = o.position().subtract(c).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : away.normalize();
            o.push(away.x * 1.5, 0.6, away.z * 1.5);
            o.hurtMarked = true;
        }
        for (ServerPlayer o : level.players()) if (o.distanceToSqr(this) < 32 * 32) Net.to(o, new Net.ShakePacket(o == p ? 14 : 10));
        commit();
    }

    /** A kick from a player (already checked by the packet handler). */
    public void kick(ServerPlayer p, BallPhysics.Kick k) {
        if (frozen() || scripted || FormerStriker.inCutscene(p)) return;
        if (FormerStriker.armed(p) && !k.pass() && !k.volley()) {
            boolean mine0 = owner == p;
            if (!mine0 && state.pos.subtract(p.position()).lengthSqr() > 2.6 * 2.6) return;
            FormerStriker.start(p, this);
            return;
        }
        boolean mine = owner == p;
        Vec3 fromFeet = state.pos.subtract(p.position());
        if (!mine && fromFeet.lengthSqr() > 2.6 * 2.6) return;
        if (!mine && owner != null && stealCooldown > 0) return;
        boolean airborne = !state.onGround && state.pos.y - p.getY() > 0.6;
        if (k.volley() && !airborne && !mine) return;
        setOwner(null);
        k = new BallPhysics.Kick(k.yaw(), k.pitch(), k.power(), k.curl(), k.top(), k.chip(), k.pass(), strong(), strong() && k.perfect() && k.power() >= 1f, k.volley());
        state.vel = k.velocity();
        state.spin = k.spin();
        state.onGround = false;
        kicker = p;
        // lift it off the turf so the shot starts clean
        state.pos = state.pos.add(0, 0.02, 0);
        noTrap = 10;
        lastKicker = p.getUUID();
        lastKickerName = p.getGameProfile().getName();
        ServerLevel level = (ServerLevel) level();
        float pitch = k.pass() ? 1.3f : 0.8f + k.power() * 0.4f;
        Vec3 c = state.pos;
        level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.6f + k.power() * 0.6f, pitch);
        if (k.superShot()) {
            // SUPER SHOT: a boom, a shockwave that knocks everyone nearby off their feet, and the screen shakes
            setTrail(3, 60);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.6f, 1.3f);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.5f, 0.6f);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 60, 0.3, 0.2, 0.3, 0.25);
            for (Player o : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(4.5), pl -> pl != p && !pl.isSpectator())) {
                Vec3 away = o.position().subtract(c).multiply(1, 0, 1);
                away = away.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : away.normalize();
                o.push(away.x * 1.2, 0.5, away.z * 1.2);
                o.hurtMarked = true;
            }
            for (ServerPlayer o : level.players()) if (o.distanceToSqr(this) < 24 * 24) Net.to(o, new Net.ShakePacket(o == p ? 10 : 7));
        } else if (!k.pass() && k.power() > 0.7f) {
            setTrail(1, 30);
            level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 8, 0.1, 0.1, 0.1, 0.05);
        }
        if (k.volley()) level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1f, 0.9f);
        commit();
    }

    private void scored(ServerLevel level, BlockPos goalPos) {
        GoalBlock.Team net = level.getBlockState(goalPos).getValue(GoalBlock.TEAM);
        GoalBlock.Team scorers = net.other();
        if (scorers == GoalBlock.Team.RED) entityData.set(RED, redScore() + 1);
        else entityData.set(BLUE, blueScore() + 1);
        entityData.set(FROZEN, 70);
        setOwner(null);
        state.vel = state.vel.scale(0.15); // the net takes it
        String who = lastKickerName.isEmpty() ? "Someone" : lastKickerName;
        Vec3 c = state.pos;
        for (int i = 0; i < 4; i++)
            level.sendParticles(ParticleTypes.FIREWORK, c.x, c.y + 1, c.z, 40, 1.2, 1.0, 1.2, 0.15);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y + 0.5, c.z, 60, 1.0, 0.8, 1.0, 0.4);
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(this) < 96 * 96)
                Net.to(p, new Net.GoalPacket(scorers.ordinal(), who, redScore(), blueScore()));
        }
    }

    // ------------------------------------------------------------------ players

    @Override
    public boolean hurt(DamageSource src, float amount) {
        // a left-click on the ball: a quick toe-poke where you're looking (knocks it off whoever had it)
        if (!level().isClientSide() && !scripted && src.getEntity() instanceof ServerPlayer p) {
            if (owner != null && owner != p && stealCooldown > 0) return true;
            kick(p, new BallPhysics.Kick(p.getYRot(), p.getXRot(), 0.25f, 0, 0, false, true));
        }
        return true;
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        if (p.isSecondaryUseActive() && p.getItemInHand(hand).isEmpty()) {
            if (!level().isClientSide()) {
                var item = strong() ? Kickoff.STRONG_BALL_ITEM.get() : Kickoff.BALL_ITEM.get();
                if (!p.getAbilities().instabuild || !p.getInventory().contains(new ItemStack(item)))
                    if (!p.getInventory().add(new ItemStack(item))) spawnAtLocation(item);
                discard();
            }
            return InteractionResult.sidedSuccess(level().isClientSide());
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isAttackable() {
        return true;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return false;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(strong() ? Kickoff.STRONG_BALL_ITEM.get() : Kickoff.BALL_ITEM.get());
    }

    // ------------------------------------------------------------------ client: rolling

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        lx = x;
        ly = y;
        lz = z;
        lerpSteps = 2;
    }

    private void clientRoll() {
        prevOrient.set(orient);
        Vec3 before = position();
        if (lerpSteps > 0) {
            setPos(getX() + (lx - getX()) / lerpSteps, getY() + (ly - getY()) / lerpSteps, getZ() + (lz - getZ()) / lerpSteps);
            lerpSteps--;
        }
        Vec3 moved = new Vec3(getX() - before.x, 0, getZ() - before.z);
        double d = moved.length();
        if (d > 1e-4) {
            Vector3f axis = new Vector3f((float) moved.z, 0, (float) -moved.x).normalize();
            orient.premul(new Quaternionf().rotationAxis((float) (d / BallPhysics.R), axis));
            orient.normalize();
        }
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("HomeX")) home = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        entityData.set(RED, tag.getInt("Red"));
        entityData.set(BLUE, tag.getInt("Blue"));
        setStrong(tag.getBoolean("Strong"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (home != null) {
            tag.putDouble("HomeX", home.x);
            tag.putDouble("HomeY", home.y);
            tag.putDouble("HomeZ", home.z);
        }
        tag.putInt("Red", redScore());
        tag.putInt("Blue", blueScore());
        tag.putBoolean("Strong", strong());
    }
}
