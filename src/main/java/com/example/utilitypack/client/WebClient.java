package com.example.utilitypack.client;

import com.example.utilitypack.item.WebShooterItem;
import com.example.utilitypack.net.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Web swinging. Hold the button: a web shoots to wherever you're looking (up to 64 blocks) and you
 * swing on it like a pendulum. Let go to fly off with your speed.
 * W pumps the swing, sneak reels the web in, jump lets go with a hop. Dual Hand: right-click is the
 * right web, left-click the left; with both on, they pull you in tight, and letting go of both
 * slingshots you forward.
 */
public final class WebClient {
    private static final double RANGE = 64, HAND_Y = 1.3;
    /** [right, left] */
    private static final Vec3[] anchor = new Vec3[2];
    private static final double[] length = new double[2];
    private static final boolean[] wasDown = new boolean[2];
    private static int bothTicks, lastRelease = -100, tick, flyTicks;
    private static boolean jumpWasDown;

    private static final class Line {
        Vec3 at;
        int age;
    }

    /** entity id -> [right, left] web lines (other players; yours come from your own state) */
    private static final Map<Integer, Line[]> LINES = new HashMap<>();

    private WebClient() {}

    private static WebShooterItem held(Player p) {
        return p.getMainHandItem().getItem() instanceof WebShooterItem w ? w : null;
    }

    public static boolean holdingDual() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        WebShooterItem w = held(mc.player);
        return w != null && w.dual;
    }

    public static boolean holdingAny() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && held(mc.player) != null;
    }

    public static void packet(Net.WebLine m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && m.entityId() == mc.player.getId()) return;
        Line[] ls = LINES.computeIfAbsent(m.entityId(), k -> new Line[2]);
        if (!m.on()) {
            ls[m.hand()] = null;
            if (ls[0] == null && ls[1] == null) LINES.remove(m.entityId());
            return;
        }
        Vec3 at = new Vec3(m.x(), m.y(), m.z());
        if (ls[m.hand()] == null || ls[m.hand()].at.distanceToSqr(at) > 0.01) {
            Line l = new Line();
            l.at = at;
            ls[m.hand()] = l;
        }
    }

    /** Before vanilla handles the keys: swallow clicks so nothing gets placed, used or broken. */
    public static void tickStart() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || held(mc.player) == null) return;
        while (mc.options.keyUse.consumeClick()) { }
        if (held(mc.player).dual) while (mc.options.keyAttack.consumeClick()) { }
    }

    private static void attach(LocalPlayer p, int hand) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        p.swing(hand == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        if (hit.getType() == HitResult.Type.MISS) {
            p.playSound(SoundEvents.FISHING_BOBBER_THROW, 0.5f, 2f);
            return;
        }
        Vec3 at = hit.getLocation();
        anchor[hand] = at;
        Vec3 from = p.position().add(0, HAND_Y, 0);
        length[hand] = Math.max(2.0, from.distanceTo(at) * 0.9); // a little shorter than the gap: it pulls you into the swing
        Net.CHANNEL.sendToServer(new Net.WebState((byte) hand, true, at.x, at.y, at.z));
        if (p.onGround()) p.setDeltaMovement(p.getDeltaMovement().add(0, 0.42, 0));
    }

    private static void detach(int hand) {
        if (anchor[hand] == null) return;
        anchor[hand] = null;
        Net.CHANNEL.sendToServer(new Net.WebState((byte) hand, false, 0, 0, 0));
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        tick++;
        for (Line[] ls : LINES.values()) for (Line l : ls) if (l != null) l.age++;
        if (p == null) {
            LINES.clear();
            anchor[0] = anchor[1] = null;
            return;
        }
        WebShooterItem item = held(p);
        if (item == null || !p.isAlive() || p.isSpectator() || p.isPassenger()) {
            detach(0);
            detach(1);
            wasDown[0] = wasDown[1] = false;
            flyTicks = 0;
            return;
        }
        boolean free = mc.screen == null;
        boolean[] down = {free && mc.options.keyUse.isDown(), free && item.dual && mc.options.keyAttack.isDown()};
        for (int h = 0; h < 2; h++) {
            if (down[h] && !wasDown[h]) attach(p, h);
            if (!down[h] && wasDown[h] && anchor[h] != null) {
                boolean slingshot = item.dual && bothTicks >= 10 && tick - lastRelease <= 6;
                detach(h);
                lastRelease = tick;
                flyTicks = 60;
                if (slingshot) {
                    // let go of both after pulling tight: fling forward
                    Vec3 v = p.getDeltaMovement().scale(1.3).add(p.getLookAngle().scale(0.7)).add(0, 0.25, 0);
                    p.setDeltaMovement(v);
                    p.playSound(SoundEvents.CROSSBOW_SHOOT, 1f, 0.8f);
                    bothTicks = 0;
                }
            }
            wasDown[h] = down[h];
        }
        boolean jump = free && mc.options.keyJump.isDown();
        boolean any = anchor[0] != null || anchor[1] != null;
        if (any && jump && !jumpWasDown && !p.onGround()) {
            // web jump: let go of everything with a hop
            detach(0);
            detach(1);
            p.setDeltaMovement(p.getDeltaMovement().add(p.getLookAngle().scale(0.3)).add(0, 0.55, 0));
            flyTicks = 60;
            any = false;
        }
        jumpWasDown = jump;
        bothTicks = anchor[0] != null && anchor[1] != null ? bothTicks + 1 : bothTicks > 0 && tick - lastRelease <= 6 ? bothTicks : 0;

        if (any) {
            Vec3 v = p.getDeltaMovement();
            if (!p.onGround()) v = new Vec3(v.x * 1.09, v.y, v.z * 1.09); // undo most of the air drag: keep your momentum
            if (p.zza > 0) v = v.add(p.getLookAngle().scale(0.035));    // pump
            boolean both = anchor[0] != null && anchor[1] != null;
            for (int h = 0; h < 2; h++) {
                if (anchor[h] == null) continue;
                if (p.isShiftKeyDown()) length[h] = Math.max(1.5, length[h] - 0.35);
                else if (both) length[h] = Math.max(1.5, length[h] - 0.2);
            }
            Vec3 hand = p.position().add(0, HAND_Y, 0);
            for (int it = 0; it < 2; it++) {
                for (int h = 0; h < 2; h++) {
                    if (anchor[h] == null) continue;
                    Vec3 next = hand.add(v);
                    Vec3 d = next.subtract(anchor[h]);
                    double len = d.length();
                    if (len > length[h]) v = anchor[h].add(d.scale(length[h] / len)).subtract(hand);
                }
            }
            double sp = v.length();
            if (sp > 2.5) v = v.scale(2.5 / sp);
            p.setDeltaMovement(v);
            p.fallDistance = 0;
        } else if (flyTicks > 0) {
            // still flying from a swing: less drag than normal
            flyTicks--;
            if (p.onGround() || p.isInWater()) flyTicks = 0;
            else {
                Vec3 v = p.getDeltaMovement();
                p.setDeltaMovement(v.x * 1.05, v.y, v.z * 1.05);
            }
            p.fallDistance = 0;
        }
    }

    // ------------------------------------------------------------------ drawing the webs

    public static void render(PoseStack ps, Camera cam, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean mine = anchor[0] != null || anchor[1] != null;
        if (!mine && LINES.isEmpty()) return;
        Vec3 cp = cam.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityCutoutNoCull(Afterimages.white());
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f m = ps.last().pose();
        for (int h = 0; h < 2; h++) {
            if (anchor[h] == null) continue;
            Vec3 from = handPos(mc.player, h, partial, cam, true);
            strand(vc, m, from.subtract(cp), anchor[h].subtract(cp));
        }
        for (Map.Entry<Integer, Line[]> e : LINES.entrySet()) {
            Entity ent = mc.level.getEntity(e.getKey());
            if (!(ent instanceof Player pl)) continue;
            for (int h = 0; h < 2; h++) {
                Line l = e.getValue()[h];
                if (l == null) continue;
                Vec3 from = handPos(pl, h, partial, cam, false);
                float shot = Math.min(1f, (l.age + partial) / 3f); // the web flies out over a few ticks
                Vec3 to = from.add(l.at.subtract(from).scale(shot));
                strand(vc, m, from.subtract(cp), to.subtract(cp));
            }
        }
        buffers.endBatch(type);
    }

    private static Vec3 handPos(Player p, int hand, float partial, Camera cam, boolean local) {
        Minecraft mc = Minecraft.getInstance();
        if (local && mc.options.getCameraType().isFirstPerson() && p == mc.player) {
            Vector3f look = cam.getLookVector(), left = cam.getLeftVector(), up = cam.getUpVector();
            float side = hand == 0 ? -0.35f : 0.35f;
            return cam.getPosition().add(look.x() * 0.5 + left.x() * side - up.x() * 0.3,
                    look.y() * 0.5 + left.y() * side - up.y() * 0.3, look.z() * 0.5 + left.z() * side - up.z() * 0.3);
        }
        float yaw = (float) Math.toRadians(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw)).scale(0.38);
        Vec3 base = p.getPosition(partial).add(0, p.isCrouching() ? 1.15 : 1.4, 0);
        return hand == 0 ? base.add(right) : base.subtract(right);
    }

    private static void strand(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b) {
        Vec3 dir = b.subtract(a);
        if (dir.lengthSqr() < 1e-4) return;
        Vec3 mid = a.add(b).scale(0.5);
        Vec3 perp = dir.cross(mid).normalize().scale(0.025); // face the camera (which sits at the origin here)
        if (!Double.isFinite(perp.x)) return;
        quad(vc, m, a.add(perp), a.subtract(perp), b.subtract(perp), b.add(perp), 0.96f);
        // a second, fainter strand twisted around it so it reads as webbing
        Vec3 perp2 = perp.cross(dir.normalize()).scale(0.6);
        quad(vc, m, a.add(perp2), a.subtract(perp2), b.subtract(perp2), b.add(perp2), 0.8f);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float c) {
        for (Vec3 v : new Vec3[]{p0, p1, p2, p3}) {
            vc.vertex(m, (float) v.x, (float) v.y, (float) v.z).color(c, c, c, 1f).uv(0.5f, 0.5f)
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        }
    }

    public static void reset() {
        anchor[0] = anchor[1] = null;
        LINES.clear();
        flyTicks = 0;
    }
}
