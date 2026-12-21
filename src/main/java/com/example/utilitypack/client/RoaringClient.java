package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModSounds;
import com.example.utilitypack.roaring.RoaringShared;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.UUID;

/** Everything the Roaring looks and sounds like on this client. */
@Mod.EventBusSubscriber(modid = UtilityPack.MODID, value = Dist.CLIENT)
public final class RoaringClient {
    private static final DustParticleOptions SKY_SPECK = new DustParticleOptions(new Vector3f(0.7f, 0.25f, 1f), 1.4f);
    private static final DustParticleOptions DARK = new DustParticleOptions(new Vector3f(0.1f, 0.02f, 0.14f), 1.2f);

    private static float dark, prevDark;
    private static boolean musicStopped, climax, finalForm;
    private static int fadeTicks, fadeTotal;
    private static int revealTicks, revealTotal;
    private static int corruptTicks;
    /** A hero's last ride (Final Ride at stage 4): the sky turns gold, then the Titans flinch. */
    private static boolean heroRide;
    private static float gold, prevGold;
    private static int falterTicks;
    private static final int FALTER = 220;
    private static int focusTicks;
    private static UUID focus;
    private static byte endKind = -1;
    private static int endTicks, endTotal;
    private static String endName = "";
    private static Loop music;
    private static SoundInstance credits;

    /** Lyrics, timed to the credits songs (seconds from the start of the song). */
    private static final double[] DARK_T = {4.14, 8.28, 12.41, 16.55, 20.69, 24.83, 28.97, 33.10, 37.24, 41.38, 45.52, 49.66, 53.02};
    private static final String[] DARK_L = {"We walked the road together,", "I smiled and held the flame,", "you never saw the shadow",
            "was waiting in my name.", "The fountain sang in silence,", "the sky forgot its blue,", "and every star went out tonight",
            "for everyone but you.", "I said the dark was patient,", "I said it never sleeps\u2014", "now there's no one left awake",
            "and no light left to keep.", ""};
    private static final double[] LIGHT_T = {4.14, 8.28, 12.41, 16.55, 20.69, 24.83, 28.97, 33.10, 37.24, 41.38, 45.52, 49.66, 53.79};
    private static final String[] LIGHT_L = {"We walked the road together,", "you smiled and held the flame,", "I never saw the shadow",
            "was waiting in your name.", "The fountain fell to silence,", "the sky remembered blue,", "and every star came home tonight",
            "for everyone but you.", "You said the dark was patient,", "you said it never sleeps\u2014", "then we'll keep the light awake",
            "for as long as it keeps.", ""};

    private static void stopCredits() {
        if (credits != null) Minecraft.getInstance().getSoundManager().stop(credits);
        credits = null;
    }

    private RoaringClient() {}

    // ------------------------------------------------------------------ packets

    public static void state(Net.RoaringState m) {
        boolean was = RoaringShared.active();
        RoaringShared.stage = m.stage();
        RoaringShared.progress = m.progress();
        RoaringShared.usurper = m.usurper().isEmpty() ? null : UUID.fromString(m.usurper());
        RoaringShared.flags = m.flags();
        RoaringShared.fountain = m.fountain();
        RoaringShared.endingTick = m.endingTick();
        if (!RoaringShared.active()) {
            musicStopped = false;
            climax = false;
            finalForm = false;
        }
        // once it's over the Usurper's armor is gone (only the horns they were given stay)
        if (RoaringShared.corrupted()) finalForm = false;
        Minecraft mc = Minecraft.getInstance();
        // names above heads follow the state ("THE USURPER" on, then off again)
        if (mc.level != null) for (Player p : mc.level.players()) p.refreshDisplayName();
    }

    public static void cine(byte kind, int ticks, String text) {
        switch (kind) {
            case Net.RoaringCine.REVEAL -> {
                revealTicks = revealTotal = ticks;
            }
            case Net.RoaringCine.MUSIC_STOP -> {
                musicStopped = true;
                stopMusic();
            }
            case Net.RoaringCine.MUSIC_CLIMAX -> {
                musicStopped = false;
                climax = true;
            }
            case Net.RoaringCine.MUSIC_FADE -> {
                fadeTicks = fadeTotal = Math.max(1, ticks);
            }
            case Net.RoaringCine.FOCUS -> {
                focusTicks = ticks;
                focus = text.isEmpty() ? null : UUID.fromString(text);
            }
            case Net.RoaringCine.FINAL_FORM -> finalForm = true;
            case Net.RoaringCine.CORRUPT -> corruptTicks = ticks;
            case Net.RoaringCine.HERO_RIDE -> {
                heroRide = true;
                stopMusic(); // let the ride's own song be the only thing playing
            }
            case Net.RoaringCine.HERO_FALTER -> {
                heroRide = false;
                falterTicks = FALTER;
                if (ticks == 1) Minecraft.getInstance().gameRenderer.displayItemActivation(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
            }
            case Net.RoaringCine.END_DARK, Net.RoaringCine.END_LIGHT, Net.RoaringCine.END_DEFEAT -> {
                endKind = kind;
                endTicks = endTotal = ticks;
                endName = text;
                // the credits song: the Usurper's if they won, the survivors' otherwise (the beaten Usurper hears theirs too)
                musicStopped = true;
                stopMusic();
                stopCredits();
                Minecraft mc = Minecraft.getInstance();
                mc.getMusicManager().stopPlaying();
                credits = net.minecraft.client.resources.sounds.SimpleSoundInstance.forMusic(
                        kind == Net.RoaringCine.END_DARK ? ModSounds.CREDITS_DARK.get() : ModSounds.CREDITS_LIGHT.get());
                mc.getSoundManager().play(credits);
            }
            case Net.RoaringCine.RESTORE -> {
                stopMusic();
                fadeTicks = 0;
                musicStopped = false;
                climax = false;
                finalForm = false;
                corruptTicks = 0;
                heroRide = false;
                falterTicks = 0;
                gold = prevGold = 0;
            }
            default -> { }
        }
    }

    public static void openOffer() {
        Minecraft.getInstance().setScreen(new UsurperOfferScreen());
    }

    public static boolean finalForm() {
        return finalForm;
    }

    // ------------------------------------------------------------------ tick

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        prevDark = dark;
        prevGold = gold;
        if (falterTicks > 0) falterTicks--;
        float goldWant = heroRide ? 1f : falterTicks > 0 ? falterTicks / (float) FALTER : 0f;
        gold += Mth.clamp(goldWant - gold, -0.02f, 0.03f);
        if (mc.level == null || mc.player == null) return;
        int stage = RoaringShared.stage;
        float target = switch (stage) {
            case 1 -> 0.18f;
            case 2 -> 0.55f;
            case 3 -> 0.72f;
            case 4 -> 0.85f;
            default -> 0f;
        };
        if (RoaringShared.corrupted()) target = 0.6f;
        if (RoaringShared.usurperWinning()) target = RoaringShared.endingTick > 20 ? 1f : 0.9f;
        if (RoaringShared.survivorsWinning() && RoaringShared.endingTick > 80) target = Math.max(0, 0.7f - (RoaringShared.endingTick - 80) / 300f);
        dark += Mth.clamp(target - dark, -0.01f, 0.01f);

        if (revealTicks > 0) revealTicks--;
        if (corruptTicks > 0) corruptTicks--;
        if (endTicks > 0) {
            mc.getMusicManager().stopPlaying(); // nothing talks over the credits
            if (--endTicks == 0) {
                endKind = -1;
                credits = null;
            }
        }

        RandomSource r = mc.level.random;
        Vec3 p = mc.player.position();
        if (stage >= 1 || RoaringShared.corrupted()) {
            // strange specks high in the sky
            if (r.nextInt(3) == 0) mc.level.addParticle(SKY_SPECK, p.x + (r.nextDouble() - 0.5) * 60, p.y + 18 + r.nextDouble() * 20, p.z + (r.nextDouble() - 0.5) * 60, 0, -0.02, 0);
        }
        if (stage >= 2 || RoaringShared.corrupted()) {
            for (int i = 0; i < (stage >= 3 ? 4 : 2); i++)
                mc.level.addParticle(r.nextBoolean() ? DARK : ParticleTypes.ASH, p.x + (r.nextDouble() - 0.5) * 20, p.y + r.nextDouble() * 8, p.z + (r.nextDouble() - 0.5) * 20, 0.01, -0.01, 0.01);
        }

        // the camera drifts toward the Usurper during the big moments
        if (focusTicks > 0) {
            focusTicks--;
            if (focus != null && !focus.equals(mc.player.getUUID())) {
                Player u = mc.level.getPlayerByUUID(focus);
                if (u != null) {
                    Vec3 d = u.getEyePosition().subtract(mc.player.getEyePosition());
                    float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
                    float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
                    mc.player.setYRot(Mth.rotLerp(0.08f, mc.player.getYRot(), yaw));
                    mc.player.setXRot(Mth.lerp(0.08f, mc.player.getXRot(), pitch));
                }
            }
        }

        // music
        SoundEvent want = null;
        if ((RoaringShared.active() || climax) && !musicStopped && !heroRide) {
            boolean fight = (RoaringShared.transformed() || RoaringShared.stage >= 3) && !climax && !RoaringShared.usurperWinning();
            want = fight ? ModSounds.USURPER_FIGHT.get() : ModSounds.THE_ROARING.get();
        }
        if (RoaringShared.corrupted()) want = null;
        if (want != null) {
            if (music == null || music.isStopped() || music.event != want) {
                stopMusic();
                music = new Loop(want);
                mc.getSoundManager().play(music);
            }
            mc.getMusicManager().stopPlaying();
        } else if (music != null && !music.fadingOut) {
            music.fadingOut = true;
        }
        if (fadeTicks > 0) fadeTicks--;
    }

    private static void stopMusic() {
        if (music != null) Minecraft.getInstance().getSoundManager().stop(music);
        music = null;
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        final SoundEvent event;
        boolean fadingOut;
        float level = 0.01f;

        Loop(SoundEvent e) {
            super(e, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.event = e;
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.01f;
        }

        @Override
        public void tick() {
            float target = fadingOut ? 0f : 1f;
            if (RoaringShared.survivorsWinning()) target = fadeTotal > 0 ? (float) fadeTicks / fadeTotal : 0f;
            level += Mth.clamp(target - level, -0.02f, 0.04f);
            if (fadingOut && level <= 0.01f) {
                stop();
                return;
            }
            volume = Math.max(0.01f, level);
            pitch = RoaringShared.survivorsWinning() ? Math.max(0.6f, 1f - RoaringShared.endingTick / 400f) : 1f;
        }
    }

    // ------------------------------------------------------------------ sky, titans, fog

    public static void renderSky(PoseStack ps, Camera cam, float partial) {
        float k = Mth.lerp(partial, prevDark, dark);
        boolean titans = RoaringShared.stage >= 3 || RoaringShared.titans() || RoaringShared.corrupted();
        if (k < 0.01f && !titans) return;
        Matrix4f m = ps.last().pose();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder bb = Tesselator.getInstance().getBuilder();
        if (k > 0.01f) {
            boolean black = RoaringShared.usurperWinning() && RoaringShared.endingTick < 100;
            float gk = Mth.lerp(partial, prevGold, gold) * 0.75f;
            float r0 = black ? 0 : Mth.lerp(gk, 0.32f, 0.85f), g0 = Mth.lerp(gk, 0.02f, 0.6f), b0 = black ? 0 : Mth.lerp(gk, 0.2f, 0.18f);   // deep red-purple (gold while a hero rides)
            bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            float s = 90;
            float[][] faces = {{-s, -s, -s, s, -s, -s, s, s, -s, -s, s, -s}, {-s, -s, s, s, -s, s, s, s, s, -s, s, s},
                    {-s, -s, -s, -s, -s, s, -s, s, s, -s, s, -s}, {s, -s, -s, s, -s, s, s, s, s, s, s, -s},
                    {-s, s, -s, s, s, -s, s, s, s, -s, s, s}, {-s, -s, -s, s, -s, -s, s, -s, s, -s, -s, s}};
            for (int fi = 0; fi < faces.length; fi++) {
                float[] f = faces[fi];
                for (int i = 0; i < 4; i++) {
                    // redder toward the horizon, more purple overhead
                    float up = f[i * 3 + 1] > 0 ? 1 : 0;
                    bb.vertex(m, f[i * 3], f[i * 3 + 1], f[i * 3 + 2]).color(r0 * (1.1f - up * 0.4f), g0, b0 * (0.6f + up * 0.6f), 0.85f * k).endVertex();
                }
            }
            BufferUploader.drawWithShader(bb.end());
        }
        if (titans) drawTitans(m, bb, partial);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** Four colossal silhouettes standing at the horizon, red-eyed once the Titans have arrived. */
    private static void drawTitans(Matrix4f m, BufferBuilder bb, float partial) {
        boolean arrived = RoaringShared.titans() || RoaringShared.corrupted();
        float size = arrived ? 1f : 0.6f;
        float alpha = arrived ? 0.92f : 0.45f;
        float time = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime() + partial;
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int t = 0; t < 4; t++) {
            double ang = Math.toRadians(35 + t * 90 + Math.sin(time * 0.002 + t) * 3);
            Vector3f dir = new Vector3f((float) Math.cos(ang), 0, (float) Math.sin(ang));
            Vector3f right = new Vector3f(-dir.z, 0, dir.x);
            float gk = Mth.lerp(partial, prevGold, gold);
            // they flinch back when the hero's ride ends, then slowly stand up again
            float flinch = falterTicks > 0 ? (float) Math.sin(Math.min(1f, (FALTER - falterTicks + partial) / 12f) * Math.PI / 2) * (falterTicks / (float) FALTER) : 0;
            float d = 85 + flinch * 25, base = -25 - flinch * 18, sway = (float) Math.sin(time * 0.01 + t * 1.7) * 1.5f * (heroRide ? 0 : 1);
            float h = 60 * size;
            // legs, body, shoulders, head, arms (all in the plane facing you)
            quad(bb, m, dir, right, d, -0.22f * h, -0.05f * h, base, base + 0.42f * h, 0.03f, alpha);
            quad(bb, m, dir, right, d, 0.05f * h, 0.22f * h, base, base + 0.42f * h, 0.03f, alpha);
            quad(bb, m, dir, right, d, -0.27f * h + sway, 0.27f * h + sway, base + 0.4f * h, base + 0.82f * h, 0.03f, alpha);
            quad(bb, m, dir, right, d, -0.38f * h + sway, 0.38f * h + sway, base + 0.76f * h, base + 0.86f * h, 0.03f, alpha);
            quad(bb, m, dir, right, d, -0.1f * h + sway * 1.2f, 0.1f * h + sway * 1.2f, base + 0.86f * h, base + 1.02f * h, 0.03f, alpha);
            quad(bb, m, dir, right, d, -0.42f * h + sway, -0.31f * h + sway, base + 0.3f * h, base + 0.82f * h, 0.03f, alpha);
            quad(bb, m, dir, right, d, 0.31f * h + sway, 0.42f * h + sway, base + 0.3f * h, base + 0.82f * h, 0.03f, alpha);
            if (arrived) {
                float y = base + 0.95f * h;
                float pulse = 0.7f + 0.3f * (float) Math.sin(time * 0.1 + t);
                float er = Mth.lerp(gk, pulse, 1f), eg = Mth.lerp(gk, 0.05f, 0.85f), eb = Mth.lerp(gk, 0.05f, 0.3f);
                quadC(bb, m, dir, right, d - 0.5f, -0.06f * h + sway * 1.2f, -0.02f * h + sway * 1.2f, y - 0.015f * h, y + 0.015f * h, er, eg, eb, 1f);
                quadC(bb, m, dir, right, d - 0.5f, 0.02f * h + sway * 1.2f, 0.06f * h + sway * 1.2f, y - 0.015f * h, y + 0.015f * h, er, eg, eb, 1f);
            }
        }
        BufferUploader.drawWithShader(bb.end());
    }

    private static void quad(BufferBuilder bb, Matrix4f m, Vector3f dir, Vector3f right, float d, float x0, float x1, float y0, float y1, float c, float a) {
        quadC(bb, m, dir, right, d, x0, x1, y0, y1, c, 0.01f, c * 1.5f, a);
    }

    private static void quadC(BufferBuilder bb, Matrix4f m, Vector3f dir, Vector3f right, float d, float x0, float x1, float y0, float y1,
                              float r, float g, float b, float a) {
        float cx = dir.x * d, cz = dir.z * d;
        bb.vertex(m, cx + right.x * x0, y0, cz + right.z * x0).color(r, g, b, a).endVertex();
        bb.vertex(m, cx + right.x * x1, y0, cz + right.z * x1).color(r, g, b, a).endVertex();
        bb.vertex(m, cx + right.x * x1, y1, cz + right.z * x1).color(r, g, b, a).endVertex();
        bb.vertex(m, cx + right.x * x0, y1, cz + right.z * x0).color(r, g, b, a).endVertex();
    }

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        float k = Mth.lerp((float) event.getPartialTick(), prevDark, dark);
        if (k < 0.3f) return;
        float f = (k - 0.3f) / 0.7f;
        event.setFarPlaneDistance(Mth.lerp(f, event.getFarPlaneDistance(), Math.min(event.getFarPlaneDistance(), 72f)));
        event.setNearPlaneDistance(Mth.lerp(f, event.getNearPlaneDistance(), 0f));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float k = Mth.lerp((float) event.getPartialTick(), prevDark, dark);
        if (k < 0.01f) return;
        float gk = Mth.lerp((float) event.getPartialTick(), prevGold, gold) * 0.7f;
        event.setRed(Mth.lerp(k, event.getRed(), Mth.lerp(gk, 0.22f, 0.7f)));
        event.setGreen(Mth.lerp(k, event.getGreen(), Mth.lerp(gk, 0.02f, 0.5f)));
        event.setBlue(Mth.lerp(k, event.getBlue(), Mth.lerp(gk, 0.14f, 0.2f)));
    }

    /** Stage 2 onward the world's own ambience goes quiet. */
    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        if (event.getSound() == null || RoaringShared.stage < 2 && !RoaringShared.corrupted()) return;
        SoundSource src = event.getSound().getSource();
        if ((src == SoundSource.AMBIENT || src == SoundSource.WEATHER) && !event.getSound().getLocation().getNamespace().equals(UtilityPack.MODID)
                && !event.getSound().getLocation().getPath().contains("dragon") && !event.getSound().getLocation().getPath().contains("ravager"))
            event.setSound(null);
    }

    // ------------------------------------------------------------------ HUD: reveal bars, corruption, ending screens

    public static void renderHud(GuiGraphics g, int w, int h, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (revealTicks > 0) {
            float age = revealTotal - revealTicks;
            float k = Math.min(1f, Math.min(age, revealTicks) / 15f);
            int bar = (int) (h * 0.12f * k);
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
        if (corruptTicks > 0) {
            int a = (int) (Math.min(1f, Math.min(corruptTicks, 300 - corruptTicks) / 30f) * 110);
            g.fillGradient(0, 0, w, h / 3, (a << 24) | 0x200010, 0x00000000);
            g.fillGradient(0, h * 2 / 3, w, h, 0x00000000, (a << 24) | 0x200010);
        }
        if (endKind >= 0 && endTicks > 0) {
            float age = endTotal - endTicks;
            float k = Math.min(1f, Math.min(age / 30f, endTicks / 30f));
            int a = (int) (k * 255);
            g.fill(0, 0, w, h, (a << 24));
            if (k > 0.2f) {
                String big, small;
                int col;
                if (endKind == Net.RoaringCine.END_DARK) {
                    big = "THE AGE OF DARKNESS";
                    small = "THE USURPER HAS WON.";
                    col = 0xB01030;
                } else if (endKind == Net.RoaringCine.END_LIGHT) {
                    big = "THE LAST LIGHT";
                    small = "THE SURVIVORS HAVE WON.";
                    col = 0xF2C14E;
                } else {
                    big = "DEFEATED";
                    small = "The Roaring is over. Your power is gone.";
                    col = 0x8A8A8A;
                }
                int ta = Math.max(4, (int) (k * 255));
                g.pose().pushPose();
                g.pose().translate(w / 2f, h / 2f - 24, 0);
                g.pose().scale(3f, 3f, 1);
                g.drawCenteredString(mc.font, Component.literal(big).withStyle(ChatFormatting.BOLD), 0, 0, (ta << 24) | col);
                g.pose().popPose();
                g.drawCenteredString(mc.font, small, w / 2, h / 2 + 14, (ta << 24) | 0xD0D0D0);
                if (endKind == Net.RoaringCine.END_DARK && !endName.isEmpty())
                    g.drawCenteredString(mc.font, endName + " - The One Who Started It All", w / 2, h / 2 + 30, (ta << 24) | 0x907080);
                drawLyrics(g, mc, w, h, age + partial, ta);
            }
        }
    }

    /** The current line of the credits song, fading in and out, with the line before it dimmed above. */
    private static void drawLyrics(GuiGraphics g, Minecraft mc, int w, int h, float ageTicks, int alpha) {
        boolean dark = endKind == Net.RoaringCine.END_DARK;
        double[] times = dark ? DARK_T : LIGHT_T;
        String[] lines = dark ? DARK_L : LIGHT_L;
        double t = ageTicks / 20.0;
        int cur = -1;
        for (int i = 0; i < times.length; i++) if (t >= times[i]) cur = i;
        if (cur < 0) return;
        int col = dark ? 0xC06070 : 0xF0D890;
        double into = t - times[cur];
        float fadeIn = (float) Math.min(1, into / 0.6);
        int a = (int) (alpha * fadeIn);
        int y = (int) (h * 0.72f);
        if (cur > 0 && !lines[cur - 1].isEmpty()) {
            int pa = (int) (alpha * 0.35f * (1 - fadeIn * 0.5f));
            if (pa > 4) g.drawCenteredString(mc.font, lines[cur - 1], w / 2, y - 14, (pa << 24) | 0x808080);
        }
        if (a > 4 && !lines[cur].isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(w / 2f, y, 0);
            g.pose().scale(1.35f, 1.35f, 1);
            g.drawCenteredString(mc.font, Component.literal(lines[cur]).withStyle(ChatFormatting.ITALIC), 0, 0, (a << 24) | col);
            g.pose().popPose();
        }
    }

    public static void reset() {
        heroRide = false;
        falterTicks = 0;
        gold = prevGold = 0;
        stopCredits();
        stopMusic();
        dark = prevDark = 0;
        revealTicks = corruptTicks = focusTicks = endTicks = fadeTicks = 0;
        endKind = -1;
        musicStopped = climax = finalForm = false;
        RoaringShared.stage = 0;
        RoaringShared.flags = 0;
        RoaringShared.usurper = null;
    }

    static boolean active() {
        return RoaringShared.active();
    }
}
