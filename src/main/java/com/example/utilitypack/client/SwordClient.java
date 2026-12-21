package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.item.sword.DawnwalkerItem;
import com.example.utilitypack.item.sword.LegendSword;
import com.example.utilitypack.item.sword.NightfallItem;
import com.example.utilitypack.registry.ModItems;
import com.example.utilitypack.registry.ModSounds;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/**
 * Client side of Dawnwalker and Nightfall: model states, the resonance between the two blades,
 * Solstice runes, the Eternal Night sky / eclipse / fog, the Daybreak flash and the duel eclipse.
 */
@Mod.EventBusSubscriber(modid = UtilityPack.MODID, value = Dist.CLIENT)
public final class SwordClient {
    private static final ResourceLocation RUNES = new ResourceLocation(UtilityPack.MODID, "textures/misc/dawn_runes.png");
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1f, 0.8f, 0.3f), 0.8f);
    private static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.6f, 0.25f, 0.95f), 0.9f);
    private static final DustParticleOptions BLACK = new DustParticleOptions(new Vector3f(0.04f, 0f, 0.07f), 1.0f);

    private static float flash, prevFlash;
    private static float night, prevNight;     // darkness / sky / fog strength
    private static float warp, prevWarp;       // screen distortion strength
    private static byte duelPhase;
    private static Vec3 duelCenter = Vec3.ZERO;
    private static int duelAge;
    private static float duelK, prevDuelK;
    private static final Set<Integer> RESONATING = new HashSet<>();
    private static Hum hum;

    private SwordClient() {}

    // ------------------------------------------------------------------ model states

    public static void registerProperties() {
        for (Item item : new Item[]{ModItems.DAWNWALKER.get(), ModItems.NIGHTFALL.get()}) {
            ItemProperties.register(item, new ResourceLocation(UtilityPack.MODID, "charge"),
                    (s, l, e, seed) -> LegendSword.energy(s) / (float) LegendSword.MAX);
            ItemProperties.register(item, new ResourceLocation(UtilityPack.MODID, "awake"),
                    (s, l, e, seed) -> LegendSword.isAwake(s) ? 1f : 0f);
            ItemProperties.register(item, new ResourceLocation(UtilityPack.MODID, "resonance"),
                    (s, l, e, seed) -> e != null && RESONATING.contains(e.getId()) ? 1f : 0f);
        }
    }

    // ------------------------------------------------------------------ packets

    public static void fx(byte kind, float strength) {
        if (kind == 0) flash = Math.max(flash, strength);
    }

    public static void duel(byte phase, double x, double y, double z) {
        if (phase == 1 && duelPhase == 0) duelAge = 0;
        duelPhase = phase;
        duelCenter = new Vec3(x, y, z);
    }

    // ------------------------------------------------------------------ tick

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        prevFlash = flash;
        flash = flash < 0.01f ? 0 : flash * 0.86f;
        prevNight = night;
        prevWarp = warp;
        prevDuelK = duelK;
        if (level == null || mc.player == null) return;
        Entity cam = mc.getCameraEntity() == null ? mc.player : mc.getCameraEntity();

        // Eternal Night nearby
        float nightTarget = 0, warpTarget = 0;
        for (Player p : level.players()) {
            ItemStack s = p.getMainHandItem();
            if (s.getItem() instanceof NightfallItem && LegendSword.isAwake(s)) {
                float k = p == cam ? 1f : Mth.clamp(1f - p.distanceTo(cam) / 64f, 0f, 1f);
                nightTarget = Math.max(nightTarget, k);
                warpTarget = Math.max(warpTarget, p == cam ? 0.9f : k * 0.6f);
            }
        }
        if (duelPhase != 0) {
            duelAge++;
            float k = Mth.clamp(1f - (float) cam.position().distanceTo(duelCenter) / 128f, 0f, 1f);
            nightTarget = Math.max(nightTarget, (duelPhase == 2 ? 0.85f : Math.min(0.7f, duelAge / 20f)) * k);
            warpTarget = Math.max(warpTarget, 0.35f * k);
        }
        night = approach(night, nightTarget, 0.04f);
        warp = approach(warp, warpTarget, 0.05f);
        duelK = approach(duelK, duelPhase == 0 ? 0 : duelPhase == 1 ? 0.6f : 1f, 0.03f);

        // resonance: the two blades within 12 blocks of each other (never in the Underthrone)
        RESONATING.clear();
        if (!com.example.utilitypack.world.Underthrone.is(level)) for (Player a : level.players()) {
            ItemStack sa = a.getMainHandItem();
            if (!(sa.getItem() instanceof LegendSword)) continue;
            for (Player b : level.players()) {
                if (a == b) continue;
                ItemStack sb = b.getMainHandItem();
                boolean pair = (sa.getItem() instanceof DawnwalkerItem && sb.getItem() instanceof NightfallItem)
                        || (sa.getItem() instanceof NightfallItem && sb.getItem() instanceof DawnwalkerItem);
                if (pair && a.distanceTo(b) <= 12) {
                    RESONATING.add(a.getId());
                    break;
                }
            }
        }
        long t = level.getGameTime();
        RandomSource r = level.random;
        for (int id : RESONATING) {
            if (!(level.getEntity(id) instanceof Player p)) continue;
            boolean dawn = p.getMainHandItem().getItem() instanceof DawnwalkerItem;
            Vec3 hand = hand(p);
            boolean pulse = t % 20 == 0; // both cores beat on the same tick
            int n = pulse ? 10 : 1;
            for (int i = 0; i < n; i++) {
                double dx = (r.nextDouble() - 0.5) * 0.5, dy = r.nextDouble() * 0.9, dz = (r.nextDouble() - 0.5) * 0.5;
                if (dawn) level.addParticle(i % 3 == 0 ? ParticleTypes.END_ROD : GOLD, hand.x + dx, hand.y + dy, hand.z + dz, 0, pulse ? 0.03 : 0.01, 0);
                else level.addParticle(i % 2 == 0 ? VIOLET : BLACK, hand.x + dx, hand.y + dy, hand.z + dz, 0, pulse ? 0.03 : 0.01, 0);
            }
        }
        boolean meResonating = RESONATING.contains(mc.player.getId()) || duelPhase != 0;
        if (meResonating && (hum == null || hum.isStopped())) {
            hum = new Hum();
            mc.getSoundManager().play(hum);
        }
    }

    private static float approach(float v, float target, float step) {
        return v < target ? Math.min(target, v + step) : Math.max(target, v - step);
    }

    private static Vec3 hand(Player p) {
        float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
        return p.position().add(-Math.cos(yaw) * 0.4 - Math.sin(yaw) * 0.3, 0.75, -Math.sin(yaw) * 0.4 + Math.cos(yaw) * 0.3);
    }

    public static float distortion(float partial) {
        return Mth.lerp(partial, prevWarp, warp);
    }

    private static boolean resonatingLocal() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && (RESONATING.contains(mc.player.getId()) || duelPhase != 0);
    }

    // ------------------------------------------------------------------ rendering

    /** The sky goes dark and an eclipse hangs overhead during Eternal Night (and the duel). */
    public static void renderSky(PoseStack ps, Camera camera, float partial) {
        float k = Mth.lerp(partial, prevNight, night);
        if (k < 0.01f) return;
        Matrix4f m = ps.last().pose();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float s = 90, a = 0.82f * k;
        float[][] faces = {{-s, -s, -s, s, -s, -s, s, s, -s, -s, s, -s}, {-s, -s, s, s, -s, s, s, s, s, -s, s, s},
                {-s, -s, -s, -s, -s, s, -s, s, s, -s, s, -s}, {s, -s, -s, s, -s, s, s, s, s, s, s, -s},
                {-s, s, -s, s, s, -s, s, s, s, -s, s, s}, {-s, -s, -s, s, -s, -s, s, -s, s, -s, -s, s}};
        for (float[] f : faces)
            for (int i = 0; i < 4; i++) bb.vertex(m, f[i * 3], f[i * 3 + 1], f[i * 3 + 2]).color(0.03f, 0.0f, 0.06f, a).endVertex();
        BufferUploader.drawWithShader(bb.end());
        Vector3f dir = new Vector3f(0.3f, 0.85f, 0.42f).normalize();
        Vector3f right = new Vector3f(dir).cross(0, 1, 0).normalize();
        Vector3f up = new Vector3f(right).cross(dir).normalize();
        eclipse(m, new Vector3f(dir).mul(80), right, up, 9f, k, false, 0);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** Solstice runes around awakened Dawnwalkers, and the giant eclipse over a duel. */
    public static void renderWorld(PoseStack ps, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = camera.getPosition();
        Vector3f left = camera.getLeftVector(), upV = camera.getUpVector();
        Vector3f right = new Vector3f(left).negate();
        float time = mc.level.getGameTime() + partial;

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean any = false;
        for (Player p : mc.level.players()) {
            ItemStack s = p.getMainHandItem();
            if (!(s.getItem() instanceof DawnwalkerItem) || !LegendSword.isAwake(s)) continue;
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
                // in first person keep them out of your face: a wider, lower ring
                drawRunes(buffers, ps, p.getPosition(partial).subtract(cam), right, upV, time, 1.6f, 0.35f);
            } else {
                drawRunes(buffers, ps, p.getPosition(partial).subtract(cam), right, upV, time, 1.05f, 1.0f);
            }
            any = true;
        }
        if (any) buffers.endBatch(RenderType.eyes(RUNES));

        float dk = Mth.lerp(partial, prevDuelK, duelK);
        if (dk > 0.01f) {
            Vec3 c = duelCenter.add(0, 14, 0).subtract(cam);
            float grow = Math.min(1f, (duelAge + partial) / 40f);
            float radius = (duelPhase == 2 ? 9f : 6f) * (0.3f + 0.7f * grow);
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            eclipse(ps.last().pose(), new Vector3f((float) c.x, (float) c.y, (float) c.z), right, upV, radius, dk, true, time * 0.01f);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private static void drawRunes(MultiBufferSource buffers, PoseStack ps, Vec3 feet, Vector3f right, Vector3f up, float time, float radius, float height) {
        VertexConsumer vc = buffers.getBuffer(RenderType.eyes(RUNES));
        Matrix4f m = ps.last().pose();
        int n = 8;
        for (int i = 0; i < n; i++) {
            double a = time * 0.06 + i * Math.PI * 2 / n;
            float x = (float) (feet.x + Math.cos(a) * radius);
            float z = (float) (feet.z + Math.sin(a) * radius);
            float y = (float) (feet.y + height + Math.sin(time * 0.08 + i) * 0.12);
            float size = 0.16f;
            float u0 = i / (float) n, u1 = (i + 1) / (float) n;
            float pulse = 0.75f + 0.25f * (float) Math.sin(time * 0.2 + i);
            float[][] corners = {{-1, -1, u0, 1}, {1, -1, u1, 1}, {1, 1, u1, 0}, {-1, 1, u0, 0}};
            for (int pass = 0; pass < 2; pass++) {
                for (int c = 0; c < 4; c++) {
                    float[] cc = corners[pass == 0 ? c : 3 - c];
                    float vx = x + (right.x() * cc[0] + up.x() * cc[1]) * size;
                    float vy = y + (right.y() * cc[0] + up.y() * cc[1]) * size;
                    float vz = z + (right.z() * cc[0] + up.z() * cc[1]) * size;
                    vc.vertex(m, vx, vy, vz).color(1f * pulse, 0.8f * pulse, 0.35f * pulse, 1f).uv(cc[2], cc[3])
                            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
                }
            }
        }
    }

    /**
     * An eclipse: glowing corona, a bright rim, a black disc. In the duel the rim is half gold,
     * half violet, and slowly turns.
     */
    private static void eclipse(Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float radius, float alpha, boolean duel, float spin) {
        int n = 64;
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        // corona and rim, added on top of whatever is behind
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < n; i++) {
            double a0 = i * Math.PI * 2 / n + spin, a1 = (i + 1) * Math.PI * 2 / n + spin;
            float[] col0 = color(a0 - spin, duel), col1 = color(a1 - spin, duel);
            float flick = 0.85f + 0.15f * (float) Math.sin(i * 1.7 + spin * 40);
            ring(bb, m, c, right, up, a0, a1, radius * 0.98f, radius * 2.4f, col0, col1, 0.55f * alpha * flick, 0f);
            ring(bb, m, c, right, up, a0, a1, radius * 0.96f, radius * 1.12f, col0, col1, 0.95f * alpha, 0.5f * alpha);
        }
        BufferUploader.drawWithShader(bb.end());
        // the dark disc
        RenderSystem.defaultBlendFunc();
        bb.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        bb.vertex(m, c.x(), c.y(), c.z()).color(0.0f, 0.0f, 0.01f, alpha).endVertex();
        for (int i = 0; i <= n; i++) {
            double a = i * Math.PI * 2 / n;
            float x = (float) Math.cos(a) * radius, y = (float) Math.sin(a) * radius;
            bb.vertex(m, c.x() + right.x() * x + up.x() * y, c.y() + right.y() * x + up.y() * y, c.z() + right.z() * x + up.z() * y)
                    .color(0.02f, 0.0f, 0.04f, alpha).endVertex();
        }
        BufferUploader.drawWithShader(bb.end());
    }

    private static float[] color(double a, boolean duel) {
        if (!duel) return new float[]{0.65f, 0.3f, 1f};
        float t = (float) (0.5 + 0.5 * Math.cos(a)); // 1 on the right (gold), 0 on the left (violet)
        return new float[]{Mth.lerp(t, 0.6f, 1f), Mth.lerp(t, 0.25f, 0.78f), Mth.lerp(t, 1f, 0.25f)};
    }

    private static void ring(BufferBuilder bb, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, double a0, double a1,
                             float r0, float r1, float[] col0, float[] col1, float inner, float outer) {
        float[][] pts = {{(float) a0, r0, inner}, {(float) a0, r1, outer}, {(float) a1, r1, outer}, {(float) a1, r0, inner}};
        for (int i = 0; i < 4; i++) {
            float[] p = pts[i];
            float[] col = i < 2 ? col0 : col1;
            float x = (float) Math.cos(p[0]) * p[1], y = (float) Math.sin(p[0]) * p[1];
            bb.vertex(m, c.x() + right.x() * x + up.x() * y, c.y() + right.y() * x + up.y() * y, c.z() + right.z() * x + up.z() * y)
                    .color(col[0], col[1], col[2], p[2]).endVertex();
        }
    }

    public static void renderHud(GuiGraphics g, int w, int h, float partial) {
        float f = Mth.lerp(partial, prevFlash, flash);
        if (f > 0.01f) {
            int a = (int) (Math.min(1f, f) * 210);
            g.fill(0, 0, w, h, (a << 24) | 0xFFF3D0);
        }
    }

    // ------------------------------------------------------------------ fog

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        float k = Mth.lerp((float) event.getPartialTick(), prevNight, night);
        if (k < 0.01f) return;
        event.setNearPlaneDistance(Mth.lerp(k, event.getNearPlaneDistance(), 0f));
        event.setFarPlaneDistance(Mth.lerp(k, event.getFarPlaneDistance(), Math.min(event.getFarPlaneDistance(), 40f)));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float k = Mth.lerp((float) event.getPartialTick(), prevNight, night);
        if (k < 0.01f) return;
        event.setRed(Mth.lerp(k, event.getRed(), 0.05f));
        event.setGreen(Mth.lerp(k, event.getGreen(), 0.01f));
        event.setBlue(Mth.lerp(k, event.getBlue(), 0.09f));
    }

    public static void reset() {
        flash = prevFlash = 0;
        night = prevNight = 0;
        warp = prevWarp = 0;
        duelK = prevDuelK = 0;
        duelPhase = 0;
        RESONATING.clear();
        if (hum != null) Minecraft.getInstance().getSoundManager().stop(hum);
        hum = null;
    }

    /** The low celestial hum while the two blades are near each other. */
    private static final class Hum extends AbstractTickableSoundInstance {
        private int fade = 0;

        Hum() {
            super(ModSounds.SWORD_RESONANCE.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.01f;
        }

        @Override
        public void tick() {
            fade = resonatingLocal() ? Math.min(20, fade + 1) : fade - 1;
            if (fade < 0) {
                stop();
                return;
            }
            volume = Math.max(0.01f, 0.6f * fade / 20f);
        }
    }
}
