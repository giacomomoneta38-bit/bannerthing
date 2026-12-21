package com.example.utilitypack.client;

import com.example.utilitypack.block.AmbienceBlockEntity;
import com.example.utilitypack.core.Songs;
import com.example.utilitypack.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Ambience Block setup: song, radius (1-100 blocks), volume. */
public class AmbienceScreen extends Screen {
    private final BlockPos pos;
    private int song;
    private int radius;
    private float volume;
    private SoundInstance preview;

    public static void open(AmbienceBlockEntity be) {
        Minecraft.getInstance().setScreen(new AmbienceScreen(be));
    }

    private AmbienceScreen(AmbienceBlockEntity be) {
        super(Component.literal("Ambience Block"));
        this.pos = be.getBlockPos();
        this.song = Songs.indexOf(be.song());
        this.radius = be.radius();
        this.volume = be.volume();
    }

    @Override
    protected void init() {
        int w = 260, x = (width - w) / 2, y = height / 2 - 50;
        addRenderableWidget(Button.builder(Component.literal("<"), b -> { song = (song + Songs.ALL.size() - 1) % Songs.ALL.size(); stopPreview(); rebuildWidgets(); })
                .bounds(x, y, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Song: " + Songs.ALL.get(song).label()), b -> togglePreview())
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Click to preview")))
                .bounds(x + 22, y, w - 44, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> { song = (song + 1) % Songs.ALL.size(); stopPreview(); rebuildWidgets(); })
                .bounds(x + w - 20, y, 20, 20).build());
        addRenderableWidget(new ValueSlider(x, y + 24, w, 1, AmbienceBlockEntity.MAX_RADIUS, 1, radius,
                v -> "Radius: " + (int) v + " blocks", v -> radius = (int) v));
        addRenderableWidget(new ValueSlider(x, y + 48, w, 0, 100, 5, volume * 100,
                v -> "Volume: " + (int) v + "%", v -> volume = (float) (v / 100)));
        addRenderableWidget(Button.builder(Component.literal("Save"), b -> {
            Net.CHANNEL.sendToServer(new Net.AmbienceSet(pos, Songs.ALL.get(song).id(), radius, volume));
            onClose();
        }).bounds(x, y + 80, w / 2 - 2, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose()).bounds(x + w / 2 + 2, y + 80, w / 2 - 2, 20).build());
    }

    private void togglePreview() {
        if (preview != null) {
            stopPreview();
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(Songs.ALL.get(song).id());
        if (id == null || Songs.ALL.get(song).id().isEmpty()) return;
        preview = new SimpleSoundInstance(id, SoundSource.RECORDS, Math.max(0.05f, volume), 1.0f, RandomSource.create(), false, 0,
                SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        minecraft.getSoundManager().play(preview);
    }

    private void stopPreview() {
        if (preview != null) minecraft.getSoundManager().stop(preview);
        preview = null;
    }

    @Override
    public void onClose() {
        stopPreview();
        super.onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, "Ambience Block", width / 2, height / 2 - 72, 0xFF6EFFE6);
        g.drawCenteredString(font, "Plays for everyone within the radius", width / 2, height / 2 - 62, 0xFF888888);
        super.render(g, mouseX, mouseY, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
