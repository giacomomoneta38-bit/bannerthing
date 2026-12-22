package com.example.kickoff;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * How the ball moves. The server runs this for the real ball, and your client runs the very same code to draw
 * the lineup, so the preview is where the ball really goes.
 *
 * Spin is an angular vector: spinning about the vertical curls the ball left/right (the Magnus effect),
 * spinning about the sideways axis makes it dip (topspin) or float (backspin).
 */
public final class BallPhysics {
    public static final double R = 0.25;          // ball radius, blocks
    public static final double GRAVITY = 0.04;
    public static final double MAGNUS = 0.011;
    public static final double BOUNCE = 0.55, POST_BOUNCE = 0.85, NET_BOUNCE = 0.08;
    /** The Strong Ball: harder, and it bends a lot more. */
    public static final double STRONG_SPEED = 1.35, STRONG_SPIN = 1.7, SUPER_SPEED = 1.35, PERFECT_SPEED = 1.15, MAX_SPEED = 3.6;

    private BallPhysics() {}

    public static final class State {
        public Vec3 pos, vel, spin;
        public boolean onGround;
        /** How strongly spin bends this ball (the Strong Ball bends more). */
        public double magnus = 1;

        public State(Vec3 pos, Vec3 vel, Vec3 spin) {
            this.pos = pos;
            this.vel = vel;
            this.spin = spin;
        }
    }

    public interface Events {
        /** It hit a block hard enough to bounce. post = a goalpost (the bouncy ding), net = goal wiring. */
        default void bounce(BlockPos at, double impact, boolean post, boolean net) {}
    }

    private static final Events NONE = new Events() {};

    public static void step(Level level, State s) {
        step(level, s, NONE);
    }

    public static void step(Level level, State s, Events ev) {
        Vec3 v = s.vel;
        // spin bends the flight
        if (s.spin.lengthSqr() > 1e-6 && !s.onGround) v = v.add(s.spin.cross(v).scale(MAGNUS * s.magnus));
        if (!s.onGround) v = v.add(0, -GRAVITY, 0);
        v = v.scale(0.993);

        // move, bouncing off whatever's in the way (a few bounces a tick at most)
        Vec3 move = v;
        Vec3 pos = s.pos;
        for (int i = 0; i < 4 && move.lengthSqr() > 1e-8; i++) {
            Vec3 dir = move.normalize();
            Vec3 end = pos.add(move).add(dir.scale(R));
            BlockHitResult hit = level.clip(new ClipContext(pos, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
            if (hit.getType() == HitResult.Type.MISS) {
                pos = pos.add(move);
                break;
            }
            double travel = Math.max(0, hit.getLocation().distanceTo(pos) - R);
            double left = Math.max(0, move.length() - travel);
            pos = pos.add(dir.scale(travel));
            Direction face = hit.getDirection();
            Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
            var hitState = level.getBlockState(hit.getBlockPos());
            boolean post = hitState.is(Kickoff.GOALPOST.get());
            boolean net = hitState.is(Kickoff.WIRING.get());
            double e = post ? POST_BOUNCE : net ? NET_BOUNCE : BOUNCE;
            double vn = v.dot(n);
            if (vn < 0) {
                Vec3 normal = n.scale(vn), tangent = v.subtract(normal);
                // the net swallows the ball; the turf and walls just scuff it a little
                v = tangent.scale(net ? 0.35 : face == Direction.UP ? 0.92 : 0.85).subtract(normal.scale(e));
                if (-vn > 0.08) ev.bounce(hit.getBlockPos(), -vn, post, net);
                s.spin = s.spin.scale(0.7);
            }
            move = v.lengthSqr() > 1e-8 ? v.normalize().scale(left) : Vec3.ZERO;
            pos = pos.add(n.scale(0.001));
        }

        // rolling on the ground
        BlockHitResult below = level.clip(new ClipContext(pos, pos.add(0, -(R + 0.04), 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
        s.onGround = below.getType() != HitResult.Type.MISS && below.getDirection() == Direction.UP && v.y <= 0.02;
        if (s.onGround) {
            if (v.y < 0 && v.y > -0.12) v = new Vec3(v.x, 0, v.z);
            if (v.y <= 0) pos = new Vec3(pos.x, below.getLocation().y + R, pos.z);
            v = new Vec3(v.x * 0.965, v.y, v.z * 0.965);
            if (Math.abs(v.x) < 0.003 && Math.abs(v.z) < 0.003) v = new Vec3(0, v.y, 0);
            s.spin = s.spin.scale(0.9);
        } else {
            s.spin = s.spin.scale(0.992);
        }
        // never end up inside a block
        if (!level.getBlockState(BlockPos.containing(pos)).getCollisionShape(level, BlockPos.containing(pos)).isEmpty()
                && level.getBlockState(BlockPos.containing(pos)).isCollisionShapeFullBlock(level, BlockPos.containing(pos))) {
            pos = pos.add(0, 0.5, 0);
        }
        s.pos = pos;
        s.vel = v;
    }

    /** Is the ball (at this centre) inside a goal? Returns that goal's block, or null. */
    public static BlockPos inGoal(Level level, Vec3 pos) {
        AABB bb = new AABB(pos.subtract(R * 0.6, R * 0.6, R * 0.6), pos.add(R * 0.6, R * 0.6, R * 0.6));
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(bb.minX, bb.minY, bb.minZ), BlockPos.containing(bb.maxX, bb.maxY, bb.maxZ))) {
            if (level.getBlockState(p).is(Kickoff.GOAL.get())) return p.immutable();
        }
        return null;
    }

    // ------------------------------------------------------------------ kicks

    /**
     * A kick, in the kicker's own terms.
     * power 0..1, curl -1..1 (+ = bends right), top -1..1 (+ = topspin, dips; - = backspin, floats),
     * chip = a lofted chip shot, pass = a quick low pass along the ground.
     */
    public record Kick(float yaw, float pitch, float power, float curl, float top, boolean chip, boolean pass,
                       boolean strong, boolean perfect, boolean volley) {
        /** A plain kick on a normal ball. */
        public Kick(float yaw, float pitch, float power, float curl, float top, boolean chip, boolean pass) {
            this(yaw, pitch, power, curl, top, chip, pass, false, false, false);
        }

        /** A perfect release on the Strong Ball. */
        public boolean superShot() {
            return strong && perfect && !pass && !chip;
        }

        public Kick {
            power = Mth.clamp(power, 0, 1);
            curl = Mth.clamp(curl, -1, 1);
            top = Mth.clamp(top, -1, 1);
        }

        public Vec3 velocity() {
            double yr = Math.toRadians(yaw);
            Vec3 f = new Vec3(-Math.sin(yr), 0, Math.cos(yr));
            double speed, el;
            if (pass) {
                speed = 0.55 + power * 0.5;
                el = 2;
            } else if (chip) {
                speed = (0.35 + power * 1.0);
                el = Mth.clamp(-pitch + 38, 30, 65);
            } else {
                speed = 0.35 + power * 1.45;
                el = Mth.clamp(-pitch + 4, -4, 40);
            }
            if (volley) {
                speed = 0.5 + power * 1.1;
                el = Mth.clamp(-pitch, -25, 35);
            }
            if (strong) speed *= STRONG_SPEED;
            if (perfect && !pass) speed *= superShot() ? PERFECT_SPEED * SUPER_SPEED : PERFECT_SPEED;
            speed = Math.min(speed, MAX_SPEED);
            double er = Math.toRadians(el);
            return f.scale(Math.cos(er) * speed).add(0, Math.sin(er) * speed, 0);
        }

        public Vec3 spin() {
            double yr = Math.toRadians(yaw);
            Vec3 f = new Vec3(-Math.sin(yr), 0, Math.cos(yr));
            Vec3 right = new Vec3(-f.z, 0, f.x);
            double t = chip ? Math.min(top, 0) - 0.5 : top;
            // about the vertical: curl (sign so + bends right); about the sideways axis: dip or float
            return new Vec3(0, -curl, 0).add(right.scale(-t)).scale(pass ? 0.4 : volley ? 0.6 : 1.0);
        }
    }
}
