package com.example.trickshot.client;

import com.example.trickshot.Shot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** The Trickshot menu (V): how your shots curve, fly and home. Changes apply straight away. */
public class ShotScreen extends Screen {
    private Shot.Curve curve;
    private int strength, start, range, power;
    private boolean homing;
    private int bounces;

    public ShotScreen() {
        super(Component.literal("Trickshot"));
        Shot s = Settings.shot;
        curve = s.curve();
        strength = s.strength();
        start = s.start();
        range = s.range();
        power = s.power();
        homing = s.homing();
        bounces = s.bounces();
    }

    @Override
    protected void init() {
        int x = width / 2 - 206, y = height / 2 - 94, w = 200;
        addRenderableWidget(Button.builder(curveLabel(), b -> {
            curve = curve.next();
            b.setMessage(curveLabel());
            apply();
        }).bounds(x, y, w, 20).build());
        y += 24;
        addRenderableWidget(new Slider(x, y, w, 0, Shot.MAX_STRENGTH, strength, v -> "Curve strength: " + v, v -> strength = v));
        y += 24;
        addRenderableWidget(new Slider(x, y, w, 0, Shot.MAX_START, start, v -> v == 0 ? "Curve starts: right away" : "Curve starts after: " + v + " blocks", v -> start = v));
        y += 24;
        addRenderableWidget(new Slider(x, y, w, Shot.MIN_RANGE - 5, Shot.MAX_RANGE, range == 0 ? Shot.MIN_RANGE - 5 : range,
                v -> v < Shot.MIN_RANGE ? "Range: normal arc" : "Range: straight for " + v + " blocks", v -> range = v < Shot.MIN_RANGE ? 0 : v));
        y += 24;
        addRenderableWidget(new Slider(x, y, w, Shot.MIN_POWER, Shot.MAX_POWER, power, v -> "Shot power: " + v + "%", v -> power = v, 10));
        y += 24;
        addRenderableWidget(Button.builder(homingLabel(), b -> {
            homing = !homing;
            b.setMessage(homingLabel());
            apply();
        }).bounds(x, y, w, 20).build());
        y += 24;
        addRenderableWidget(new Slider(x, y, w, 0, Shot.MAX_BOUNCES, bounces,
                v -> v == 0 ? "Ricochet: off" : "Ricochet: " + v + (v == 1 ? " wall" : " walls") + ", then dive", v -> bounces = v));
        y += 28;
        addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
            Settings.shot = Shot.DEFAULT;
            Settings.save();
            TrickshotClient.sendShot();
            minecraft.setScreen(new ShotScreen());
        }).bounds(x, y, 96, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(x + 104, y, 96, 20).build());
    }

    private Component curveLabel() {
        return Component.literal("Curve: " + curve.label);
    }

    private Component homingLabel() {
        return Component.literal("Homing: " + (homing ? "ON" : "off"));
    }

    private void apply() {
        Settings.shot = new Shot(curve, strength, start, range, power, homing, bounces);
        Settings.save();
        TrickshotClient.sendShot();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - 114, 0xFFFFD34A);
        if (!Aim.serverHasMod())
            g.drawCenteredString(font, "This server doesn't have Trickshot: shots stay normal here", width / 2, height / 2 + 96, 0xFFFF7060);
        else if (bounces > 0)
            g.drawCenteredString(font, "Aim at a wall: it bounces off " + bounces + ", then dives for your target until it hits", width / 2, height / 2 + 100, 0xFF60E0FF);
        else if (homing)
            g.drawCenteredString(font, "Homing ignores the curve and range settings", width / 2, height / 2 + 100, 0xFFAAAAAA);
        drawShape(g, width / 2 + 6, height / 2 - 94, 200, 188);
        super.render(g, mx, my, partial);
    }

    /** The flight of a full-power shot fired level into open air, from above and from the side. */
    private void drawShape(GuiGraphics g, int x, int y, int w, int h) {
        Shot shot = new Shot(curve, strength, start, range, power, homing, bounces);
        java.util.List<net.minecraft.world.phys.Vec3> pts = new java.util.ArrayList<>();
        net.minecraft.world.phys.Vec3 pos = net.minecraft.world.phys.Vec3.ZERO;
        net.minecraft.world.phys.Vec3 v = new net.minecraft.world.phys.Vec3(0, 0, 3.0 * power / 100.0);
        net.minecraft.world.phys.Vec3 target = homing ? new net.minecraft.world.phys.Vec3(6, 0, 45) : null;
        Shot.Flight f = new Shot.Flight(shot, v);
        pts.add(pos);
        for (int i = 0; i < 240; i++) {
            net.minecraft.world.phys.Vec3 next = pos.add(v);
            net.minecraft.world.phys.Vec3 moved = next.subtract(pos);
            pos = next;
            pts.add(pos);
            if (target != null && pos.distanceTo(target) < 1) break;
            v = v.scale(0.99);
            if (target == null) v = v.add(0, -0.05, 0);
            v = f.step(v, moved, pos, target);
            if (pos.y < -60 || pos.length() > 200) break;
        }
        // fit both views to the same scale
        double maxD = 10, maxSide = 4, maxUp = 4;
        for (var p : pts) {
            maxD = Math.max(maxD, Math.abs(p.z));
            maxSide = Math.max(maxSide, Math.abs(p.x));
            maxUp = Math.max(maxUp, Math.abs(p.y));
        }
        int half = (h - 6) / 2;
        panel(g, x, y, w, half, "From above");
        panel(g, x, y + half + 6, w, half, "From the side");
        double sTop = Math.min((w - 16) / Math.max(maxD, maxSide * 2), (half - 18) / (maxSide * 2 + 1));
        double sSide = Math.min((w - 16) / maxD, (half - 18) / (maxUp * 2 + 1));
        int ox = x + 8, topMid = y + 12 + (half - 12) / 2, sideMid = y + half + 6 + 12 + (half - 12) / 2;
        int lastPhase = -1;
        for (int i = 0; i < pts.size(); i++) {
            var p = pts.get(i);
            int col = homing ? 0xFFFFD34A : 0xFFFFFFFF;
            // the shooter's right is -x in this frame (facing +z): draw right as down the panel from above
            int ax = ox + (int) (p.z * sTop), ay = topMid + (int) (-p.x * sTop);
            int bx = ox + (int) (p.z * sSide), by = sideMid - (int) (p.y * sSide);
            if (ay > y + 12 && ay < y + half - 1 && ax < x + w - 1) g.fill(ax, ay, ax + 2, ay + 2, col);
            if (by > y + half + 18 && by < y + h - 1 && bx < x + w - 1) g.fill(bx, by, bx + 2, by + 2, col);
        }
        if (target != null) {
            int tx = ox + (int) (target.z * sTop), ty = topMid + (int) (-target.x * sTop);
            g.fill(tx - 3, ty - 3, tx + 3, ty + 3, 0xFFFF5050);
        }
        g.fill(ox - 2, topMid - 2, ox + 2, topMid + 2, 0xFF60C0FF);
        g.fill(ox - 2, sideMid - 2, ox + 2, sideMid + 2, 0xFF60C0FF);
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h, String label) {
        g.fill(x, y, x + w, y + h, 0x90000000);
        g.fill(x, y, x + w, y + 1, 0x60FFFFFF);
        g.drawString(font, label, x + 4, y + 3, 0xFFAAAAAA, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** A whole-number slider. */
    private final class Slider extends AbstractSliderButton {
        private final int min, max, step;
        private final IntFunction<String> text;
        private final IntConsumer set;

        Slider(int x, int y, int w, int min, int max, int value, IntFunction<String> text, IntConsumer set) {
            this(x, y, w, min, max, value, text, set, 1);
        }

        Slider(int x, int y, int w, int min, int max, int value, IntFunction<String> text, IntConsumer set, int step) {
            super(x, y, w, 20, Component.empty(), (value - min) / (double) (max - min));
            this.min = min;
            this.max = max;
            this.step = step;
            this.text = text;
            this.set = set;
            updateMessage();
        }

        private int value() {
            int v = min + (int) Math.round(this.value * (max - min));
            return Mth.clamp(Math.round(v / (float) step) * step, min, max);
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(text.apply(value())));
        }

        @Override
        protected void applyValue() {
            set.accept(value());
            apply();
        }
    }
}
