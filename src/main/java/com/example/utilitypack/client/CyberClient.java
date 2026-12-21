package com.example.utilitypack.client;

import com.example.utilitypack.module.Cyberware;
import com.example.utilitypack.net.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Client side of the cyberware: Mantis Blade models (third and first person) and wall climbing,
 * Optical Camo shimmer, the Kiroshi scan (outlines + health tags), Reinforced Tendons jumps, keys.
 */
public final class CyberClient {
    private static final Map<Integer, Boolean> BLADES = new HashMap<>();
    private static final Map<Integer, Float> BLADE_ANIM = new HashMap<>();   // 0..1 extension
    private static final Map<Integer, Float> BLADE_PREV = new HashMap<>();
    private static final Map<Integer, Boolean> CAMO = new HashMap<>();

    private static int scanTicks, scanTotal, scanRadius;
    private static boolean jumpWasDown, usedDoubleJump;
    private static int crouchTicks;

    private CyberClient() {}

    // ------------------------------------------------------------------ state from the server

    public static void state(int entityId, byte part, boolean on) {
        if (part == Cyberware.PART_MANTIS) BLADES.put(entityId, on);
        else if (part == Cyberware.PART_CAMO) {
            if (on) CAMO.put(entityId, true);
            else CAMO.remove(entityId);
        }
    }

    public static void scan(int ticks, int radius) {
        scanTicks = scanTotal = ticks;
        scanRadius = radius;
    }

    public static boolean bladesOut(Entity e) {
        return BLADES.getOrDefault(e.getId(), false);
    }

    public static boolean camo(Entity e) {
        return CAMO.containsKey(e.getId());
    }

    public static boolean scanned(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return scanTicks > 0 && e instanceof LivingEntity && e != mc.player && mc.player != null
                && e.distanceToSqr(mc.player) <= (double) scanRadius * scanRadius;
    }

    public static void clear() {
        BLADES.clear();
        BLADE_ANIM.clear();
        BLADE_PREV.clear();
        CAMO.clear();
        scanTicks = 0;
    }

    // ------------------------------------------------------------------ tick

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        for (Map.Entry<Integer, Boolean> en : BLADES.entrySet()) {
            float a = BLADE_ANIM.getOrDefault(en.getKey(), 0f);
            BLADE_PREV.put(en.getKey(), a);
            BLADE_ANIM.put(en.getKey(), en.getValue() ? Math.min(1f, a + 0.34f) : Math.max(0f, a - 0.34f));
        }
        if (scanTicks > 0) scanTicks--;
        LocalPlayer p = mc.player;
        if (p == null) return;

        // keys
        while (ClientSetup.CYBER_MANTIS.consumeClick()) send(Cyberware.KEY_MANTIS);
        while (ClientSetup.CYBER_CAMO.consumeClick()) send(Cyberware.KEY_CAMO);
        while (ClientSetup.CYBER_SCAN.consumeClick()) send(Cyberware.KEY_SCAN);
        while (ClientSetup.CYBER_LAUNCH.consumeClick()) send(Cyberware.KEY_LAUNCH);

        // Mantis wall climb: walk into a wall to climb, sneak to hang
        if (bladesOut(p) && p.horizontalCollision && !p.onGround() && !p.getAbilities().flying) {
            Vec3 v = p.getDeltaMovement();
            if (p.isShiftKeyDown()) p.setDeltaMovement(v.x, 0, v.z);
            else if (p.input.up) p.setDeltaMovement(v.x, 0.22, v.z);
            else p.setDeltaMovement(v.x, Math.max(v.y, -0.12), v.z);
            p.fallDistance = 0;
            if (p.tickCount % 5 == 0 && mc.level != null) {
                mc.level.addParticle(new DustParticleOptions(new Vector3f(0.6f, 0.6f, 0.65f), 0.6f), p.getX(), p.getY() + 1.2, p.getZ(), 0, 0, 0);
            }
        }

        // Reinforced Tendons
        if (Cyberware.installed(p, Cyberware.TENDONS)) {
            if (p.onGround()) usedDoubleJump = false;
            crouchTicks = p.onGround() && p.isShiftKeyDown() ? crouchTicks + 1 : 0;
            boolean down = mc.options.keyJump.isDown();
            boolean pressed = down && !jumpWasDown && mc.screen == null;
            if (pressed && !p.onGround() && !usedDoubleJump && !p.isInWater() && !p.getAbilities().flying && !p.onClimbable()) {
                usedDoubleJump = true;
                Vec3 v = p.getDeltaMovement();
                p.setDeltaMovement(v.x * 1.1, 0.58, v.z * 1.1);
                p.fallDistance = 0;
                send(Cyberware.KEY_JUMP);
            } else if (pressed && p.onGround() && crouchTicks >= 20) {
                Vec3 v = p.getDeltaMovement();
                p.setDeltaMovement(v.x, 1.05, v.z); // super jump: about 6 blocks
                crouchTicks = 0;
                send(Cyberware.KEY_SUPERJUMP);
            }
            jumpWasDown = down;
        }
    }

    private static void send(byte key) {
        Net.CHANNEL.sendToServer(new Net.CyberKey(key));
    }

    /** Charged super-jump hint (0..1). */
    public static float superJumpCharge() {
        return Math.min(1f, crouchTicks / 20f);
    }

    // ------------------------------------------------------------------ Mantis Blades model

    private static final float[] DARK = {0.18f, 0.19f, 0.23f};
    private static final float[] STEEL = {0.72f, 0.75f, 0.8f};
    private static final float[] EDGE = {0.27f, 0.95f, 0.86f};

    /** Draws one blade on an arm (the pose is already in that arm's space). */
    static void blade(PoseStack ps, MultiBufferSource buffers, int light, boolean right, float ext) {
        if (ext <= 0.01f) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(Afterimages.white()));
        float side = right ? -1f : 1f;            // outer side of the forearm
        float x = right ? -3.3f : 3.3f;
        ps.pushPose();
        ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
        // housing along the forearm
        ScarfLayer.box(ps, vc, light, Math.min(x, x + side * 0.9f), 4.5f, -1.6f, Math.max(x, x + side * 0.9f), 9.6f, 1.6f, DARK[0], DARK[1], DARK[2]);
        ScarfLayer.box(ps, vc, 0xF000F0, Math.min(x, x + side * 1.0f), 6.6f, -1.7f, Math.max(x, x + side * 1.0f), 7.0f, 1.7f, EDGE[0], EDGE[1], EDGE[2]);
        // the blade swings out from the wrist end, forward and down, like a mantis
        ps.translate(x + side * 0.45f, 9.2f, 0f);
        ps.mulPose(Axis.XP.rotationDegrees(-100f + 18f * (1 - ext)));
        float len = 15f * ext;
        ScarfLayer.box(ps, vc, light, -0.25f, -0.9f, 0f, 0.25f, 0.9f, len * 0.6f, STEEL[0], STEEL[1], STEEL[2]);
        ScarfLayer.box(ps, vc, 0xF000F0, -0.3f, 0.9f, 0f, 0.3f, 1.25f, len * 0.6f, EDGE[0], EDGE[1], EDGE[2]);
        ps.translate(0, 0, len * 0.6f);
        ps.mulPose(Axis.XP.rotationDegrees(14f));  // slight curve toward the tip
        ScarfLayer.box(ps, vc, light, -0.22f, -0.7f, 0f, 0.22f, 0.7f, len * 0.4f, STEEL[0], STEEL[1], STEEL[2]);
        ScarfLayer.box(ps, vc, 0xF000F0, -0.26f, 0.7f, 0f, 0.26f, 1.0f, len * 0.4f - 0.6f, EDGE[0], EDGE[1], EDGE[2]);
        ps.popPose();
    }

    static float ext(Entity e, float partial) {
        float a = BLADE_ANIM.getOrDefault(e.getId(), 0f);
        float b = BLADE_PREV.getOrDefault(e.getId(), a);
        return Mth.lerp(partial, b, a);
    }

    /** First person: blades on your visible arm. */
    public static void firstPerson(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer p, HumanoidArm arm) {
        float e = ext(p, Minecraft.getInstance().getFrameTime());
        if (e <= 0.01f) return;
        PlayerModel<AbstractClientPlayer> model = Afterimages.modelFor(p);
        if (model == null) return;
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        ps.pushPose();
        part.translateAndRotate(ps);
        blade(ps, buffers, light, arm == HumanoidArm.RIGHT, e);
        ps.popPose();
    }

    // ------------------------------------------------------------------ Kiroshi tags

    public static void renderScan(PoseStack ps, Camera cam, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (scanTicks <= 0 || mc.level == null || mc.player == null) return;
        Font font = mc.font;
        Vec3 cp = cam.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        float fade = Math.min(1f, scanTicks / 20f);
        for (Entity en : mc.level.entitiesForRendering()) {
            if (!(en instanceof LivingEntity le) || !scanned(le)) continue;
            double x = Mth.lerp(partial, le.xo, le.getX()), y = Mth.lerp(partial, le.yo, le.getY()), z = Mth.lerp(partial, le.zo, le.getZ());
            ps.pushPose();
            ps.translate(x - cp.x, y + le.getBbHeight() + 0.45 - cp.y, z - cp.z);
            ps.mulPose(cam.rotation());
            float dist = (float) Math.sqrt(le.distanceToSqr(mc.player));
            float s = 0.025f * Math.max(1f, dist / 12f);
            ps.scale(-s, -s, s);
            int hp = Math.round(le.getHealth()), max = Math.round(le.getMaxHealth());
            boolean hostile = le instanceof net.minecraft.world.entity.monster.Enemy || le instanceof Player;
            String name = le.getName().getString();
            FormattedCharSequence top = Component.literal(name).getVisualOrderText();
            FormattedCharSequence bot = Component.literal(hp + "/" + max + "  " + Math.round(dist) + "m").getVisualOrderText();
            int a = Math.max(4, (int) (fade * 255)) << 24;
            int col = hostile ? 0xFF5A6E : 0x6EFFE6;
            font.drawInBatch(top, -font.width(top) / 2f, -10, a | col, false, ps.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0x60000000, 0xF000F0);
            font.drawInBatch(bot, -font.width(bot) / 2f, 0, a | 0xFFFFFF, false, ps.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0x60000000, 0xF000F0);
            ps.popPose();
        }
        buffers.endBatch();
    }

    /** The scan pulse sweeping across the screen. */
    public static void renderScanHud(net.minecraft.client.gui.GuiGraphics g, int w, int h, float partial) {
        if (scanTicks <= 0) return;
        float t = scanTotal - scanTicks + partial;
        if (t < 18) {
            int y = (int) (h * t / 18f);
            g.fill(0, y - 2, w, y + 2, 0x70FF3C50);
            g.fill(0, y - 12, w, y - 2, 0x20FF3C50);
        }
        int a = (int) (Math.min(1f, scanTicks / 20f) * 60);
        g.fill(0, 0, w, h, (a << 24) | 0x200008);
        g.drawString(Minecraft.getInstance().font, "KIROSHI // SCAN " + (scanTicks + 19) / 20 + "s", 6, h - 14, 0xFFFF5A6E, false);
    }

    // ------------------------------------------------------------------ Optical Camo shimmer

    /** Faint glassy outline of a cloaked player (the real model isn't drawn). */
    public static void renderCamo(PoseStack ps, Camera cam, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (CAMO.isEmpty() || mc.level == null) return;
        Vec3 cp = cam.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucentEmissive(Afterimages.white());
        float t = (mc.level.getGameTime() + partial) * 0.3f;
        for (int id : CAMO.keySet()) {
            if (!(mc.level.getEntity(id) instanceof AbstractClientPlayer p)) continue;
            if (p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
            PlayerModel<AbstractClientPlayer> model = Afterimages.modelFor(p);
            if (model == null) continue;
            float alpha = 0.07f + 0.04f * Mth.sin(t);
            Afterimages.drawPose(ps, cp, model, p, Mth.lerp(partial, p.xo, p.getX()), Mth.lerp(partial, p.yo, p.getY()),
                    Mth.lerp(partial, p.zo, p.getZ()), Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot), Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot),
                    Mth.lerp(partial, p.xRotO, p.getXRot()), p.walkAnimation.position(partial), p.walkAnimation.speed(partial),
                    p.getAttackAnim(partial), p.tickCount + partial, p.isCrouching(), 1.0f, buffers.getBuffer(type), 0.7f, 0.95f, 1f, alpha);
        }
        buffers.endBatch(type);
    }
}
