package com.example.utilitypack.client;

import com.example.utilitypack.gravity.GravityDisrupterBlockEntity;
import com.example.utilitypack.net.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Walking on walls and ceilings inside a Gravity Disrupter's bubble ("sticky walls").
 * Your collision box stays upright like normal; what changes is which way is "down" for your movement,
 * your camera and your body. Walk into a wall to step onto it, walk up into a ceiling to hang from it,
 * walk down onto the floor to get off. Jump pushes off, sneak lets go.
 *
 * Faces: 0 = floor (normal), 1 = ceiling, 2..5 = a wall, as the Direction (3D data value) the wall is in.
 */
public final class GravityClient {
    private static final int TURN_TICKS = 8;

    /** One player's frame: which surface, and the smooth turn onto it. */
    static final class Frame {
        int face;
        Quaternionf from = new Quaternionf(), to = new Quaternionf();
        int fromFace;
        float t = 1, prevT = 1;
        float ly, lp, prevLy, prevLp;

        Quaternionf rot(float partial) {
            float k = ease(Mth.lerp(partial, prevT, t));
            return new Quaternionf(from).slerp(to, k);
        }

        void set(int f) {
            if (f == face && t >= 1) return;
            from = rot(1);
            fromFace = face;
            to = target(f);
            face = f;
            t = prevT = 0;
        }

        void tick() {
            prevT = t;
            t = Math.min(1, t + 1f / TURN_TICKS);
            prevLy = ly;
            prevLp = lp;
        }

        boolean active() {
            return face != 0 || t < 1;
        }
    }

    private static final Frame ME = new Frame();
    private static final Map<Integer, Frame> OTHERS = new HashMap<>();
    private static float fwd, strafe;
    private static boolean jump, sneak, jumpWas;
    private static int lost, sendTimer;
    private static float lastYaw, lastPitch;

    private GravityClient() {}

    static float ease(float x) {
        return x * x * (3 - 2 * x);
    }

    static Quaternionf target(int face) {
        if (face == 0) return new Quaternionf();
        if (face == 1) return new Quaternionf().rotationX((float) Math.PI);
        Vector3f n = normal(face);
        return new Quaternionf().rotationTo(new Vector3f(0, 1, 0), n);
    }

    /** "Up" for a face: away from the surface. */
    static Vector3f normal(int face) {
        if (face == 0) return new Vector3f(0, 1, 0);
        if (face == 1) return new Vector3f(0, -1, 0);
        Direction d = Direction.from3DDataValue(face);
        return new Vector3f(-d.getStepX(), 0, -d.getStepZ());
    }

    /** Where your feet are, relative to your (upright) position, on a face. */
    static Vec3 feet(int face, float height) {
        if (face == 0) return Vec3.ZERO;
        if (face == 1) return new Vec3(0, height, 0);
        Vector3f n = normal(face);
        return new Vec3(-n.x() * 0.3, height / 2, -n.z() * 0.3);
    }

    static Vec3 feet(Frame f, float partial, float height) {
        float k = ease(Mth.lerp(partial, f.prevT, f.t));
        return feet(f.fromFace, height).lerp(feet(f.face, height), k);
    }

    public static boolean active() {
        return ME.active();
    }

    // ------------------------------------------------------------------ input

    /** From MovementInputUpdateEvent: take your keys, and keep vanilla from walking/jumping with them on a wall. */
    public static void input(net.minecraft.client.player.Input in) {
        fwd = in.forwardImpulse;
        strafe = in.leftImpulse;
        jump = in.jumping;
        sneak = in.shiftKeyDown;
        if (ME.face != 0) {
            in.forwardImpulse = 0;
            in.leftImpulse = 0;
            in.jumping = false;
            in.shiftKeyDown = false;
            in.up = in.down = in.left = in.right = false;
        }
    }

    /** Mouse movement (Entity.turn). On a surface it turns your local view instead. */
    public static boolean turn(double dYaw, double dPitch) {
        if (!ME.active()) return false;
        ME.ly += (float) dYaw * 0.15f;
        ME.lp = Mth.clamp(ME.lp + (float) dPitch * 0.15f, -90f, 90f);
        return true;
    }

    // ------------------------------------------------------------------ ticking

    private static boolean inBubble(Player p) {
        Vec3 c = p.getBoundingBox().getCenter();
        for (GravityDisrupterBlockEntity be : GravityDisrupterBlockEntity.CLIENT) {
            if (be.getLevel() != p.level() || be.isRemoved()) continue;
            double r = be.radiusNow(1);
            if (r > 1 && c.distanceToSqr(be.getBlockPos().getCenter()) < r * r) return true;
        }
        return false;
    }

    private static boolean blocked(LocalPlayer p, Direction d) {
        AABB bb = p.getBoundingBox().move(d.getStepX() * 0.12, d.getStepY() * 0.12, d.getStepZ() * 0.12);
        return !p.level().noCollision(p, bb);
    }

    private static void attach(LocalPlayer p, int face) {
        if (ME.face == 0 && face != 0) {
            // start from where you're actually looking
            ME.ly = p.getYRot();
            ME.lp = p.getXRot();
            ME.prevLy = ME.ly;
            ME.prevLp = ME.lp;
        }
        ME.set(face);
        lost = 0;
        sendTimer = 0;
        if (face != 0) p.playSound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_STEP, 0.6f, 0.6f);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        for (GravityDisrupterBlockEntity be : GravityDisrupterBlockEntity.CLIENT) be.clientTick();
        for (Frame f : OTHERS.values()) f.tick();
        LocalPlayer p = mc.player;
        if (p == null) {
            reset();
            return;
        }
        ME.tick();
        boolean can = !p.isSpectator() && !p.getAbilities().flying && !p.isPassenger() && !p.isFallFlying() && p.isAlive() && !p.isInWater();
        boolean bubble = can && inBubble(p);

        if (ME.face == 0) {
            if (bubble && fwd > 0 && p.horizontalCollision && mc.screen == null) {
                Direction best = null;
                double bestDot = 0.3;
                Vec3 look = p.getLookAngle();
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    double dot = look.x * d.getStepX() + look.z * d.getStepZ();
                    if (dot > bestDot && blocked(p, d)) {
                        bestDot = dot;
                        best = d;
                    }
                }
                if (best != null) attach(p, best.get3DDataValue());
            }
        } else if (!bubble) {
            attach(p, 0);
        } else if (jump && !jumpWas) {
            Vector3f n = normal(ME.face);
            attach(p, 0);
            p.setDeltaMovement(n.x() * 0.45, Math.max(0.2, n.y() * 0.45), n.z() * 0.45);
        } else if (sneak) {
            attach(p, 0);
        } else {
            walk(p, mc);
        }
        jumpWas = jump;

        // keep the server (and everyone else) in the loop
        if (--sendTimer <= 0 || ME.face != lastSentFace) {
            if (ME.face != 0 || lastSentFace != 0) Net.CHANNEL.sendToServer(new Net.GravityState((byte) ME.face, ME.ly, ME.lp));
            lastSentFace = ME.face;
            sendTimer = 4;
        }
    }

    private static int lastSentFace;

    private static void walk(LocalPlayer p, Minecraft mc) {
        Vector3f n = normal(ME.face);
        Direction into = ME.face == 1 ? Direction.UP : Direction.from3DDataValue(ME.face);
        // walking, in the surface's own frame, then turned into the world
        float yaw = ME.ly * Mth.DEG_TO_RAD;
        float s = strafe, f = fwd;
        float len = Mth.sqrt(s * s + f * f);
        if (len > 1) {
            s /= len;
            f /= len;
        }
        double speed = mc.options.keySprint.isDown() ? 0.17 : 0.11;
        Vector3f local = new Vector3f(s * Mth.cos(yaw) - f * Mth.sin(yaw), 0, f * Mth.cos(yaw) + s * Mth.sin(yaw)).mul((float) speed);
        Vector3f world = target(ME.face).transform(local);
        Vec3 v = new Vec3(world.x() - n.x() * 0.1, world.y() - n.y() * 0.1, world.z() - n.z() * 0.1);
        p.setDeltaMovement(v);
        p.fallDistance = 0;

        // what's around you decides which surface you're on next
        if (ME.face == 1) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (blocked(p, d) && world.x() * d.getStepX() + world.z() * d.getStepZ() > 0.02) {
                    attach(p, d.get3DDataValue());
                    return;
                }
            }
        } else {
            if (world.y() > 0.02 && blocked(p, Direction.UP)) {
                attach(p, 1);
                return;
            }
            if (world.y() < -0.02 && (p.onGround() || blocked(p, Direction.DOWN))) {
                attach(p, 0);
                return;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (d == into || d == into.getOpposite()) continue;
                if (blocked(p, d) && world.x() * d.getStepX() + world.z() * d.getStepZ() > 0.02) {
                    attach(p, d.get3DDataValue());
                    return;
                }
            }
        }
        if (!blocked(p, into)) {
            if (++lost >= 2) {
                if (ME.face != 1 && world.y() > 0) {
                    // walked off the top of a wall: hop up onto it
                    attach(p, 0);
                    p.setDeltaMovement(into.getStepX() * 0.3, 0.45, into.getStepZ() * 0.3);
                } else attach(p, 0);
            }
        } else lost = 0;
    }

    public static void other(Net.GravityOther m) {
        Frame f = OTHERS.computeIfAbsent(m.entityId(), k -> new Frame());
        f.set(m.face());
        f.ly = m.yaw();
        f.lp = m.pitch();
        if (m.face() == 0 && f.t >= 1) OTHERS.remove(m.entityId());
    }

    public static void reset() {
        ME.face = 0;
        ME.from = new Quaternionf();
        ME.to = new Quaternionf();
        ME.t = ME.prevT = 1;
        OTHERS.clear();
        lastSentFace = 0;
    }

    // ------------------------------------------------------------------ camera

    /** View rotation for this frame: yaw, pitch, roll (or null to leave the vanilla camera alone). */
    public static float[] cameraAngles(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!ME.active() || mc.player == null) return null;
        Quaternionf r = ME.rot(partial);
        float ly = ME.ly, lp = ME.lp;
        // view = Rx(pitch) Ry(yaw + 180) in the surface's frame, then the frame's rotation undone
        Quaternionf view = new Quaternionf().rotationX(lp * Mth.DEG_TO_RAD).rotateY((ly + 180f) * Mth.DEG_TO_RAD).mul(new Quaternionf(r).conjugate());
        Matrix3f m = new Matrix3f().set(view);
        // view = Rz(a) Rx(b) Ry(c)
        float b = (float) Math.asin(Mth.clamp(m.get(1, 2), -1f, 1f));
        float c = (float) Math.atan2(-m.get(0, 2), m.get(2, 2));
        float a = (float) Math.atan2(-m.get(1, 0), m.get(1, 1));
        float yaw = c * Mth.RAD_TO_DEG - 180f, pitch = b * Mth.RAD_TO_DEG, roll = a * Mth.RAD_TO_DEG;
        // the world-space look goes on your entity, so aiming, breaking and placing match what you see
        Vector3f look = new Quaternionf(r).transform(new Vector3f(-Mth.sin(ly * Mth.DEG_TO_RAD) * Mth.cos(lp * Mth.DEG_TO_RAD),
                -Mth.sin(lp * Mth.DEG_TO_RAD), Mth.cos(ly * Mth.DEG_TO_RAD) * Mth.cos(lp * Mth.DEG_TO_RAD)));
        float wy = (float) Math.toDegrees(Math.atan2(-look.x(), look.z()));
        float wp = (float) Math.toDegrees(Math.asin(Mth.clamp(-look.y(), -1, 1)));
        LocalPlayer p = mc.player;
        p.setYRot(wy);
        p.setXRot(wp);
        p.yRotO = wy;
        p.xRotO = wp;
        p.yHeadRot = p.yHeadRotO = wy;
        return new float[]{yaw, pitch, roll};
    }

    /** Where the camera sits (eyes along your new "up"), or null for vanilla. */
    public static Vec3 cameraPos(Entity e, boolean detached, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (e != mc.player || !ME.active()) return null;
        Quaternionf r = ME.rot(partial);
        Vec3 base = e.getPosition(partial).add(feet(ME, partial, e.getBbHeight()));
        Vector3f eye = r.transform(new Vector3f(0, e.getEyeHeight(), 0));
        Vec3 pos = base.add(eye.x(), eye.y(), eye.z());
        if (detached) {
            Vec3 look = mc.player.getLookAngle();
            pos = pos.subtract(look.scale(4));
        }
        return pos;
    }

    // ------------------------------------------------------------------ body

    private static float sBody, sBodyO, sHead, sHeadO, sX, sXO;
    private static boolean pushed;

    public static void preRender(Player p, PoseStack ps, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Frame f = p == mc.player ? ME : OTHERS.get(p.getId());
        pushed = false;
        if (f == null || !f.active()) return;
        ps.pushPose();
        pushed = true;
        Vec3 feet = feet(f, partial, p.getBbHeight());
        ps.translate(feet.x, feet.y, feet.z);
        ps.mulPose(f.rot(partial));
        // the model faces your local view
        sBody = p.yBodyRot;
        sBodyO = p.yBodyRotO;
        sHead = p.yHeadRot;
        sHeadO = p.yHeadRotO;
        sX = p.getXRot();
        sXO = p.xRotO;
        float ly = Mth.lerp(partial, f.prevLy, f.ly);
        p.yBodyRot = p.yBodyRotO = p.yHeadRot = p.yHeadRotO = ly;
        p.setXRot(f.lp);
        p.xRotO = f.lp;
    }

    public static void postRender(Player p, PoseStack ps) {
        if (!pushed) return;
        pushed = false;
        ps.popPose();
        p.yBodyRot = sBody;
        p.yBodyRotO = sBodyO;
        p.yHeadRot = sHead;
        p.yHeadRotO = sHeadO;
        p.setXRot(sX);
        p.xRotO = sXO;
    }
}
