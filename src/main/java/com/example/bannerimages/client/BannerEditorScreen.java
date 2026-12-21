package com.example.bannerimages.client;

import com.example.bannerimages.BannerImages;
import com.example.bannerimages.image.ImageTransform;
import com.example.bannerimages.net.ApplyEditPacket;
import com.example.bannerimages.net.BannerNetwork;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;

/**
 * The image editor. Left panel: presets, size and position. Middle: the picture, with the part that
 * will be cut off shown dimmed. Right panel: rotate/flip, background colour and view options.
 * Everything is sent to the server as plain numbers (centre, size relative to "fit", rotation, flips,
 * background colour) and applied to the full-size original there.
 */
@OnlyIn(Dist.CLIENT)
public class BannerEditorScreen extends Screen {
    private static final double MIN_ZOOM = 0.05;
    private static final double MAX_ZOOM = 16.0;
    private static final int[] SWATCHES = {
            0xFFFFFF, 0xC8C8C8, 0x707070, 0x202020, 0x000000,
            0xC83232, 0xE8962E, 0xE6D23C, 0x3CA03C, 0x3C5AC8};

    private static final int GOLD = 0xFFFFD27F;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int PANEL_BG = 0xC0101010;
    private static final int PANEL_BORDER = 0xFF444444;

    private record Label(String text, int x, int y) {}

    /** Bed picture sizes (kept in step with ProductRequest). */
    private static final class ProductRequestSizes {
        static final int W = com.example.bannerimages.ProductRequest.BED_W;
        static final int BLANKET = com.example.bannerimages.ProductRequest.BLANKET_H;
        static final int WHOLE = com.example.bannerimages.ProductRequest.WHOLE_H;
    }

    private final String sessionId;
    private final String title;
    private final ResourceLocation texture;
    private final int[] basePixels;
    private final int baseW;
    private final int baseH;
    private int targetW;
    private int targetH;

    // Beds: does the picture cover the pillow, and is it fitted to the blanket only?
    private final boolean bed;
    private boolean pillow;
    private boolean lockBlanket;
    // The whole picture on screen (for most things the same as the fit frame below).
    private int canvasX;
    private int canvasY;
    private int canvasW;
    private int canvasH;
    private Button pillowButton;
    private Button blanketButton;

    // Size of the picture as currently shown (after rotation).
    private int texW;
    private int texH;

    // What will be sent to the server.
    private double cx = 0.5;
    private double cy = 0.5;
    private double zx = 1.0;
    private double zy = 1.0;
    private boolean lockAspect = true;
    private int rot;
    private boolean flipX;
    private boolean flipY;
    private int bg = 0xFFFFFF;

    // View-only options.
    private boolean showGrid;
    private boolean dimOutside = true;

    // Layout (recomputed in init).
    private int panelW;
    private int leftX;
    private int rightX;
    private int viewX0;
    private int viewY0;
    private int viewX1;
    private int viewY1;
    private int frameX;
    private int frameY;
    private int frameW;
    private int frameH;
    private int leftBottom;
    private int rightBottom;
    private int slidersTop;
    private int swatchX;
    private int swatchY;
    private int swatchSize;
    private int swatchGap;
    private final List<Label> labels = new ArrayList<>();

    private ValueSlider zoomSlider;
    private ValueSlider widthSlider;
    private ValueSlider heightSlider;
    private ValueSlider xSlider;
    private ValueSlider ySlider;
    private Button lockButton;
    private Button gridButton;
    private Button outsideButton;

    private boolean dragging;
    private boolean submitted;

    public BannerEditorScreen(String sessionId, byte[] preview, int targetW, int targetH, String title)
            throws IOException {
        this(sessionId, preview, targetW, targetH, title, false, false, false);
    }

    public BannerEditorScreen(String sessionId, byte[] preview, int targetW, int targetH, String title,
                              boolean bed, boolean pillow, boolean lock) throws IOException {
        super(Component.literal(title));
        this.sessionId = sessionId;
        this.title = title;
        this.targetW = Math.max(1, targetW);
        this.targetH = Math.max(1, targetH);
        this.bed = bed;
        this.pillow = pillow;
        this.lockBlanket = pillow && lock;
        if (bed) bedSize();

        int w;
        int h;
        int[] pixels;
        try (NativeImage image = NativeImage.read(new ByteArrayInputStream(preview))) {
            w = image.getWidth();
            h = image.getHeight();
            pixels = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    pixels[y * w + x] = image.getPixelRGBA(x, y);
                }
            }
        }
        this.baseW = w;
        this.baseH = h;
        this.basePixels = pixels;
        this.texture = new ResourceLocation(BannerImages.MODID, "editor/" + sessionId.toLowerCase());
        rebuildTexture();
    }

    // ------------------------------------------------------------------ texture

    /** Applies the current rotation/flips to the preview and uploads it. */
    private void rebuildTexture() {
        ImageTransform.Result r = ImageTransform.apply(basePixels, baseW, baseH, rot, flipX, flipY);
        NativeImage out = new NativeImage(NativeImage.Format.RGBA, r.w(), r.h(), false);
        for (int y = 0; y < r.h(); y++) {
            for (int x = 0; x < r.w(); x++) {
                out.setPixelRGBA(x, y, r.pixels()[y * r.w() + x]);
            }
        }
        DynamicTexture dynamic = new DynamicTexture(out);
        dynamic.setFilter(true, false);
        Minecraft.getInstance().getTextureManager().register(texture, dynamic); // replaces and frees the old one
        texW = r.w();
        texH = r.h();
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        labels.clear();
        final int pad = 4;
        panelW = Mth.clamp(width / 5, 112, 150);
        int inner = panelW - pad * 2;
        leftX = 6;
        rightX = width - 6 - panelW;
        viewX0 = leftX + panelW + 6;
        viewX1 = rightX - 6;
        viewY0 = 30;
        viewY1 = Math.max(viewY0 + 60, height - 54);

        // The canvas has the same shape as the finished picture. For a bed with the pillow uncovered,
        // leave room above it to draw the pillow.
        int maxW = Math.max(40, viewX1 - viewX0 - 16);
        int maxH = Math.max(40, viewY1 - viewY0 - 16);
        int shownH = bed && !pillow ? targetH * ProductRequestSizes.WHOLE / ProductRequestSizes.BLANKET : targetH;
        double scale = Math.min((double) maxW / targetW, (double) maxH / shownH);
        canvasW = Math.max(20, (int) Math.round(targetW * scale));
        canvasH = Math.max(20, (int) Math.round(targetH * scale));
        canvasX = viewX0 + (viewX1 - viewX0 - canvasW) / 2;
        int shownPx = (int) Math.round(shownH * scale);
        canvasY = viewY0 + (viewY1 - viewY0 - shownPx) / 2 + (shownPx - canvasH);
        // The fit frame: what fit / fill / stretch and the sliders are measured against.
        frameX = canvasX;
        frameW = canvasW;
        if (bed && pillow && lockBlanket) {
            frameH = (int) Math.round(canvasH * (double) ProductRequestSizes.BLANKET / ProductRequestSizes.WHOLE);
            frameY = canvasY + canvasH - frameH;
        } else {
            frameH = canvasH;
            frameY = canvasY;
        }

        // ---- left panel: presets, size, position
        int x = leftX + pad;
        int y = viewY0 + pad;
        labels.add(new Label("PRESETS", x, y));
        y += 11;
        int bw = (inner - 4) / 3;
        button("Fit", x, y, bw, this::presetFit,
                "Show the whole image. Any spare space is filled with the background colour.");
        button("Fill", x + bw + 2, y, bw, this::presetFill,
                "Cover the whole frame. The edges of the image get cut off.");
        button("Stretch", x + 2 * (bw + 2), y, bw, this::presetStretch,
                "Squash the image to exactly fit the frame. This distorts it.");
        y += 22;

        labels.add(new Label("SIZE & POSITION", x, y));
        y += 11;
        lockButton = button(lockLabel(), x, y, inner, this::toggleLock,
                "ON: width and height change together, so the image keeps its shape.\n"
                        + "OFF: set width and height separately (stretches the image).");
        y += 22;
        slidersTop = y;

        zoomSlider = slider(x, inner, "Zoom", zoomToT(zx), () -> pct(zx),
                t -> { zx = tToZoom(t); zy = zx; },
                "Make the image bigger or smaller. You can also scroll the mouse wheel.");
        widthSlider = slider(x, inner, "Width", zoomToT(zx), () -> pct(zx),
                t -> zx = tToZoom(t), "Image width, relative to fitting it in the frame.");
        heightSlider = slider(x, inner, "Height", zoomToT(zy), () -> pct(zy),
                t -> zy = tToZoom(t), "Image height, relative to fitting it in the frame.");
        xSlider = slider(x, inner, "Left/Right", cx, () -> Math.round(cx * 100) + "%",
                t -> cx = t, "Slide the image sideways. You can also drag it with the mouse.");
        ySlider = slider(x, inner, "Up/Down", cy, () -> Math.round(cy * 100) + "%",
                t -> cy = t, "Slide the image up or down. You can also drag it with the mouse.");
        layoutSliders();

        // ---- right panel: rotate/flip, background, view
        x = rightX + pad;
        y = viewY0 + pad;
        labels.add(new Label("ROTATE & FLIP", x, y));
        y += 11;
        int hw = (inner - 2) / 2;
        button("Rotate L", x, y, hw, () -> rotate(-1), "Turn the image 90 degrees anticlockwise.");
        button("Rotate R", x + hw + 2, y, hw, () -> rotate(1), "Turn the image 90 degrees clockwise.");
        y += 20;
        button("Flip X", x, y, hw, () -> flip(true), "Mirror the image left to right.");
        button("Flip Y", x + hw + 2, y, hw, () -> flip(false), "Mirror the image top to bottom.");
        y += 24;

        labels.add(new Label("BACKGROUND", x, y));
        y += 11;
        swatchGap = 3;
        swatchSize = Math.max(8, (inner - 4 * swatchGap) / 5);
        swatchX = x;
        swatchY = y;
        y += 2 * (swatchSize + swatchGap) + 3;

        labels.add(new Label("VIEW", x, y));
        y += 11;
        gridButton = button(gridLabel(), x, y, inner, this::toggleGrid,
                "Show thirds lines and a centre cross, to help line things up. (shortcut: G)");
        y += 20;
        outsideButton = button(outsideLabel(), x, y, inner, this::toggleOutside,
                "Dim: show the part that will be cut off, darkened.\nHide: show only what will be kept.");
        y += 22;
        button("Reset all", x, y, inner, this::resetAll,
                "Undo every change: size, position, rotation, flips and background. (shortcut: R)");
        y += 22;
        if (bed) {
            labels.add(new Label("BED", x, y));
            y += 11;
            pillowButton = button(pillowLabel(), x, y, inner, this::togglePillow,
                    "Covered: the picture runs over the pillow too.\nUncovered: the pillow stays a plain pillow.");
            y += 20;
            blanketButton = button(blanketLabel(), x, y, inner, this::toggleBlanket,
                    "Blanket: Fit / Fill / Stretch and the sliders work on the blanket only, and anything\n"
                            + "past its top edge spills onto the pillow.\nWhole bed: they work on the whole bed top.");
            blanketButton.active = pillow;
            y += 22;
        }
        rightBottom = y + pad - 2;

        // ---- bottom buttons
        int by = height - 24;
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                .bounds(width / 2 - 90, by, 84, 20)
                .tooltip(Tooltip.create(Component.literal("Close without making anything. (Esc)")))
                .build());
        addRenderableWidget(Button.builder(Component.literal("Create"), b -> done())
                .bounds(width / 2 + 6, by, 84, 20)
                .tooltip(Tooltip.create(Component.literal("Make it with what you see in the frame. (Enter)")))
                .build());
    }

    private Button button(String label, int x, int y, int w, Runnable action, String tip) {
        return button(Component.literal(label), x, y, w, action, tip);
    }

    private Button button(Component label, int x, int y, int w, Runnable action, String tip) {
        return addRenderableWidget(Button.builder(label, b -> action.run())
                .bounds(x, y, w, 18)
                .tooltip(Tooltip.create(Component.literal(tip)))
                .build());
    }

    private ValueSlider slider(int x, int w, String label, double initial, Supplier<String> text,
                               DoubleConsumer onChange, String tip) {
        ValueSlider s = new ValueSlider(x, slidersTop, w, 18, label, Mth.clamp(initial, 0, 1), text, t -> {
            onChange.accept(t);
            syncSliders();
        });
        s.setTooltip(Tooltip.create(Component.literal(tip)));
        return addRenderableWidget(s);
    }

    /** Shows Zoom when the shape is locked, Width + Height when it isn't, and stacks them neatly. */
    private void layoutSliders() {
        int x = leftX + 4;
        int y = slidersTop;
        zoomSlider.visible = lockAspect;
        widthSlider.visible = !lockAspect;
        heightSlider.visible = !lockAspect;
        int slots = 0;
        for (ValueSlider s : new ValueSlider[]{zoomSlider, widthSlider, heightSlider, xSlider, ySlider}) {
            if (!s.visible) continue;
            s.setX(x);
            s.setY(y + slots * 20);
            slots++;
        }
        leftBottom = slidersTop + slots * 20 + 2;
        syncSliders();
    }

    private void syncSliders() {
        zoomSlider.setNormalized(zoomToT(zx));
        widthSlider.setNormalized(zoomToT(zx));
        heightSlider.setNormalized(zoomToT(zy));
        xSlider.setNormalized(cx);
        ySlider.setNormalized(cy);
    }

    // ------------------------------------------------------------------ model helpers

    private static double zoomToT(double z) {
        return (Math.log(Mth.clamp(z, MIN_ZOOM, MAX_ZOOM)) - Math.log(MIN_ZOOM))
                / (Math.log(MAX_ZOOM) - Math.log(MIN_ZOOM));
    }

    private static double tToZoom(double t) {
        return Math.exp(Math.log(MIN_ZOOM) + t * (Math.log(MAX_ZOOM) - Math.log(MIN_ZOOM)));
    }

    private static String pct(double z) {
        return Math.round(z * 100) + "%";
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

    private Component lockLabel() {
        return Component.literal("Lock shape: " + (lockAspect ? "ON" : "OFF"));
    }

    private Component gridLabel() {
        return Component.literal("Grid: " + (showGrid ? "ON" : "OFF"));
    }

    private Component outsideLabel() {
        return Component.literal("Outside: " + (dimOutside ? "Dim" : "Hide"));
    }

    // ------------------------------------------------------------------ actions

    private void presetFit() {
        cx = 0.5;
        cy = 0.5;
        zx = 1.0;
        zy = 1.0;
        syncSliders();
    }

    private void presetFill() {
        double z = Math.max((double) frameW / texW, (double) frameH / texH) / fit();
        cx = 0.5;
        cy = 0.5;
        zx = z;
        zy = z;
        if (!lockAspect) {
            lockAspect = true;
            lockButton.setMessage(lockLabel());
            layoutSliders();
        }
        syncSliders();
    }

    private void presetStretch() {
        cx = 0.5;
        cy = 0.5;
        zx = frameW / (texW * fit());
        zy = frameH / (texH * fit());
        if (lockAspect) {
            lockAspect = false;
            lockButton.setMessage(lockLabel());
            layoutSliders();
        }
        syncSliders();
    }

    private void toggleLock() {
        lockAspect = !lockAspect;
        if (lockAspect) zy = zx;
        lockButton.setMessage(lockLabel());
        layoutSliders();
    }

    /** Rotating what you see by 90 degrees = one more turn with the two flips swapped (checked in tests). */
    private void rotate(int direction) {
        rot = (rot + direction) & 3;
        boolean swap = flipX;
        flipX = flipY;
        flipY = swap;
        rebuildTexture();
        presetFit();
    }

    private void flip(boolean horizontal) {
        if (horizontal) {
            flipX = !flipX;
            cx = 1.0 - cx;
        } else {
            flipY = !flipY;
            cy = 1.0 - cy;
        }
        rebuildTexture();
        syncSliders();
    }

    private void toggleGrid() {
        showGrid = !showGrid;
        gridButton.setMessage(gridLabel());
    }

    private void toggleOutside() {
        dimOutside = !dimOutside;
        outsideButton.setMessage(outsideLabel());
    }

    private void resetAll() {
        rot = 0;
        flipX = false;
        flipY = false;
        bg = 0xFFFFFF;
        lockAspect = true;
        lockButton.setMessage(lockLabel());
        rebuildTexture();
        layoutSliders();
        presetFit();
    }

    private void zoomBy(double factor) {
        zx = Mth.clamp(zx * factor, MIN_ZOOM, MAX_ZOOM);
        zy = lockAspect ? zx : Mth.clamp(zy * factor, MIN_ZOOM, MAX_ZOOM);
        syncSliders();
    }

    // ------------------------------------------------------------------ beds

    private void bedSize() {
        targetW = ProductRequestSizes.W;
        targetH = pillow ? ProductRequestSizes.WHOLE : ProductRequestSizes.BLANKET;
    }

    private Component pillowLabel() {
        return Component.literal("Pillow: " + (pillow ? "Covered" : "Uncovered"));
    }

    private Component blanketLabel() {
        return Component.literal("Fit to: " + (pillow && lockBlanket ? "Blanket" : "Whole bed"));
    }

    private void togglePillow() {
        pillow = !pillow;
        if (!pillow) lockBlanket = false;
        bedSize();
        rebuildWidgets();
    }

    private void toggleBlanket() {
        if (!pillow) return;
        lockBlanket = !lockBlanket;
        rebuildWidgets();
    }

    private void done() {
        submitted = true;
        BannerNetwork.CHANNEL.sendToServer(new ApplyEditPacket(sessionId, true,
                (float) cx, (float) cy, (float) zx, (float) zy, rot, flipX, flipY, bg, pillow, pillow && lockBlanket));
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

    // ------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);

        g.drawCenteredString(font, Component.literal(title + " editor").withStyle(ChatFormatting.BOLD),
                width / 2, 6, WHITE);
        g.drawCenteredString(font, "Drag to move  |  Scroll to zoom  |  Arrow keys nudge  |  Enter to create",
                width / 2, 18, GRAY);

        panel(g, leftX, viewY0, panelW, leftBottom - viewY0);
        panel(g, rightX, viewY0, panelW, rightBottom - viewY0);
        for (Label l : labels) {
            g.drawString(font, l.text(), l.x(), l.y(), GOLD, false);
        }

        drawPicture(g);
        drawSwatches(g, mouseX, mouseY);

        String info = "Zoom " + (lockAspect ? pct(zx) : pct(zx) + " x " + pct(zy))
                + "   |   Final picture " + targetW + " x " + targetH + " px"
                + (bed ? (pillow ? (lockBlanket ? "  |  Fitted to the blanket" : "  |  Covers the pillow") : "  |  Blanket only") : "");
        g.drawCenteredString(font, info, (viewX0 + viewX1) / 2, viewY1 + 6, GRAY);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL_BG);
        outline(g, x, y, w, h, PANEL_BORDER);
    }

    private static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private void drawPicture(GuiGraphics g) {
        g.fill(viewX0, viewY0, viewX1, viewY1, 0xFF161616);

        double dw = dispW();
        double dh = dispH();
        int ix = (int) Math.round(frameX + frameW / 2.0 - cx * dw);
        int iy = (int) Math.round(frameY + frameH / 2.0 - cy * dh);
        int iw = (int) Math.round(dw);
        int ih = (int) Math.round(dh);

        if (dimOutside) {
            // The whole image, darkened: shows what is being cut off.
            g.enableScissor(viewX0, viewY0, viewX1, viewY1);
            g.blit(texture, ix, iy, iw, ih, 0, 0, texW, texH, texW, texH);
            g.fill(viewX0, viewY0, viewX1, viewY1, 0xB4000000);
            g.disableScissor();
        }

        // The part that will be kept, at full brightness, on the chosen background.
        g.fill(canvasX, canvasY, canvasX + canvasW, canvasY + canvasH, 0xFF000000 | bg);
        g.enableScissor(canvasX, canvasY, canvasX + canvasW, canvasY + canvasH);
        g.blit(texture, ix, iy, iw, ih, 0, 0, texW, texH, texW, texH);
        g.disableScissor();

        if (bed) drawBedGuides(g);

        if (showGrid) {
            int line = 0x99FFFFFF;
            for (int i = 1; i <= 2; i++) {
                g.fill(frameX + frameW * i / 3, frameY, frameX + frameW * i / 3 + 1, frameY + frameH, line);
                g.fill(frameX, frameY + frameH * i / 3, frameX + frameW, frameY + frameH * i / 3 + 1, line);
            }
            int cxp = frameX + frameW / 2;
            int cyp = frameY + frameH / 2;
            g.fill(cxp - 4, cyp, cxp + 5, cyp + 1, 0xFFFFD27F);
            g.fill(cxp, cyp - 4, cxp + 1, cyp + 5, 0xFFFFD27F);
        }

        outline(g, canvasX - 1, canvasY - 1, canvasW + 2, canvasH + 2, WHITE);
        outline(g, viewX0, viewY0, viewX1 - viewX0, viewY1 - viewY0, PANEL_BORDER);
    }

    /** Shows where the pillow is: drawn plain above the picture, or marked on it when covered. */
    private void drawBedGuides(GuiGraphics g) {
        int pillowH = (int) Math.round(canvasW * 6.0 / 16.0); // the pillow is 6 px of the 16 px wide bed
        if (!pillow) {
            int py = canvasY - pillowH - 2;
            g.fill(canvasX, py, canvasX + canvasW, py + pillowH, 0xFFE8E8E8);
            int ins = canvasW * 3 / 16;
            g.fill(canvasX + ins, py + 2, canvasX + canvasW - ins, py + pillowH - 2, 0xFFFFFFFF);
            outline(g, canvasX, py, canvasW, pillowH, 0xFF9A9A9A);
            g.drawCenteredString(font, "pillow", canvasX + canvasW / 2, py + pillowH / 2 - 4, 0xFF707070);
        } else {
            int line = canvasY + pillowH;
            for (int x = canvasX; x < canvasX + canvasW; x += 6) {
                g.fill(x, line, Math.min(x + 3, canvasX + canvasW), line + 1, lockBlanket ? 0xFFFFD27F : 0x99FFFFFF);
            }
            g.drawString(font, "pillow", canvasX + 3, canvasY + 3, 0xCCFFFFFF, true);
            if (lockBlanket) outline(g, frameX, frameY, frameW, frameH, 0xFFFFD27F);
        }
    }

    private void drawSwatches(GuiGraphics g, int mouseX, int mouseY) {
        for (int i = 0; i < SWATCHES.length; i++) {
            int sx = swatchX + (i % 5) * (swatchSize + swatchGap);
            int sy = swatchY + (i / 5) * (swatchSize + swatchGap);
            boolean selected = SWATCHES[i] == bg;
            boolean hover = mouseX >= sx && mouseX < sx + swatchSize && mouseY >= sy && mouseY < sy + swatchSize;
            outline(g, sx - 1, sy - 1, swatchSize + 2, swatchSize + 2, selected ? WHITE : hover ? GRAY : 0xFF000000);
            g.fill(sx, sy, sx + swatchSize, sy + swatchSize, 0xFF000000 | SWATCHES[i]);
        }
    }

    // ------------------------------------------------------------------ input

    private boolean inView(double mx, double my) {
        return mx >= viewX0 && mx < viewX1 && my >= viewY0 && my < viewY1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button != 0) return false;

        for (int i = 0; i < SWATCHES.length; i++) {
            int sx = swatchX + (i % 5) * (swatchSize + swatchGap);
            int sy = swatchY + (i / 5) * (swatchSize + swatchGap);
            if (mx >= sx && mx < sx + swatchSize && my >= sy && my < sy + swatchSize) {
                bg = SWATCHES[i];
                return true;
            }
        }
        if (inView(mx, my)) {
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
            cx = Mth.clamp(cx - dx / dispW(), 0, 1);
            cy = Mth.clamp(cy - dy / dispH(), 0, 1);
            syncSliders();
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (!inView(mx, my)) return super.mouseScrolled(mx, my, delta);

        double factor = Math.pow(1.1, delta);
        boolean widthOnly = !lockAspect && hasShiftDown();
        boolean heightOnly = !lockAspect && hasControlDown();

        // Zoom around the mouse: the image point under the cursor stays under the cursor.
        double px = mx - (frameX + frameW / 2.0);
        double py = my - (frameY + frameH / 2.0);
        double fx = cx + px / dispW();
        double fy = cy + py / dispH();

        if (!heightOnly) zx = Mth.clamp(zx * factor, MIN_ZOOM, MAX_ZOOM);
        if (!widthOnly) zy = Mth.clamp(zy * factor, MIN_ZOOM, MAX_ZOOM);
        if (lockAspect) zy = zx;

        cx = Mth.clamp(fx - px / dispW(), 0, 1);
        cy = Mth.clamp(fy - py / dispH(), 0, 1);
        syncSliders();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        double step = hasShiftDown() ? 0.05 : 0.005;
        switch (key) {
            case GLFW.GLFW_KEY_LEFT:
                cx = Mth.clamp(cx + step, 0, 1); // the image moves left, so we look further right
                syncSliders();
                return true;
            case GLFW.GLFW_KEY_RIGHT:
                cx = Mth.clamp(cx - step, 0, 1);
                syncSliders();
                return true;
            case GLFW.GLFW_KEY_UP:
                cy = Mth.clamp(cy + step, 0, 1);
                syncSliders();
                return true;
            case GLFW.GLFW_KEY_DOWN:
                cy = Mth.clamp(cy - step, 0, 1);
                syncSliders();
                return true;
            case GLFW.GLFW_KEY_EQUAL:
            case GLFW.GLFW_KEY_KP_ADD:
                zoomBy(1.05);
                return true;
            case GLFW.GLFW_KEY_MINUS:
            case GLFW.GLFW_KEY_KP_SUBTRACT:
                zoomBy(1 / 1.05);
                return true;
            case GLFW.GLFW_KEY_G:
                toggleGrid();
                return true;
            case GLFW.GLFW_KEY_R:
                resetAll();
                return true;
            case GLFW.GLFW_KEY_ENTER:
            case GLFW.GLFW_KEY_KP_ENTER:
                if (getFocused() == null) {
                    done();
                    return true;
                }
                break;
            default:
                break;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    // ------------------------------------------------------------------ slider widget

    /** A slider whose label and value text come from the editor's state, and which can be moved from code. */
    private static final class ValueSlider extends AbstractSliderButton {
        private final String label;
        private final Supplier<String> text;
        private final DoubleConsumer onChange;

        ValueSlider(int x, int y, int w, int h, String label, double initial,
                    Supplier<String> text, DoubleConsumer onChange) {
            super(x, y, w, h, Component.empty(), initial);
            this.label = label;
            this.text = text;
            this.onChange = onChange;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            if (text == null) return; // called from the super constructor on some versions
            setMessage(Component.literal(label + ": " + text.get()));
        }

        @Override
        protected void applyValue() {
            onChange.accept(this.value);
        }

        void setNormalized(double v) {
            this.value = Mth.clamp(v, 0, 1);
            updateMessage();
        }
    }
}
