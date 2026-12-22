package com.example.kickoff.client;

import com.example.kickoff.Kickoff;
import com.example.kickoff.Net;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Plays the Former Striker cutscene (converted from the Roblox animation): every nearby player sees the
 * striker's body animate, and the striker's own camera follows the animated camera, with cinema bars.
 * Poses are in the striker's frame (right, up, back from their feet), baked at 30 frames a second.
 */
@Mod.EventBusSubscriber(modid = Kickoff.MODID, value = Dist.CLIENT)
public final class Cutscene {
    private static final String[] PARTS = {"head", "right_arm", "left_arm", "right_leg", "left_leg"};
    private static final float[][] REST = {{0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9f, 12, 0}, {1.9f, 12, 0}};

    private static float fps, duration;
    private static int frames;
    private static float[][] body, camera;
    private static float[][][] parts;

    private record Playing(long startNanos, Vec3 origin, float yaw) {
        float time() {
            return (System.nanoTime() - startNanos) / 1e9f;
        }
    }

    private static final Map<Integer, Playing> ACTIVE = new HashMap<>();
    private static CameraType savedCamera;

    private Cutscene() {}

    private static void load() {
        if (body != null) return;
        try (var in = Cutscene.class.getResourceAsStream("/assets/kickoff/cutscenes/former_striker.json")) {
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            fps = o.get("fps").getAsFloat();
            frames = o.get("frames").getAsInt();
            duration = o.get("duration").getAsFloat();
            body = rows(o.getAsJsonArray("body"));
            camera = rows(o.getAsJsonArray("camera"));
            parts = new float[PARTS.length][][];
            JsonObject p = o.getAsJsonObject("parts");
            for (int i = 0; i < PARTS.length; i++) parts[i] = rows(p.getAsJsonArray(PARTS[i]));
        } catch (Exception e) {
            throw new RuntimeException("Kickoff: couldn't read the Former Striker animation", e);
        }
    }

    private static float[][] rows(JsonArray a) {
        float[][] r = new float[a.size()][];
        for (int i = 0; i < a.size(); i++) {
            JsonArray row = a.get(i).getAsJsonArray();
            r[i] = new float[row.size()];
            for (int j = 0; j < row.size(); j++) r[i][j] = row.get(j).getAsFloat();
        }
        return r;
    }

    public static void packet(Net.CutscenePacket m) {
        load();
        Minecraft mc = Minecraft.getInstance();
        boolean me = mc.player != null && m.player() == mc.player.getId();
        if (m.start()) {
            ACTIVE.put(m.player(), new Playing(System.nanoTime(), new Vec3(m.x(), m.y(), m.z()), m.yaw()));
            if (me) {
                savedCamera = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); // so you can see yourself
            }
        } else stop(m.player());
    }

    private static void stop(int id) {
        if (ACTIVE.remove(id) == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && id == mc.player.getId() && savedCamera != null) {
            mc.options.setCameraType(savedCamera);
            savedCamera = null;
        }
    }

    public static boolean mine() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && ACTIVE.containsKey(mc.player.getId());
    }

    public static boolean playing(int id) {
        return ACTIVE.containsKey(id);
    }

    /** A row of a baked track at time t (seconds), blended between frames. */
    private static float[] sample(float[][] track, float t) {
        float f = Mth.clamp(t * fps, 0, frames - 1);
        int i = (int) f;
        int j = Math.min(i + 1, frames - 1);
        float a = f - i;
        float[] x = track[i], y = track[j], out = new float[x.length];
        for (int k = 0; k < x.length; k++) out[k] = Mth.lerp(a, x[k], y[k]);
        return out;
    }

    private static Quaternionf q(float[] r) {
        return new Quaternionf(r[0], r[1], r[2], r[3]).normalize();
    }

    private static Quaternionf frame(float yaw) {
        return new Quaternionf().rotationY((float) Math.toRadians(180 - yaw));
    }

    // ------------------------------------------------------------------ the striker's camera

    /** Where the camera is right now during your cutscene (null = not in one). */
    public static Vec3 cameraPos() {
        Minecraft mc = Minecraft.getInstance();
        Playing p = mc.player == null ? null : ACTIVE.get(mc.player.getId());
        if (p == null) return null;
        float[] c = sample(camera, p.time());
        Vector3f v = frame(p.yaw()).transform(new Vector3f(c[4], c[5], c[6]));
        return p.origin().add(v.x(), v.y(), v.z());
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        Playing p = mc.player == null ? null : ACTIVE.get(mc.player.getId());
        if (p == null) return;
        float[] c = sample(camera, p.time());
        Quaternionf o = frame(p.yaw()).mul(q(c));          // camera -> world
        Matrix3f m = new Matrix3f().set(new Quaternionf(o).conjugate());
        // view = Rz(roll) Rx(pitch) Ry(yaw + 180)
        float b = (float) Math.asin(Mth.clamp(m.get(1, 2), -1f, 1f));
        float cc = (float) Math.atan2(-m.get(0, 2), m.get(2, 2));
        float a = (float) Math.atan2(-m.get(1, 0), m.get(1, 1));
        float[] shake = KickoffClient.shakeAngles((float) event.getPartialTick());
        event.setYaw(cc * Mth.RAD_TO_DEG - 180f + (shake == null ? 0 : shake[0]));
        event.setPitch(b * Mth.RAD_TO_DEG + (shake == null ? 0 : shake[1]));
        event.setRoll(a * Mth.RAD_TO_DEG + (shake == null ? 0 : shake[2]));
    }

    // ------------------------------------------------------------------ the striker's body (everyone sees it)

    private static float sBody, sBodyO, sHead, sHeadO, sX, sXO;
    private static boolean pushed;

    @SubscribeEvent
    public static void onRenderPre(RenderPlayerEvent.Pre event) {
        pushed = false;
        Player pl = event.getEntity();
        Playing p = ACTIVE.get(pl.getId());
        if (p == null || event.isCanceled()) return;
        float[] b = sample(body, p.time());
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        pushed = true;
        // into the striker's frame, move the whole body like the torso, then back
        ps.mulPose(Axis.YP.rotationDegrees(180 - p.yaw()));
        ps.translate(b[4], b[5] + 1.125f, b[6]);
        ps.mulPose(q(b));
        ps.translate(0, -1.125f, 0);
        ps.mulPose(Axis.YP.rotationDegrees(-(180 - p.yaw())));
        sBody = pl.yBodyRot;
        sBodyO = pl.yBodyRotO;
        sHead = pl.yHeadRot;
        sHeadO = pl.yHeadRotO;
        sX = pl.getXRot();
        sXO = pl.xRotO;
        pl.yBodyRot = pl.yBodyRotO = pl.yHeadRot = pl.yHeadRotO = p.yaw();
        pl.setXRot(0);
        pl.xRotO = 0;
    }

    @SubscribeEvent
    public static void onRenderPost(RenderPlayerEvent.Post event) {
        if (!pushed) return;
        pushed = false;
        Player pl = event.getEntity();
        event.getPoseStack().popPose();
        pl.yBodyRot = sBody;
        pl.yBodyRotO = sBodyO;
        pl.yHeadRot = sHead;
        pl.yHeadRotO = sHeadO;
        pl.setXRot(sX);
        pl.xRotO = sXO;
    }

    /** Called from HumanoidModel.setupAnim (mixin): pose the limbs for a player in the cutscene. */
    public static void pose(LivingEntity e, HumanoidModel<?> model) {
        Playing p = ACTIVE.get(e.getId());
        if (p == null) return;
        float t = p.time();
        ModelPart[] ps = {model.head, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
        model.body.xRot = model.body.yRot = model.body.zRot = 0;
        model.body.x = model.body.y = model.body.z = 0;
        for (int i = 0; i < ps.length; i++) {
            float[] r = sample(parts[i], t);
            ps[i].xRot = r[0];
            ps[i].yRot = r[1];
            ps[i].zRot = r[2];
            ps[i].x = REST[i][0] + r[3];
            ps[i].y = REST[i][1] + r[4];
            ps[i].z = REST[i][2] + r[5];
        }
        model.hat.copyFrom(model.head);
    }

    // ------------------------------------------------------------------ while it plays

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE.isEmpty()) return;
        for (Integer id : ACTIVE.keySet().toArray(new Integer[0])) {
            if (ACTIVE.get(id).time() > duration + 0.5f) stop(id);
        }
        if (Minecraft.getInstance().level == null) {
            ACTIVE.clear();
            savedCamera = null;
        }
    }

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        if (!mine()) return;
        var in = event.getInput();
        in.forwardImpulse = in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = in.jumping = in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (mine()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        if (mine()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (mine()) event.setCanceled(true);
    }

    /** Cinema bars. */
    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Playing p = mc.player == null ? null : ACTIVE.get(mc.player.getId());
        if (p == null) return;
        var g = event.getGuiGraphics();
        float in = Math.min(1f, p.time() / 0.5f), out = Math.min(1f, Math.max(0f, (duration - p.time()) / 0.5f));
        int bar = (int) (g.guiHeight() * 0.1f * Math.min(in, out));
        g.fill(0, 0, g.guiWidth(), bar, 0xFF000000);
        g.fill(0, g.guiHeight() - bar, g.guiWidth(), g.guiHeight(), 0xFF000000);
    }
}
