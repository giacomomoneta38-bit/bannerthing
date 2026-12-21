package com.example.utilitypack.client;

import com.example.utilitypack.module.Bully;
import com.example.utilitypack.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;

/**
 * /bully gui: move the red Bully eye glow to line up with your skin's eyes.
 * Changes apply live and the eyes glow while you edit; press F5 first to see yourself.
 */
public class EyeEditorScreen extends Screen {
    private float spacing, eyeHeight, depth;
    private int sendDelay = -1;

    public static void open(float spacing, float height, float depth) {
        Minecraft.getInstance().setScreen(new EyeEditorScreen(spacing, height, depth));
    }

    private EyeEditorScreen(float spacing, float height, float depth) {
        super(Component.literal("Bully Eyes"));
        this.spacing = spacing;
        this.eyeHeight = height;
        this.depth = depth;
    }

    @Override
    protected void init() {
        int x = 12, w = 160, y = 40;
        addRenderableWidget(new Slider(x, y, w, "Eye spacing", 0, 0.6, spacing, v -> spacing = (float) v));
        addRenderableWidget(new Slider(x, y + 26, w, "Eye height", -0.4, 0.4, eyeHeight, v -> eyeHeight = (float) v));
        addRenderableWidget(new Slider(x, y + 52, w, "Forward", -0.2, 0.6, depth, v -> depth = (float) v));
        addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
            spacing = Bully.DEF_SPACING;
            eyeHeight = Bully.DEF_HEIGHT;
            depth = Bully.DEF_DEPTH;
            send();
            rebuildWidgets();
        }).bounds(x, y + 86, 76, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(x + 84, y + 86, 76, 20).build());
    }

    private void changed() {
        sendDelay = 3; // don't flood the server while dragging
    }

    private void send() {
        Net.CHANNEL.sendToServer(new Net.EyeConfig(spacing, eyeHeight, depth));
    }

    @Override
    public void tick() {
        if (sendDelay > 0 && --sendDelay == 0) send();
    }

    @Override
    public void onClose() {
        send();
        super.onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // no dark background: you need to see your character
        g.fill(6, 8, 178, 154, 0x99000000);
        g.drawString(font, "Bully eyes", 12, 16, 0xFF5050);
        g.drawString(font, "Press F5 first to see them glow", 12, 27, 0xAAAAAA);
        super.render(g, mouseX, mouseY, partial);
        if (minecraft != null && minecraft.player != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, width - 70, height - 30, 70,
                    width - 70 - mouseX, height - 30 - 110 - mouseY, minecraft.player);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private class Slider extends AbstractSliderButton {
        private final String label;
        private final double min, max;
        private final DoubleConsumer set;

        Slider(int x, int y, int w, String label, double min, double max, double value, DoubleConsumer set) {
            super(x, y, w, 20, Component.empty(), (value - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.set = set;
            updateMessage();
        }

        private double real() {
            return min + (max - min) * value;
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(label + ": " + String.format("%.2f", real())));
        }

        @Override
        protected void applyValue() {
            set.accept(real());
            changed();
        }
    }
}
