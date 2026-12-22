package com.example.trickshot.client;

import com.example.trickshot.Net;
import com.example.trickshot.ShotServer;
import com.example.trickshot.Style;
import com.example.trickshot.Trickshot;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.Command;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.commands.Commands;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * Everything you see: the dotted line to where your arrow lands (and what it'll hit), the power meter
 * with its perfect-release window, your shot style, and your score.
 * Keys: V = next shot style, B = preview on/off, Alt + scroll (bow in hand) = curve strength.
 */
public final class TrickshotClient {
    static final KeyMapping CYCLE = new KeyMapping("key.trickshot.style", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.trickshot");
    static final KeyMapping PREVIEW = new KeyMapping("key.trickshot.preview", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.trickshot");

    private static long styleShownUntil;

    private TrickshotClient() {}

    @Mod.EventBusSubscriber(modid = Trickshot.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            Settings.load();
        }

        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(CYCLE);
            event.register(PREVIEW);
        }
    }

    @Mod.EventBusSubscriber(modid = Trickshot.MODID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            while (CYCLE.consumeClick()) {
                Settings.style = Settings.style.next();
                Settings.save();
                sendStyle();
                styleShownUntil = System.currentTimeMillis() + 2500;
                if (!Aim.serverHasMod() && Settings.style != Style.STRAIGHT)
                    mc.player.displayClientMessage(Component.literal("This server doesn't have Trickshot, so shots fly straight here.").withStyle(ChatFormatting.GRAY), true);
                else mc.player.displayClientMessage(Component.literal("Shot: " + label()).withStyle(ChatFormatting.GOLD), true);
            }
            while (PREVIEW.consumeClick()) {
                Settings.preview = !Settings.preview;
                Settings.save();
                mc.player.displayClientMessage(Component.literal("Trajectory preview " + (Settings.preview ? "on" : "off")).withStyle(ChatFormatting.GRAY), true);
            }
        }

        @SubscribeEvent
        public static void scroll(InputEvent.MouseScrollingEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null || !Screen.hasAltDown() || !holdingLauncher(mc.player)) return;
            int d = event.getScrollDelta() > 0 ? 1 : -1;
            Settings.strength = Mth.clamp(Settings.strength + d, Style.MIN_STRENGTH, Style.MAX_STRENGTH);
            Settings.save();
            sendStyle();
            styleShownUntil = System.currentTimeMillis() + 2500;
            event.setCanceled(true);
        }

        @SubscribeEvent
        public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
            sendStyle();
        }

        /** A perfect release: a little chime the moment you let go. */
        @SubscribeEvent
        public static void loose(ArrowLooseEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (!event.getLevel().isClientSide() || event.getEntity() != mc.player) return;
            int t = event.getCharge();
            if (t >= ShotServer.PERFECT_FROM && t <= ShotServer.PERFECT_TO)
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.8f, 0.9f));
        }

        @SubscribeEvent
        public static void commands(RegisterClientCommandsEvent event) {
            event.getDispatcher().register(Commands.literal("trickshot")
                    .then(Commands.literal("reset").executes(c -> {
                        Score.reset();
                        c.getSource().sendSuccess(() -> Component.literal("Trickshot score reset."), false);
                        return Command.SINGLE_SUCCESS;
                    }))
                    .then(Commands.literal("score").executes(c -> {
                        Settings.scoreHud = !Settings.scoreHud;
                        Settings.save();
                        c.getSource().sendSuccess(() -> Component.literal("Score display " + (Settings.scoreHud ? "on" : "off") + "."), false);
                        return Command.SINGLE_SUCCESS;
                    }))
                    .then(Commands.literal("preview").executes(c -> {
                        Settings.preview = !Settings.preview;
                        Settings.save();
                        c.getSource().sendSuccess(() -> Component.literal("Trajectory preview " + (Settings.preview ? "on" : "off") + "."), false);
                        return Command.SINGLE_SUCCESS;
                    })));
        }

        // -------------------------------------------------------------- the line

        @SubscribeEvent
        public static void renderWorld(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || !Settings.preview) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            Aim.Path path = Aim.current(event.getPartialTick());
            if (path == null || path.points().size() < 2) return;
            Vec3 cam = event.getCamera().getPosition();
            PoseStack ps = event.getPoseStack();
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            boolean onTarget = path.target() != null;
            float cr = onTarget ? 1f : 1f, cg = onTarget ? 0.35f : 1f, cb = onTarget ? 0.3f : 1f;

            // dots along the path, getting fainter the farther out they are
            VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
            Matrix4f m = ps.last().pose();
            Vector3f left = event.getCamera().getLeftVector(), up = event.getCamera().getUpVector();
            int n = path.points().size();
            for (int i = 2; i < n; i++) {
                Vec3 a = path.points().get(i - 1), b = path.points().get(i);
                double len = a.distanceTo(b);
                int dots = Math.max(1, (int) (len / 0.6));
                for (int k = 0; k < dots; k++) {
                    Vec3 d = a.lerp(b, k / (double) dots).subtract(cam);
                    float fade = 1f - 0.7f * (i / (float) n);
                    dot(vc, m, d, left, up, 0.035f, cr, cg, cb, 0.75f * fade);
                }
            }
            buffers.endBatch(RenderType.lightning());

            // where it lands: a box on the target, or a marker on the block face
            VertexConsumer lines = buffers.getBuffer(RenderType.lines());
            ps.pushPose();
            ps.translate(-cam.x, -cam.y, -cam.z);
            if (onTarget) {
                AABB bb = path.target().getBoundingBox().inflate(0.05);
                LevelRenderer.renderLineBox(ps, lines, bb, 1f, 0.3f, 0.25f, 1f);
            } else if (path.end() != null && path.face() != null) {
                Vec3 e = path.end();
                Direction f = path.face();
                double s = 0.25, lift = 0.02;
                // a flat square lying on the face it hits, lifted just off the surface
                double x0 = e.x - s, x1 = e.x + s, y0 = e.y - s, y1 = e.y + s, z0 = e.z - s, z1 = e.z + s;
                switch (f.getAxis()) {
                    case X -> x0 = x1 = e.x + f.getStepX() * lift;
                    case Y -> y0 = y1 = e.y + f.getStepY() * lift;
                    case Z -> z0 = z1 = e.z + f.getStepZ() * lift;
                }
                AABB mark = new AABB(x0, y0, z0, x1, y1, z1);
                LevelRenderer.renderLineBox(ps, lines, mark, 1f, 1f, 1f, 0.9f);
            }
            ps.popPose();
            buffers.endBatch(RenderType.lines());
        }

        private static void dot(VertexConsumer vc, Matrix4f m, Vec3 c, Vector3f left, Vector3f up, float s, float r, float g, float b, float a) {
            float x = (float) c.x, y = (float) c.y, z = (float) c.z;
            vc.vertex(m, x + (left.x() + up.x()) * s, y + (left.y() + up.y()) * s, z + (left.z() + up.z()) * s).color(r, g, b, a).endVertex();
            vc.vertex(m, x + (left.x() - up.x()) * s, y + (left.y() - up.y()) * s, z + (left.z() - up.z()) * s).color(r, g, b, a).endVertex();
            vc.vertex(m, x + (-left.x() - up.x()) * s, y + (-left.y() - up.y()) * s, z + (-left.z() - up.z()) * s).color(r, g, b, a).endVertex();
            vc.vertex(m, x + (-left.x() + up.x()) * s, y + (-left.y() + up.y()) * s, z + (-left.z() + up.z()) * s).color(r, g, b, a).endVertex();
        }

        // -------------------------------------------------------------- the HUD

        @SubscribeEvent
        public static void renderHud(RenderGuiEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            GuiGraphics g = event.getGuiGraphics();
            int w = g.guiWidth(), h = g.guiHeight();
            LocalPlayer p = mc.player;
            boolean holding = holdingLauncher(p);
            int cx = w / 2, y = h / 2 + 12;

            // power meter while drawing a bow: gold in the perfect window
            if (p.isUsingItem() && p.getUseItem().getItem() instanceof BowItem) {
                int t = p.getTicksUsingItem();
                float power = BowItem.getPowerForTime(t);
                boolean perfect = t >= ShotServer.PERFECT_FROM && t <= ShotServer.PERFECT_TO;
                boolean over = t > ShotServer.PERFECT_TO;
                int bw = 40;
                g.fill(cx - bw / 2 - 1, y - 1, cx + bw / 2 + 1, y + 3, 0xA0000000);
                int col = perfect ? 0xFFFFD34A : over ? 0xFF9A9AA0 : 0xFFF2F2F2;
                g.fill(cx - bw / 2, y, cx - bw / 2 + (int) (bw * power), y + 2, col);
                if (perfect) g.drawCenteredString(mc.font, "PERFECT", cx, y + 5, 0xFFFFD34A);
                y += perfect ? 16 : 6;
            }
            // your shot style, for a moment after changing it, or while lining up a curve
            boolean curved = Aim.activeStyle() != Style.STRAIGHT;
            if (holding && (System.currentTimeMillis() < styleShownUntil || curved)) {
                g.pose().pushPose();
                g.pose().translate(cx, y, 0);
                g.pose().scale(0.75f, 0.75f, 1);
                g.drawCenteredString(mc.font, label(), 0, 0, curved ? 0xFFFFC060 : 0xFFCCCCCC);
                g.pose().popPose();
            }
            // score: top right, while you've got a bow out or just after a shot lands
            if (Settings.scoreHud && Score.shots > 0 && (holding || System.currentTimeMillis() < Score.shownUntil)) {
                int acc = Math.round(100f * Score.hits / Score.shots);
                String[] rows = {
                        "Hits " + Score.hits + "/" + Score.shots + "  (" + acc + "%)",
                        "Streak " + Score.streak + "  best " + Score.best,
                        String.format("Longest hit %.1fm", Score.longest)};
                int ty = 6;
                for (String r : rows) {
                    g.drawString(mc.font, r, w - 6 - mc.font.width(r), ty, 0xFFE8E8E8, true);
                    ty += 10;
                }
            }
        }
    }

    static String label() {
        Style s = Settings.style;
        if (s == Style.STRAIGHT) return s.label;
        String bars = "\u25AE".repeat(Settings.strength) + "\u25AF".repeat(Style.MAX_STRENGTH - Settings.strength);
        return s.label + " " + bars;
    }

    static boolean holdingLauncher(Player p) {
        return p.getMainHandItem().getItem() instanceof BowItem || p.getMainHandItem().getItem() instanceof CrossbowItem
                || p.getOffhandItem().getItem() instanceof BowItem || p.getOffhandItem().getItem() instanceof CrossbowItem;
    }

    static void sendStyle() {
        if (Aim.serverHasMod()) Net.CHANNEL.sendToServer(new Net.SetStyle((byte) Settings.style.ordinal(), (byte) Settings.strength));
    }
}
