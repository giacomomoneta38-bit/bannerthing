package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.core.Colors;
import com.example.utilitypack.net.Net;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Echoes of a player left behind as they move: a frozen copy of their pose every few ticks,
 * drawn glowing and fading out. Sandevistan echoes are the player's skin tinted through the
 * spectrum (starting green, like the show); Jarona echoes are flat pastel-rainbow silhouettes;
 * the Jarona wind-up is a white flash over the player.
 */
public final class Afterimages {
    private static final ResourceLocation WHITE = new ResourceLocation(UtilityPack.MODID, "textures/misc/white.png");

    private static final class Snap {
        double x, y, z;
        float bodyYaw, headYaw, pitch, limbPos, limbSpeed, attack, age;
        boolean crouch;
        long born;
        long index;
    }

    private static final class Trail {
        final int entityId;
        final byte style;
        long until;
        long count;
        final ArrayDeque<Snap> snaps = new ArrayDeque<>();
        Vec3 last;

        Trail(int entityId, byte style) {
            this.entityId = entityId;
            this.style = style;
        }
    }

    private static final Map<Long, Trail> TRAILS = new HashMap<>();

    private Afterimages() {}

    private static long key(int id, byte style) {
        return ((long) id << 8) | (style & 0xFF);
    }

    public static void start(int entityId, byte style, int ticks) {
        Trail t = TRAILS.computeIfAbsent(key(entityId, style), k -> new Trail(entityId, style));
        t.until = ticks <= 0 ? 0 : Math.max(t.until, ClientTimeSlow.counter() + ticks);
    }

    public static boolean flashing(int entityId) {
        Trail t = TRAILS.get(key(entityId, Net.Trail.FLASH));
        return t != null && ClientTimeSlow.counter() <= t.until;
    }

    public static void clear() {
        TRAILS.clear();
    }

    private static int life(byte style) {
        return switch (style) {
            case Net.Trail.SANDY -> 14;
            case Net.Trail.JARONA -> 10;
            default -> 2;
        };
    }

    /** End of every client tick. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            TRAILS.clear();
            return;
        }
        long now = ClientTimeSlow.counter();
        for (int id : ClientTimeSlow.owners()) start(id, Net.Trail.SANDY, 2);

        Iterator<Trail> it = TRAILS.values().iterator();
        while (it.hasNext()) {
            Trail t = it.next();
            int life = life(t.style);
            while (!t.snaps.isEmpty() && now - t.snaps.peekFirst().born > life) t.snaps.pollFirst();

            Entity e = mc.level.getEntity(t.entityId);
            if (now <= t.until && e instanceof AbstractClientPlayer p && !p.isInvisible()) {
                Vec3 pos = p.position();
                boolean record = switch (t.style) {
                    case Net.Trail.SANDY -> (now & 1) == 0 && (t.last == null || t.last.distanceToSqr(pos) > 0.09);
                    case Net.Trail.JARONA -> t.last == null || t.last.distanceToSqr(pos) > 0.04;
                    default -> true;
                };
                if (record) {
                    t.snaps.addLast(snap(p, now, t.count++));
                    t.last = pos;
                }
            }
            if (now > t.until && t.snaps.isEmpty()) it.remove();
        }
    }

    private static Snap snap(AbstractClientPlayer p, long now, long index) {
        Snap s = new Snap();
        s.x = p.getX();
        s.y = p.getY();
        s.z = p.getZ();
        s.bodyYaw = p.yBodyRot;
        s.headYaw = p.yHeadRot;
        s.pitch = p.getXRot();
        s.limbPos = p.walkAnimation.position();
        s.limbSpeed = p.walkAnimation.speed();
        s.attack = p.getAttackAnim(1.0f);
        s.age = p.tickCount;
        s.crouch = p.isCrouching();
        s.born = now;
        s.index = index;
        return s;
    }

    /** Draws a player model in a given pose, tinted, at full brightness. scale grows it around its middle. */
    public static void drawPose(PoseStack ps, Vec3 cp, PlayerModel<AbstractClientPlayer> model, AbstractClientPlayer p,
                                double x, double y, double z, float bodyYaw, float headYaw, float pitch, float limbPos,
                                float limbSpeed, float attack, float age, boolean crouch, float scale,
                                com.mojang.blaze3d.vertex.VertexConsumer vc, float r, float g, float b, float a) {
        ps.pushPose();
        ps.translate(x - cp.x, y - cp.y, z - cp.z);
        if (crouch) ps.translate(0, -0.125, 0);
        if (scale != 1f) {
            ps.translate(0, 0.9, 0);
            ps.scale(scale, scale, scale);
            ps.translate(0, -0.9, 0);
        }
        ps.mulPose(Axis.YP.rotationDegrees(180f - bodyYaw));
        ps.scale(-1f, -1f, 1f);
        ps.scale(0.9375f, 0.9375f, 0.9375f);
        ps.translate(0, -1.501f, 0);
        model.setAllVisible(true);
        model.attackTime = attack;
        model.riding = false;
        model.young = false;
        model.crouching = crouch;
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        model.setupAnim(p, limbPos, limbSpeed, age, Mth.wrapDegrees(headYaw - bodyYaw), pitch);
        model.renderToBuffer(ps, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, r, g, b, a);
        ps.popPose();
    }

    /** The player renderer's model, or null if some other mod replaced it. */
    @SuppressWarnings("unchecked")
    public static PlayerModel<AbstractClientPlayer> modelFor(AbstractClientPlayer p) {
        EntityRenderer<? super AbstractClientPlayer> r = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p);
        if (r instanceof LivingEntityRenderer<?, ?> lr && lr.getModel() instanceof PlayerModel<?> raw) {
            return (PlayerModel<AbstractClientPlayer>) raw;
        }
        return null;
    }

    public static ResourceLocation white() {
        return WHITE;
    }

    @SuppressWarnings("unchecked")
    public static void render(PoseStack ps, Camera cam, float partial) {
        if (TRAILS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cp = cam.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        long now = ClientTimeSlow.counter();
        Set<RenderType> used = new HashSet<>();

        for (Trail t : TRAILS.values()) {
            if (t.snaps.isEmpty()) continue;
            Entity e = mc.level.getEntity(t.entityId);
            if (!(e instanceof AbstractClientPlayer p)) continue;
            EntityRenderer<? super AbstractClientPlayer> r = mc.getEntityRenderDispatcher().getRenderer(p);
            if (!(r instanceof LivingEntityRenderer<?, ?> lr) || !(lr.getModel() instanceof PlayerModel<?> raw)) continue;
            PlayerModel<AbstractClientPlayer> model = (PlayerModel<AbstractClientPlayer>) raw;

            boolean firstPersonSelf = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            RenderType type = RenderType.entityTranslucentEmissive(t.style == Net.Trail.SANDY ? p.getSkinTextureLocation() : WHITE);
            used.add(type);
            int life = life(t.style);

            for (Snap s : t.snaps) {
                float f = (now - s.born + partial) / life;
                if (f >= 1f) continue;
                if (firstPersonSelf && cp.distanceToSqr(s.x, s.y + 1.4, s.z) < 1.6) continue;

                float[] c;
                float alpha;
                switch (t.style) {
                    case Net.Trail.SANDY -> { c = Colors.sandy(s.index); alpha = 0.62f * (1f - f); }
                    case Net.Trail.JARONA -> { c = Colors.pastel(s.index); alpha = 0.7f * (1f - f); }
                    default -> { c = new float[]{1f, 1f, 1f}; alpha = 0.85f * (1f - f); }
                }

                drawPose(ps, cp, model, p, s.x, s.y, s.z, s.bodyYaw, s.headYaw, s.pitch, s.limbPos, s.limbSpeed, s.attack, s.age,
                        s.crouch, 1f, buffers.getBuffer(type), c[0], c[1], c[2], alpha);
            }
        }
        for (RenderType type : used) buffers.endBatch(type);
    }
}
