package com.example.kickoff.client;

import com.example.kickoff.BallPhysics;
import com.example.kickoff.GoalBlock;
import com.example.kickoff.Kickoff;
import com.example.kickoff.Net;
import com.example.kickoff.SoccerBall;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Playing: with the ball at your feet (or right in front of you), hold right-click to charge a shot.
 * While charging you plant your foot: A/D add curl, W adds topspin (dips), S adds backspin (floats),
 * hold sneak when you let go for a chip. A line shows exactly where it'll go (green if it's going in).
 * Left-click while dribbling = a quick pass. H = shoulder view.
 */
public final class KickoffClient {
    static final KeyMapping SHOULDER = new KeyMapping("key.kickoff.shoulder", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.kickoff");

    private static boolean shoulder;
    private static boolean charging;
    private static int chargeTicks;
    private static float curl, top;
    private static SoccerBall chargeBall;
    private static Path lineup;

    private static String goalText = "", goalSub = "";
    private static int goalColor, goalTicks;
    /** A shot's name popping up for a moment ("CURLER!", "SUPER SHOT!"). */
    private static String callout = "";
    private static int calloutColor, calloutTicks;
    private static int shakeTicks, shakeMax;

    private record Path(List<Vec3> points, List<Integer> bounces, boolean goal) {}

    private KickoffClient() {}

    // ------------------------------------------------------------------ which ball

    /** The ball you could kick right now: yours, or one at your feet in front of you. */
    static SoccerBall kickable(LocalPlayer p) {
        SoccerBall best = null;
        double bestD = Double.MAX_VALUE;
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(4), e -> e instanceof SoccerBall)) {
            SoccerBall b = (SoccerBall) e;
            if (b.frozen()) continue;
            if (b.ownerId() == p.getId()) return b;
            Vec3 d = b.center().subtract(p.position());
            double dist = d.length();
            if (dist > 2.4) continue;
            Vec3 flat = new Vec3(d.x, 0, d.z);
            if (flat.lengthSqr() > 0.04 && flat.normalize().dot(p.getLookAngle().multiply(1, 0, 1).normalize()) < 0.2) continue;
            if (dist < bestD) {
                bestD = dist;
                best = b;
            }
        }
        return best;
    }

    static boolean mine(LocalPlayer p, SoccerBall b) {
        return b != null && b.ownerId() == p.getId();
    }

    // ------------------------------------------------------------------ setup

    @Mod.EventBusSubscriber(modid = Kickoff.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(Kickoff.BALL.get(), BallRenderer::new);
        }

        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(SHOULDER);
        }
    }

    @Mod.EventBusSubscriber(modid = Kickoff.MODID, value = Dist.CLIENT)
    public static final class Game {
        /** Right-click charges a shot, left-click passes: only when there's a ball to kick. */
        @SubscribeEvent
        public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p == null || event.getHand() != InteractionHand.MAIN_HAND) return;
            SoccerBall b = kickable(p);
            if (b == null) return;
            boolean mine = mine(p, b);
            if (event.isUseItem()) {
                // sneak + right-click on a loose ball you're looking at picks it up instead
                if (!mine && p.isShiftKeyDown() && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh && eh.getEntity() == b) return;
                if (!mine && !p.getMainHandItem().isEmpty()) return;
                event.setCanceled(true);
                event.setSwingHand(false);
                // a ball in the air: no time to wind up, hit it first time
                double up = b.center().y - p.getY();
                if (!mine && !charging && up > 0.6 && b.getDeltaMovement().y > -2) {
                    boolean header = up > 1.3;
                    Net.CHANNEL.sendToServer(new Net.KickPacket(b.getId(), p.getYRot(), p.getXRot(), header ? 0.55f : 0.9f, 0, 0, false, false, false, true));
                    p.swing(InteractionHand.MAIN_HAND);
                    callout(header ? "HEADER!" : "VOLLEY!", 0xFFFFFF55);
                    return;
                }
                if (!charging) {
                    charging = true;
                    chargeTicks = 0;
                    curl = top = 0;
                    chargeBall = b;
                }
            } else if (event.isAttack() && mine) {
                event.setCanceled(true);
                event.setSwingHand(true);
                Net.CHANNEL.sendToServer(new Net.KickPacket(b.getId(), p.getYRot(), p.getXRot(), 0.5f, 0, 0, false, true, false, false));
                charging = false;
            }
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (goalTicks > 0) goalTicks--;
            if (calloutTicks > 0) calloutTicks--;
            if (shakeTicks > 0) shakeTicks--;
            if (p == null) {
                charging = false;
                return;
            }
            while (SHOULDER.consumeClick()) {
                shoulder = !shoulder;
                mc.options.setCameraType(shoulder ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
                p.displayClientMessage(Component.literal("Shoulder view " + (shoulder ? "on" : "off")).withStyle(ChatFormatting.GRAY), true);
            }
            if (!charging) {
                lineup = null;
                return;
            }
            SoccerBall b = chargeBall;
            if (b == null || b.isRemoved() || b.frozen() || kickable(p) != b) {
                charging = false;
                lineup = null;
                return;
            }
            if (mc.options.keyUse.isDown()) {
                chargeTicks++;
                float rate = 0.07f;
                if (mc.options.keyLeft.isDown()) curl -= rate;
                if (mc.options.keyRight.isDown()) curl += rate;
                if (mc.options.keyUp.isDown()) top += rate;
                if (mc.options.keyDown.isDown()) top -= rate;
                curl = Mth.clamp(curl, -1, 1);
                top = Mth.clamp(top, -1, 1);
                lineup = simulate(b, kick(p, b));
            } else {
                // let go: shoot
                BallPhysics.Kick k = kick(p, b);
                Net.CHANNEL.sendToServer(new Net.KickPacket(b.getId(), k.yaw(), k.pitch(), k.power(), k.curl(), k.top(), k.chip(), false, k.perfect(), false));
                p.swing(InteractionHand.MAIN_HAND);
                String name = shotName(k);
                if (!name.isEmpty()) callout(name, k.superShot() ? 0xFFFF7A1A : k.perfect() ? 0xFFFFD34A : 0xFFFFFFFF);
                charging = false;
                lineup = null;
            }
        }

        /** Charging a shot plants your feet (WASD sets the spin instead). */
        @SubscribeEvent
        public static void onInput(MovementInputUpdateEvent event) {
            if (!charging) return;
            event.getInput().forwardImpulse = 0;
            event.getInput().leftImpulse = 0;
            event.getInput().up = event.getInput().down = event.getInput().left = event.getInput().right = false;
        }

        @SubscribeEvent
        public static void onCamera(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) {
            float[] s = shakeAngles((float) event.getPartialTick());
            if (s == null) return;
            event.setYaw(event.getYaw() + s[0]);
            event.setPitch(event.getPitch() + s[1]);
            event.setRoll(event.getRoll() + s[2]);
        }

        @SubscribeEvent
        public static void renderWorld(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || lineup == null) return;
            Minecraft mc = Minecraft.getInstance();
            Vec3 cam = event.getCamera().getPosition();
            PoseStack ps = event.getPoseStack();
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
            Matrix4f m = ps.last().pose();
            Vector3f left = event.getCamera().getLeftVector(), up = event.getCamera().getUpVector();
            List<Vec3> pts = lineup.points();
            float r = lineup.goal() ? 0.35f : 1f, g = 1f, bl = lineup.goal() ? 0.4f : 1f;
            for (int i = 1; i < pts.size(); i++) {
                float fade = 0.9f - 0.5f * i / pts.size();
                ribbon(vc, m, pts.get(i - 1).subtract(cam), pts.get(i).subtract(cam), 0.03f, r, g, bl, fade);
            }
            for (int i : lineup.bounces()) diamond(vc, m, pts.get(i).subtract(cam), left, up, 0.12f, 1f, 0.85f, 0.3f);
            if (!pts.isEmpty()) diamond(vc, m, pts.get(pts.size() - 1).subtract(cam), left, up, 0.22f, r, g, bl);
            buffers.endBatch(RenderType.lightning());
        }

        @SubscribeEvent
        public static void renderHud(RenderGuiEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p == null || mc.options.hideGui) return;
            GuiGraphics g = event.getGuiGraphics();
            int w = g.guiWidth(), h = g.guiHeight(), cx = w / 2, cy = h / 2;
            // our own crosshair in shoulder view (the game hides it in third person)
            if (shoulder && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK && mc.screen == null) {
                g.fill(cx - 4, cy, cx + 5, cy + 1, 0xC0FFFFFF);
                g.fill(cx, cy - 4, cx + 1, cy + 5, 0xC0FFFFFF);
            }
            SoccerBall b = kickable(p);
            if (charging && chargeBall != null) {
                boolean strong = chargeBall.strong();
                int full = fullAt(strong), max = full + 15;
                float fill = Math.min(1f, chargeTicks / (float) max);
                int bw = 120, y = h - 60;
                int x0 = cx - bw / 2;
                g.fill(x0 - 1, y - 1, x0 + bw + 1, y + 5, 0xB0000000);
                // the sweet spot
                int s0 = x0 + bw * (full - 2) / max, s1 = x0 + bw * (full + 3) / max;
                g.fill(s0, y, s1, y + 4, strong ? 0x80FF7A1A : 0x80FFD34A);
                boolean perfect = perfect(strong);
                boolean over = chargeTicks > full + 3;
                int col = perfect ? (strong ? 0xFFFF7A1A : 0xFFFFD34A) : over ? 0xFFB0B0B0 : power() < 0.5f ? 0xFF6BE36B : 0xFFF2F2F2;
                g.fill(x0, y, x0 + (int) (bw * fill), y + 4, col);
                if (perfect) g.drawCenteredString(mc.font, strong ? "SUPER!" : "PERFECT", cx, y - 11, col);
                else if (over) g.drawCenteredString(mc.font, "overhit", cx, y - 11, 0xFF9A9A9A);
                y += 8;
                StringBuilder s = new StringBuilder();
                if (Math.abs(curl) > 0.05f) s.append(curl < 0 ? "\u25C0 curl " : "curl \u25B6 ").append(Math.round(Math.abs(curl) * 100)).append("%  ");
                if (Math.abs(top) > 0.05f) s.append(top > 0 ? "\u25BC dip " : "\u25B2 float ").append(Math.round(Math.abs(top) * 100)).append("%  ");
                if (p.isShiftKeyDown()) s.append("CHIP");
                if (s.length() > 0) g.drawCenteredString(mc.font, s.toString().trim(), cx, y + 7, 0xFFFFFFFF);
                if (lineup != null && lineup.goal()) g.drawCenteredString(mc.font, "ON TARGET", cx, y - 30, 0xFF6BE36B);
            } else if (b != null && mine(p, b)) {
                g.pose().pushPose();
                g.pose().translate(cx, h - 60, 0);
                g.pose().scale(0.75f, 0.75f, 1);
                g.drawCenteredString(mc.font, "Hold right-click to shoot \u00b7 left-click to pass", 0, 0, 0xB0FFFFFF);
                g.pose().popPose();
            }
            // the score of the nearest ball
            SoccerBall near = null;
            double nd = 48 * 48;
            for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(48), e -> e instanceof SoccerBall)) {
                double d = e.distanceToSqr(p);
                if (d < nd) {
                    nd = d;
                    near = (SoccerBall) e;
                }
            }
            if (near != null && (near.redScore() > 0 || near.blueScore() > 0)) {
                String red = "RED " + near.redScore(), blue = near.blueScore() + " BLUE";
                int tw = mc.font.width(red + " - " + blue);
                int x = cx - tw / 2;
                g.fill(x - 6, 4, x + tw + 6, 18, 0x90000000);
                g.drawString(mc.font, red, x, 7, 0xFFFF5555, true);
                g.drawString(mc.font, " - ", x + mc.font.width(red), 7, 0xFFFFFFFF, true);
                g.drawString(mc.font, blue, x + mc.font.width(red + " - "), 7, 0xFF5599FF, true);
            }
            // the shot's name
            if (calloutTicks > 0 && goalTicks <= 0) {
                float a = Math.min(1f, calloutTicks / 8f);
                float pop = calloutTicks > 22 ? 1f + (calloutTicks - 22) * 0.12f : 1f;
                g.pose().pushPose();
                g.pose().translate(cx, h * 0.36f, 0);
                g.pose().scale(2.2f * pop, 2.2f * pop, 1);
                g.drawCenteredString(mc.font, callout, 0, -4, ((int) (a * 255) << 24) | (calloutColor & 0xFFFFFF));
                g.pose().popPose();
            }
            // GOAL!
            if (goalTicks > 0) {
                float a = Math.min(1f, goalTicks / 15f);
                int alpha = (int) (a * 255) << 24;
                float pop = goalTicks > 60 ? 1f + (goalTicks - 60) * 0.05f : 1f;
                g.pose().pushPose();
                g.pose().translate(cx, h * 0.3f, 0);
                g.pose().scale(4f * pop, 4f * pop, 1);
                g.drawCenteredString(mc.font, goalText, 0, -4, alpha | goalColor);
                g.pose().popPose();
                g.drawCenteredString(mc.font, goalSub, cx, (int) (h * 0.3f) + 22, alpha | 0xFFFFFF);
            }
        }
    }

    /** Full power after this many ticks (the Strong Ball takes longer to wind up). */
    private static int fullAt(boolean strong) {
        return strong ? 34 : 24;
    }

    /** Released in the sweet spot, right at full power? */
    private static boolean perfect(boolean strong) {
        int full = fullAt(strong);
        return chargeTicks >= full - 2 && chargeTicks <= full + 3;
    }

    private static float power() {
        boolean strong = chargeBall != null && chargeBall.strong();
        int full = fullAt(strong);
        float p = Math.min(1f, chargeTicks / (float) full);
        // holding on too long: the shot gets away from you
        if (chargeTicks > full + 3) p = Math.max(0.6f, 1f - (chargeTicks - full - 3) * 0.03f);
        return p;
    }

    private static BallPhysics.Kick kick(LocalPlayer p, SoccerBall b) {
        boolean strong = b.strong();
        return new BallPhysics.Kick(p.getYRot(), p.getXRot(), power(), curl, top, p.isShiftKeyDown(), false, strong, perfect(strong), false);
    }

    private static String shotName(BallPhysics.Kick k) {
        if (k.superShot()) return "SUPER SHOT!";
        if (k.chip()) return k.power() > 0.6f ? "CHIP!" : "";
        if (Math.abs(k.curl()) > 0.6f && k.power() > 0.5f) return "CURLER!";
        if (k.top() > 0.6f && k.power() > 0.7f) return "DIPPER!";
        if (k.top() < -0.6f && k.power() > 0.5f) return "FLOATER!";
        if (k.perfect()) return "ROCKET!";
        return "";
    }

    static void callout(String text, int color) {
        callout = text;
        calloutColor = color;
        calloutTicks = 30;
    }

    public static void shake(int ticks) {
        shakeTicks = Math.max(shakeTicks, ticks);
        shakeMax = Math.max(1, shakeTicks);
    }

    /** Screen shake for a super shot: a few degrees of jitter that dies away. */
    public static float[] shakeAngles(float partial) {
        if (shakeTicks <= 0) return null;
        float k = (shakeTicks - partial) / shakeMax;
        float t = (System.nanoTime() % 1_000_000_000L) / 1e9f * 60f;
        return new float[]{Mth.sin(t * 2.3f) * 2.2f * k, Mth.cos(t * 3.1f) * 1.6f * k, Mth.sin(t * 1.7f) * 2.5f * k};
    }

    /** Where this kick takes the ball: the same physics the server will run. */
    private static Path simulate(SoccerBall b, BallPhysics.Kick k) {
        BallPhysics.State s = new BallPhysics.State(b.center().add(0, 0.02, 0), k.velocity(), k.spin());
        s.magnus = b.strong() ? BallPhysics.STRONG_SPIN : 1;
        List<Vec3> pts = new ArrayList<>();
        List<Integer> bounces = new ArrayList<>();
        pts.add(s.pos);
        var level = b.level();
        for (int i = 0; i < 160; i++) {
            final int idx = pts.size();
            BallPhysics.step(level, s, new BallPhysics.Events() {
                @Override
                public void bounce(net.minecraft.core.BlockPos at, double impact, boolean post, boolean net) {
                    bounces.add(idx);
                }
            });
            pts.add(s.pos);
            if (BallPhysics.inGoal(level, s.pos) != null) return new Path(pts, bounces, true);
            if (s.onGround && s.vel.lengthSqr() < 0.002) break;
        }
        return new Path(pts, bounces, false);
    }

    public static void goal(Net.GoalPacket m) {
        GoalBlock.Team t = GoalBlock.Team.values()[Mth.clamp(m.team(), 0, 1)];
        goalText = "GOAL!";
        goalColor = t.color;
        goalSub = m.scorer() + " scores for " + t.label() + "   (" + m.red() + " - " + m.blue() + ")";
        goalTicks = 80;
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.8f));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 0.6f));
    }

    // ------------------------------------------------------------------ shoulder camera

    /** Over the right shoulder and a bit closer than normal third person (or null = leave the camera alone). */
    public static Vec3 shoulderCamera(Camera cam, Entity e, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!shoulder || e != mc.player || mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) return null;
        Vec3 eye = e.getEyePosition(partial);
        Vector3f look = cam.getLookVector(), left = cam.getLeftVector(), up = cam.getUpVector();
        Vec3 want = eye.add(-look.x() * 2.4 - left.x() * 0.7 + up.x() * 0.15, -look.y() * 2.4 - left.y() * 0.7 + up.y() * 0.15,
                -look.z() * 2.4 - left.z() * 0.7 + up.z() * 0.15);
        HitResult hit = e.level().clip(new ClipContext(eye, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e));
        if (hit.getType() != HitResult.Type.MISS) {
            Vec3 back = eye.subtract(hit.getLocation());
            return hit.getLocation().add(back.lengthSqr() > 1e-6 ? back.normalize().scale(0.2) : Vec3.ZERO);
        }
        return want;
    }

    // ------------------------------------------------------------------ drawing helpers

    private static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, float w, float r, float g, float bl, float al) {
        Vec3 side = b.subtract(a).cross(a.add(b).scale(0.5));
        if (side.lengthSqr() < 1e-9) return;
        side = side.normalize().scale(w);
        vc.vertex(m, (float) (a.x + side.x), (float) (a.y + side.y), (float) (a.z + side.z)).color(r, g, bl, al).endVertex();
        vc.vertex(m, (float) (a.x - side.x), (float) (a.y - side.y), (float) (a.z - side.z)).color(r, g, bl, al).endVertex();
        vc.vertex(m, (float) (b.x - side.x), (float) (b.y - side.y), (float) (b.z - side.z)).color(r, g, bl, al).endVertex();
        vc.vertex(m, (float) (b.x + side.x), (float) (b.y + side.y), (float) (b.z + side.z)).color(r, g, bl, al).endVertex();
    }

    private static void diamond(VertexConsumer vc, Matrix4f m, Vec3 c, Vector3f left, Vector3f up, float s, float r, float g, float b) {
        float x = (float) c.x, y = (float) c.y, z = (float) c.z;
        vc.vertex(m, x + up.x() * s, y + up.y() * s, z + up.z() * s).color(r, g, b, 1f).endVertex();
        vc.vertex(m, x + left.x() * s, y + left.y() * s, z + left.z() * s).color(r, g, b, 1f).endVertex();
        vc.vertex(m, x - up.x() * s, y - up.y() * s, z - up.z() * s).color(r, g, b, 1f).endVertex();
        vc.vertex(m, x - left.x() * s, y - left.y() * s, z - left.z() * s).color(r, g, b, 1f).endVertex();
    }
}
