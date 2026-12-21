package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * /juggernaut: pick who, their name on the bar, bar colour, health, music (every song in the mod
 * plus the music discs), and the icon (none, their face, or an image from a link that you crop
 * in the icon editor). A live preview of the bar sits at the bottom.
 */
public class JuggernautScreen extends Screen {
    static final String[] COLOR_NAMES = {"Red", "Purple", "Orange", "Yellow", "Green", "Aqua", "Blue", "Pink", "White"};
    static final int[] COLORS = {0xE53935, 0x8E24AA, 0xFB8C00, 0xFDD835, 0x43A047, 0x00ACC1, 0x1E88E5, 0xEC407A, 0xEEEEEE};
    private static final String[] ICON_MODES = {"None", "Player's face", "Image"};
    static final ResourceLocation EDIT_TEX = new ResourceLocation(UtilityPack.MODID, "jugg/editing");

    private static JuggernautScreen current;

    private final List<String> players;
    private final List<String> juggernauts;
    private int player;
    private String display = "";
    private int color;
    private double health; // 0 = keep their health
    private int music;
    private boolean loop = true;
    private boolean removeOnDeath = true;
    private int iconMode = 1;
    private String url = "";
    private String status = "";

    // the image being cropped
    boolean hasImage;
    int imgW, imgH;
    double cx = 0.5, cy = 0.5, zoom = 1.0;

    private SoundInstance previewSound;
    private EditBox nameBox, urlBox;

    public static void open(List<String> players, List<String> juggernauts) {
        current = new JuggernautScreen(players, juggernauts);
        Minecraft.getInstance().setScreen(current);
    }

    /** The server answered a "load image" request. */
    public static void imageLoaded(byte[] preview, String error) {
        JuggernautScreen s = current;
        if (s == null) return;
        if (!error.isEmpty() || preview.length == 0) {
            s.status = "Couldn't load: " + (error.isEmpty() ? "unknown error" : error);
            return;
        }
        try {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(preview));
            Minecraft mc = Minecraft.getInstance();
            mc.getTextureManager().release(EDIT_TEX);
            s.imgW = img.getWidth();
            s.imgH = img.getHeight();
            mc.getTextureManager().register(EDIT_TEX, new DynamicTexture(img));
            s.hasImage = true;
            s.cx = s.cy = 0.5;
            s.zoom = Math.max(s.imgW, s.imgH) / (double) Math.min(s.imgW, s.imgH); // fill the square by default
            s.status = "Image loaded. Opening the icon editor...";
            mc.setScreen(new IconCropScreen(s));
        } catch (Exception e) {
            s.status = "That image couldn't be shown.";
        }
    }

    private JuggernautScreen(List<String> players, List<String> juggernauts) {
        super(Component.literal("Juggernaut"));
        this.players = new ArrayList<>(players);
        this.juggernauts = juggernauts;
        if (this.players.isEmpty()) this.players.add("?");
    }

    @Override
    protected void init() {
        int w = 300, x = (width - w) / 2, y = 26;
        // who
        addRenderableWidget(Button.builder(Component.literal("<"), b -> { player = (player + players.size() - 1) % players.size(); rebuildWidgets(); })
                .bounds(x, y, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Target: " + players.get(player)
                        + (juggernauts.contains(players.get(player)) ? " (Juggernaut)" : "")), b -> { })
                .bounds(x + 22, y, w - 44, 20).build()).active = false;
        addRenderableWidget(Button.builder(Component.literal(">"), b -> { player = (player + 1) % players.size(); rebuildWidgets(); })
                .bounds(x + w - 20, y, 20, 20).build());
        y += 24;
        // name on the bar
        nameBox = new EditBox(font, x, y, w, 20, Component.literal("Name on the bar"));
        nameBox.setMaxLength(40);
        nameBox.setHint(Component.literal("Name on the bar (blank = their name)"));
        nameBox.setValue(display);
        nameBox.setResponder(v -> display = v);
        addRenderableWidget(nameBox);
        y += 24;
        // colour + health
        addRenderableWidget(Button.builder(Component.literal("Bar: " + COLOR_NAMES[color]), b -> {
            color = (color + (hasShiftDown() ? COLORS.length - 1 : 1)) % COLORS.length;
            b.setMessage(Component.literal("Bar: " + COLOR_NAMES[color]));
        }).bounds(x, y, 96, 20).build());
        addRenderableWidget(new ValueSlider(x + 100, y, w - 100, 0, 1000, 10, health,
                v -> v <= 0 ? "Health: keep theirs" : "Health: " + (int) v + " (" + (int) (v / 2) + " hearts)", v -> health = v));
        y += 24;
        // music
        addRenderableWidget(Button.builder(Component.literal("<"), b -> { music = (music + JuggMusic.ALL.size() - 1) % JuggMusic.ALL.size(); stopPreview(); rebuildWidgets(); })
                .bounds(x, y, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Music: " + JuggMusic.ALL.get(music).label()), b -> togglePreview())
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Click to preview")))
                .bounds(x + 22, y, w - 44 - 64, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> { music = (music + 1) % JuggMusic.ALL.size(); stopPreview(); rebuildWidgets(); })
                .bounds(x + w - 64 - 20, y, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal(loop ? "Loop: on" : "Loop: off"), b -> {
            loop = !loop;
            b.setMessage(Component.literal(loop ? "Loop: on" : "Loop: off"));
        }).bounds(x + w - 62, y, 62, 20).build());
        y += 24;
        // icon + death rule
        addRenderableWidget(Button.builder(Component.literal("Icon: " + ICON_MODES[iconMode]), b -> { iconMode = (iconMode + 1) % 3; rebuildWidgets(); })
                .bounds(x, y, 148, 20).build());
        addRenderableWidget(Button.builder(Component.literal(removeOnDeath ? "Ends when they die" : "Stays after death"), b -> {
            removeOnDeath = !removeOnDeath;
            b.setMessage(Component.literal(removeOnDeath ? "Ends when they die" : "Stays after death"));
        }).bounds(x + 152, y, 148, 20).build());
        y += 24;
        if (iconMode == 2) {
            urlBox = new EditBox(font, x, y, w - 128, 20, Component.literal("Image link"));
            urlBox.setMaxLength(2000);
            urlBox.setHint(Component.literal("Direct image link (png / jpg)"));
            urlBox.setValue(url);
            urlBox.setResponder(v -> url = v);
            addRenderableWidget(urlBox);
            addRenderableWidget(Button.builder(Component.literal("Load"), b -> {
                if (url.isBlank()) return;
                status = "Downloading...";
                Net.CHANNEL.sendToServer(new Net.JuggLoadImage(url));
            }).bounds(x + w - 124, y, 60, 20).build());
            Button edit = addRenderableWidget(Button.builder(Component.literal("Edit icon"), b -> minecraft.setScreen(new IconCropScreen(this)))
                    .bounds(x + w - 62, y, 62, 20).build());
            edit.active = hasImage;
        }
        y += 28;
        // actions
        addRenderableWidget(Button.builder(Component.literal("Make Juggernaut"), b -> apply()).bounds(x, y, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Remove"), b -> {
            Net.CHANNEL.sendToServer(new Net.JuggClear(players.get(player)));
            onClose();
        }).bounds(x + 124, y, 86, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(x + 214, y, 86, 20).build());
    }

    private void apply() {
        if (iconMode == 2 && !hasImage) {
            status = "Load an image first (or pick another icon).";
            return;
        }
        Net.CHANNEL.sendToServer(new Net.JuggApply(players.get(player), display, COLORS[color], (float) health,
                JuggMusic.ALL.get(music).id(), loop, removeOnDeath, (byte) iconMode, iconMode == 2,
                (float) cx, (float) cy, (float) zoom));
        onClose();
    }

    private void togglePreview() {
        if (previewSound != null) {
            stopPreview();
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(JuggMusic.ALL.get(music).id());
        if (id == null || JuggMusic.ALL.get(music).id().isEmpty()) return;
        previewSound = new SimpleSoundInstance(id, SoundSource.RECORDS, 1.0f, 1.0f, RandomSource.create(), false, 0,
                SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        minecraft.getSoundManager().play(previewSound);
    }

    private void stopPreview() {
        if (previewSound != null) minecraft.getSoundManager().stop(previewSound);
        previewSound = null;
    }

    @Override
    public void onClose() {
        stopPreview();
        current = null;
        super.onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.drawCenteredString(font, "Juggernaut", width / 2, 10, 0xFFE53935);
        super.render(g, mouseX, mouseY, partial);
        if (!status.isEmpty()) g.drawCenteredString(font, status, width / 2, 26 + 24 * 6 + 2, 0xFFAAAAAA);

        // live preview of the bar
        int barW = Math.min(220, width - 90);
        int px = (width - (32 + barW)) / 2, py = height - 46;
        String name = display.isBlank() ? players.get(player) : display;
        String target = players.get(player);
        JuggernautClient.drawBar(g, font, px, py, barW, name, COLORS[color], 0.72f, 0.85f,
                health > 0 ? (float) (health * 0.72) : 14.4f, health > 0 ? (float) health : 20f, (gg, ix, iy, s) -> {
                    if (iconMode == 1) {
                        PlayerInfo info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(target);
                        if (info != null) JuggernautClient.face(gg, info.getProfile().getId(), ix, iy, s);
                    } else if (iconMode == 2 && hasImage) {
                        IconCropScreen.drawCropped(gg, this, ix, iy, s);
                    }
                });
        g.drawCenteredString(font, "Preview", width / 2, py - 12, 0xFF777777);
    }
}
