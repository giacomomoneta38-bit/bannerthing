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

    public ShotScreen() {
        super(Component.literal("Trickshot"));
        Shot s = Settings.shot;
        curve = s.curve();
        strength = s.strength();
        start = s.start();
        range = s.range();
        power = s.power();
        homing = s.homing();
    }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 - 82, w = 200;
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
        y += 30;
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
        Settings.shot = new Shot(curve, strength, start, range, power, homing);
        Settings.save();
        TrickshotClient.sendShot();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - 100, 0xFFFFD34A);
        if (!Aim.serverHasMod())
            g.drawCenteredString(font, "This server doesn't have Trickshot: shots stay normal here", width / 2, height / 2 + 96, 0xFFFF7060);
        else if (homing)
            g.drawCenteredString(font, "Homing ignores the curve and range settings", width / 2, height / 2 + 96, 0xFFAAAAAA);
        super.render(g, mx, my, partial);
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
