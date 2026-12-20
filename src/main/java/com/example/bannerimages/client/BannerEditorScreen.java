package com.example.bannerimages.client;

import com.example.bannerimages.BannerImages;
import com.example.bannerimages.net.ApplyEditPacket;
import com.example.bannerimages.net.BannerNetwork;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.io.ByteArrayInputStream;
import java.io.IOException;

/**
 * Lets the player drag and zoom the image inside a banner-shaped (1:2) frame. The numbers sent back
 * (centre + size relative to "fit") are resolution independent; the server applies them to the
 * original download.
 */
@OnlyIn(Dist.CLIENT)
public class BannerEditorScreen extends Screen {
    private static final double MIN_ZOOM = 0.05;
    private static final double MAX_ZOOM = 16.0;
    private static final int BUTTON_W = 120;

    private final String sessionId;
    private final ResourceLocation texture;
    private final int texW;
    private final int texH;
    private final int targetW;
    private final int targetH;

    // View state: which point of the image is in the middle of the banner, and how big the image is.
    private double cx = 0.5;
    private double cy = 0.5;
    private double zx = 1.0;
    private double zy = 1.0;
    private boolean lockAspect = true;

    private boolean dragging;
    private boolean submitted;
    private int frameX;
    private int frameY;
    private int frameW;
    private int frameH;
    private Button lockButton;

    public BannerEditorScreen(String sessionId, byte[] preview, int targetW, int targetH) throws IOException {
        super(Component.literal("Image editor"));
        this.sessionId = sessionId;
        this.targetW = Math.max(1, targetW);
        this.targetH = Math.max(1, targetH);
        NativeImage image = NativeImage.read(new ByteArrayInputStream(preview));
        this.texW = image.getWidth();
        this.texH = image.getHeight();
        DynamicTexture dynamic = new DynamicTexture(image);
        dynamic.setFilter(true, false);
        this.texture = new ResourceLocation(BannerImages.MODID, "editor/" + sessionId.toLowerCase());
        Minecraft.getInstance().getTextureManager().register(texture, dynamic);
    }

    @Override
    protected void init() {
        // The frame has the same shape as the finished picture (banner 1:2, painting 4:3, ...).
        int maxH = Math.max(100, Math.min(height - 70, 380));
        int maxW = Math.max(60, Math.min(width - BUTTON_W - 60, 420));
        double scale = Math.min((double) maxW / targetW, (double) maxH / targetH);
        frameW = Math.max(40, (int) Math.round(targetW * scale));
        frameH = Math.max(40, (int) Math.round(targetH * scale));
        int totalW = frameW + 16 + BUTTON_W;
        frameX = (width - totalW) / 2;
        frameY = (height - frameH) / 2;
        int bx = frameX + frameW + 16;
        int y = frameY;

        addRenderableWidget(Button.builder(Component.literal("Fit"), b -> presetFit())
                .bounds(bx, y, BUTTON_W, 20).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.literal("Fill (crop)"), b -> presetFill())
                .bounds(bx, y, BUTTON_W, 20).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.literal("Stretch"), b -> presetStretch())
                .bounds(bx, y, BUTTON_W, 20).build());
        y += 24;
        addRenderableWidget(Button.builder(Component.literal("Center"), b -> {
            cx = 0.5;
            cy = 0.5;
        }).bounds(bx, y, BUTTON_W, 20).build());
        y += 24;
        lockButton = addRenderableWidget(Button.builder(lockLabel(), b -> toggleLock())
                .bounds(bx, y, BUTTON_W, 20).build());

        int bottom = frameY + frameH;
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> done())
                .bounds(bx, bottom - 44, BUTTON_W, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                .bounds(bx, bottom - 20, BUTTON_W, 20).build());
    }

    private Component lockLabel() {
        return Component.literal("Lock shape: " + (lockAspect ? "On" : "Off"));
    }

    private void toggleLock() {
        lockAspect = !lockAspect;
        if (lockAspect) zy = zx;
        lockButton.setMessage(lockLabel());
    }

    private double fit() {
        return Math.min((double) frameW / texW, (double) frameH / texH);
    }

    private double dispW() {
        return texW * fit() * zx;
    }

    private double dispH() {
        return texH * fit() * zy;
    }

    private void presetFit() {
        cx = 0.5;
        cy = 0.5;
        zx = 1.0;
        zy = 1.0;
    }

    private void presetFill() {
        double z = Math.max((double) frameW / texW, (double) frameH / texH) / fit();
        cx = 0.5;
        cy = 0.5;
        zx = z;
        zy = z;
    }

    private void presetStretch() {
        cx = 0.5;
        cy = 0.5;
        zx = frameW / (texW * fit());
        zy = frameH / (texH * fit());
        lockAspect = false;
        lockButton.setMessage(lockLabel());
    }

    private void done() {
        submitted = true;
        BannerNetwork.CHANNEL.sendToServer(
                new ApplyEditPacket(sessionId, true, (float) cx, (float) cy, (float) zx, (float) zy));
        onClose();
    }

    @Override
    public void removed() {
        Minecraft.getInstance().getTextureManager().release(texture);
        if (!submitted) {
            BannerNetwork.CHANNEL.sendToServer(ApplyEditPacket.cancel(sessionId));
        }
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);

        g.drawCenteredString(font, "Drag to move, scroll to zoom", width / 2, Math.max(4, frameY - 24), 0xFFFFFF);
        g.drawCenteredString(font, lockAspect ? "Turn off Lock shape to scroll width (Shift) or height (Ctrl) separately"
                : "Scroll = both, Shift+scroll = width, Ctrl+scroll = height", width / 2,
                Math.max(16, frameY - 12), 0xAAAAAA);

        // Border + white cloth.
        g.fill(frameX - 2, frameY - 2, frameX + frameW + 2, frameY + frameH + 2, 0xFF777777);
        g.fill(frameX, frameY, frameX + frameW, frameY + frameH, 0xFFFFFFFF);

        // The image, clipped to the banner.
        double dw = dispW();
        double dh = dispH();
        int x = (int) Math.round(frameX + frameW / 2.0 - cx * dw);
        int y = (int) Math.round(frameY + frameH / 2.0 - cy * dh);
        g.enableScissor(frameX, frameY, frameX + frameW, frameY + frameH);
        g.blit(texture, x, y, (int) Math.round(dw), (int) Math.round(dh), 0, 0, texW, texH, texW, texH);
        g.disableScissor();

        g.drawString(font, "Finished picture", frameX, frameY + frameH + 6, 0xAAAAAA);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private boolean inFrame(double mx, double my) {
        return mx >= frameX && mx < frameX + frameW && my >= frameY && my < frameY + frameH;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button == 0 && inFrame(mx, my)) {
            dragging = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging && button == 0) {
            cx = clamp(cx - dx / dispW(), 0, 1);
            cy = clamp(cy - dy / dispH(), 0, 1);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (!inFrame(mx, my)) return super.mouseScrolled(mx, my, delta);

        double factor = Math.pow(1.1, delta);
        boolean widthOnly = !lockAspect && hasShiftDown();
        boolean heightOnly = !lockAspect && hasControlDown();

        // Zoom around the mouse: the image point under the cursor stays under the cursor.
        double px = mx - (frameX + frameW / 2.0);
        double py = my - (frameY + frameH / 2.0);
        double fx = cx + px / dispW();
        double fy = cy + py / dispH();

        if (!heightOnly) zx = clamp(zx * factor, MIN_ZOOM, MAX_ZOOM);
        if (!widthOnly) zy = clamp(zy * factor, MIN_ZOOM, MAX_ZOOM);
        if (lockAspect) zy = zx;

        cx = clamp(fx - px / dispW(), 0, 1);
        cy = clamp(fy - py / dispH(), 0, 1);
        return true;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
