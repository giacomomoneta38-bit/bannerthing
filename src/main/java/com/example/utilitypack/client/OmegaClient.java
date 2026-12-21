package com.example.utilitypack.client;

import com.example.utilitypack.core.Colors;
import com.example.utilitypack.module.Jarona;
import com.example.utilitypack.registry.ModSounds;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Omega Flowery look: the player turns bright white with layered rainbow outlines (like the
 * reference art), with white sparkles drifting off them; the theme follows them while active.
 */
public final class OmegaClient {
    private static final Map<Integer, Byte> STATES = new HashMap<>();
    private static final Map<Integer, FollowSound> THEMES = new HashMap<>();

    private OmegaClient() {}

    public static void state(int entityId, byte phase) {
        if (phase <= 0) {
            STATES.remove(entityId);
            Jarona.OMEGA_CLIENT.remove(entityId);
            FollowSound s = THEMES.remove(entityId);
            if (s != null) Minecraft.getInstance().getSoundManager().stop(s);
            return;
        }
        STATES.put(entityId, phase);
        if (phase >= 2) {
            Jarona.OMEGA_CLIENT.add(entityId);
            startTheme(entityId);
        }
    }

    private static void startTheme(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(entityId);
        FollowSound old = THEMES.get(entityId);
        if (e == null || (old != null && !old.isStopped() && mc.getSoundManager().isActive(old))) return;
        FollowSound s = new FollowSound(ModSounds.OMEGA_THEME.get(), e, false, id -> STATES.getOrDefault(id, (byte) 0) >= 2);
        THEMES.put(entityId, s);
        mc.getSoundManager().play(s);
    }

    /** After something cut every sound (the finisher), pick the theme back up. */
    public static void restartSounds() {
        for (Map.Entry<Integer, Byte> en : STATES.entrySet()) {
            if (en.getValue() >= 2) {
                THEMES.remove(en.getKey());
                startTheme(en.getKey());
            }
        }
    }

    public static void clear() {
        STATES.clear();
        THEMES.clear();
        Jarona.OMEGA_CLIENT.clear();
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || STATES.isEmpty()) return;
        for (int id : STATES.keySet()) {
            Entity e = mc.level.getEntity(id);
            if (e == null) continue;
            var r = mc.level.random;
            for (int i = 0; i < 2; i++) {
                mc.level.addParticle(ParticleTypes.END_ROD,
                        e.getX() + (r.nextDouble() - 0.5) * 1.4, e.getY() + r.nextDouble() * 2.0, e.getZ() + (r.nextDouble() - 0.5) * 1.4,
                        0, 0.02, 0);
            }
            if (r.nextInt(3) == 0) {
                mc.level.addParticle(ParticleTypes.FIREWORK,
                        e.getX() + (r.nextDouble() - 0.5) * 2.0, e.getY() + 0.3 + r.nextDouble() * 2.0, e.getZ() + (r.nextDouble() - 0.5) * 2.0,
                        0, 0, 0);
            }
        }
    }

    public static void render(PoseStack ps, Camera cam, float partial) {
        if (STATES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cp = cam.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucentEmissive(Afterimages.white());
        float time = (mc.level.getGameTime() + partial) * 0.02f;

        for (int id : STATES.keySet()) {
            if (!(mc.level.getEntity(id) instanceof AbstractClientPlayer p) || p.isInvisible()) continue;
            if (p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
            PlayerModel<AbstractClientPlayer> model = Afterimages.modelFor(p);
            if (model == null) continue;

            double x = Mth.lerp(partial, p.xo, p.getX());
            double y = Mth.lerp(partial, p.yo, p.getY());
            double z = Mth.lerp(partial, p.zo, p.getZ());
            float body = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
            float head = Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot);
            float pitch = Mth.lerp(partial, p.xRotO, p.getXRot());
            float limb = p.walkAnimation.position(partial);
            float limbSpeed = p.walkAnimation.speed(partial);
            float attack = p.getAttackAnim(partial);
            float age = p.tickCount + partial;
            boolean crouch = p.isCrouching();

            // rainbow shells, outermost first, then a white wash over the body
            float[] scales = {1.22f, 1.15f, 1.08f};
            for (int i = 0; i < scales.length; i++) {
                float[] c = Colors.hsv(time + i * 0.18, 0.85, 1.0);
                Afterimages.drawPose(ps, cp, model, p, x, y, z, body, head, pitch, limb, limbSpeed, attack, age, crouch,
                        scales[i], buffers.getBuffer(type), c[0], c[1], c[2], 0.22f + i * 0.08f);
            }
            Afterimages.drawPose(ps, cp, model, p, x, y, z, body, head, pitch, limb, limbSpeed, attack, age, crouch,
                    1.02f, buffers.getBuffer(type), 1f, 1f, 1f, 0.6f);
        }
        buffers.endBatch(type);
    }
}
