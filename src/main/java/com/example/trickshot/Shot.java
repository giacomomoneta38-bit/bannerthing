package com.example.trickshot;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Your shot settings, and the physics that bends an arrow with them. Shared by the server (which moves
 * the real arrow) and the client (which draws the preview), so the line you see is the path it takes.
 *
 * curve     which way it bends (or spirals, or zigzags)
 * strength  how hard it bends, 0..10 (10 is enough to loop back at you)
 * start     how many blocks it flies before the bend kicks in
 * range     0 = a normal arc; otherwise it flies dead straight (no drop) for this many blocks, then falls
 * power     launch speed in percent (50..250); damage goes with speed, like vanilla
 * homing    chases the target you aimed at (or the closest one in front of you) at full speed, no drop
 * bounces   ricochet: flies straight at full speed, bounces off this many walls, then dives for the target
 *           (and keeps bouncing and chasing until it hits). 0 = off
 */
public record Shot(Curve curve, int strength, int start, int range, int power, boolean homing, int bounces) {
    public enum Curve {
        NONE("No curve"), LEFT("Left"), RIGHT("Right"), UP("Up"), DOWN("Down"), SPIRAL("Spiral"), ZIGZAG("Zigzag");

        public final String label;

        Curve(String label) {
            this.label = label;
        }

        public Curve next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    public static final int MAX_BOUNCES = 10;
    public static final int MAX_STRENGTH = 10, MAX_START = 40, MAX_RANGE = 150, MIN_RANGE = 10, MIN_POWER = 50, MAX_POWER = 250;
    public static final Shot DEFAULT = new Shot(Curve.NONE, 5, 0, 0, 100, false, 0);

    public Shot {
        if (curve == null) curve = Curve.NONE;
        strength = Mth.clamp(strength, 0, MAX_STRENGTH);
        start = Mth.clamp(start, 0, MAX_START);
        range = range < MIN_RANGE ? 0 : Math.min(range, MAX_RANGE);
        power = Mth.clamp(power, MIN_POWER, MAX_POWER);
        bounces = Mth.clamp(bounces, 0, MAX_BOUNCES);
    }

    /** Needs a target picked when it's fired. */
    public boolean seeks() {
        return homing || bounces > 0;
    }

    public boolean plain() {
        return (curve == Curve.NONE || strength == 0) && range == 0 && power == 100 && !homing && bounces == 0;
    }

    public void write(FriendlyByteBuf b) {
        b.writeByte(curve.ordinal());
        b.writeByte(strength);
        b.writeByte(start);
        b.writeShort(range);
        b.writeShort(power);
        b.writeBoolean(homing);
        b.writeByte(bounces);
    }

    public static Shot read(FriendlyByteBuf b) {
        int c = b.readByte();
        Curve[] cs = Curve.values();
        return new Shot(c >= 0 && c < cs.length ? cs[c] : Curve.NONE, b.readByte(), b.readByte(), b.readShort(), b.readShort(), b.readBoolean(), b.readByte());
    }

    /** One arrow's progress through its flight. */
    public static final class Flight {
        public final Shot shot;
        public final double speed;
        public double travelled;
        public int age, bendAge, bounced;
        public boolean dropped;

        /** Ricochet: still working through its walls (flies dead straight, no drop). */
        public boolean ricocheting() {
            return shot.bounces > 0 && bounced < shot.bounces;
        }

        /** Chasing its target now. */
        public boolean chasing() {
            return shot.homing || (shot.bounces > 0 && bounced >= shot.bounces);
        }

        /** Should hitting a block bounce it (instead of sticking)? */
        public boolean bounceOffBlocks(boolean hasTarget) {
            return ricocheting() || (shot.bounces > 0 && hasTarget);
        }

        /** Bounce: mirror the velocity off the face it hit, keeping full speed. */
        public Vec3 bounce(Vec3 v, net.minecraft.core.Direction face) {
            bounced++;
            Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
            Vec3 r = v.subtract(n.scale(2 * v.dot(n)));
            return r.lengthSqr() > 1e-6 ? r.normalize().scale(speed) : n.scale(speed);
        }

        public Flight(Shot shot, Vec3 launch) {
            this.shot = shot;
            this.speed = launch.length();
        }

        /**
         * Runs after the arrow's own tick (which already moved it, slowed it by 1 % and pulled it down 0.05).
         * Returns the velocity for next tick.
         */
        public Vec3 step(Vec3 v, Vec3 moved, Vec3 pos, Vec3 target) {
            travelled += moved.length();
            age++;
            if (ricocheting()) {
                // dead straight at full speed until it's used up its walls
                v = v.add(0, 0.05, 0);
                return v.lengthSqr() > 1e-6 ? v.normalize().scale(speed) : v;
            }
            if (chasing() && target != null) {
                // turn hard toward the target and keep full launch speed
                Vec3 want = target.subtract(pos);
                if (want.lengthSqr() > 1e-6) {
                    Vec3 d = v.lengthSqr() > 1e-6 ? v.normalize() : want.normalize();
                    d = d.lerp(want.normalize(), 0.35);
                    if (d.lengthSqr() > 1e-6) return d.normalize().scale(speed);
                }
            }
            boolean straight = shot.range > 0 && !dropped;
            if (straight && travelled >= shot.range) dropped = true;
            if (shot.range > 0 && !straight) {
                // past its range: it gives up and falls hard
                return new Vec3(v.x * 0.85, v.y - 0.12, v.z * 0.85);
            }
            if (straight) v = v.add(0, 0.05, 0); // no drop while it's in range
            if (shot.curve != Curve.NONE && shot.strength > 0 && travelled >= shot.start) {
                double a = 0.025 * shot.strength;
                Vec3 dir = v.lengthSqr() < 1e-6 ? Vec3.ZERO : v.normalize();
                Vec3 right = rightOf(dir);
                Vec3 up = right.cross(dir).normalize();
                Vec3 push = switch (shot.curve) {
                    case LEFT -> right.scale(-a);
                    case RIGHT -> right.scale(a);
                    case UP -> up.scale(a);
                    case DOWN -> up.scale(-a);
                    case SPIRAL -> right.scale(Math.cos(bendAge * 0.5) * a).add(up.scale(Math.sin(bendAge * 0.5) * a));
                    case ZIGZAG -> right.scale((Math.sin(bendAge * 0.4) >= 0 ? 1 : -1) * a * 1.5);
                    default -> Vec3.ZERO;
                };
                bendAge++;
                double len = v.length();
                v = v.add(push);
                // bend the path, don't speed it up
                if (v.lengthSqr() > 1e-6) v = v.normalize().scale(len);
            }
            // in range, hold the launch speed (no air drag)
            if (straight && v.lengthSqr() > 1e-6) v = v.normalize().scale(speed);
            return v;
        }
    }

    /** Who a homing shot goes after: whatever's under your aim (up to 96 blocks), else the closest thing within 30 degrees, 64 blocks. */
    public static net.minecraft.world.entity.LivingEntity homingTarget(net.minecraft.world.entity.player.Player shooter, Vec3 eye, Vec3 look) {
        return homingTarget(shooter, eye, look, false);
    }

    /**
     * ricochet = you're aiming at a wall, so the target may be out of sight: anything within 30 degrees counts
     * even behind blocks, and failing that, the closest thing within 48 blocks in any direction.
     */
    public static net.minecraft.world.entity.LivingEntity homingTarget(net.minecraft.world.entity.player.Player shooter, Vec3 eye, Vec3 look, boolean ricochet) {
        var level = shooter.level();
        Vec3 end = eye.add(look.scale(96));
        var wall = level.clip(new net.minecraft.world.level.ClipContext(eye, end, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, shooter));
        Vec3 stop = wall.getLocation();
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, shooter, eye, stop,
                new net.minecraft.world.phys.AABB(eye, stop).inflate(1.0), e -> e instanceof net.minecraft.world.entity.LivingEntity le
                        && le.isAlive() && !e.isSpectator() && e != shooter, 0.5f);
        if (hit != null) return (net.minecraft.world.entity.LivingEntity) hit.getEntity();
        net.minecraft.world.entity.LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, shooter.getBoundingBox().inflate(64),
                le -> le != shooter && le.isAlive() && !le.isSpectator() && !(le instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > 64 || dist < 0.5) continue;
            double cos = to.normalize().dot(look);
            if (cos < Math.cos(Math.toRadians(30))) continue;
            double score = dist * (2 - cos);
            if (score < bestScore && (ricochet || shooter.hasLineOfSight(e))) {
                bestScore = score;
                best = e;
            }
        }
        if (best == null && ricochet) {
            double bestD = 48 * 48;
            for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, shooter.getBoundingBox().inflate(48),
                    le -> le != shooter && le.isAlive() && !le.isSpectator() && !(le instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
                double d = e.distanceToSqr(shooter);
                if (d < bestD) {
                    bestD = d;
                    best = e;
                }
            }
        }
        return best;
    }

    /** The flat right-hand side of a direction of travel (straight up/down: any). */
    public static Vec3 rightOf(Vec3 d) {
        Vec3 flat = new Vec3(d.x, 0, d.z);
        if (flat.lengthSqr() < 1e-6) return new Vec3(1, 0, 0);
        flat = flat.normalize();
        return new Vec3(-flat.z, 0, flat.x);
    }
}
