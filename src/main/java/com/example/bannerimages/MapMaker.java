package com.example.bannerimages;

import com.example.bannerimages.image.MapQuantizer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Turns pictures into real, locked filled maps (so they work on vanilla clients too). */
public final class MapMaker {
    private static int[] paletteRgb;
    private static byte[] paletteIds;

    private MapMaker() {}

    private static synchronized void initPalette() {
        if (paletteRgb != null) return;
        List<Integer> rgb = new ArrayList<>();
        List<Byte> ids = new ArrayList<>();
        for (int id = 1; id < 64; id++) {
            MapColor color = MapColor.byId(id);
            if (color == null || color == MapColor.NONE || color.id != id) continue; // unused slot
            for (MapColor.Brightness brightness : MapColor.Brightness.values()) {
                int m = switch (brightness) {
                    case LOWEST -> 135;
                    case LOW -> 180;
                    case NORMAL -> 220;
                    case HIGH -> 255;
                };
                int r = ((color.col >> 16) & 255) * m / 255;
                int g = ((color.col >> 8) & 255) * m / 255;
                int b = (color.col & 255) * m / 255;
                rgb.add((r << 16) | (g << 8) | b);
                ids.add(color.getPackedId(brightness));
            }
        }
        int[] r = new int[rgb.size()];
        byte[] d = new byte[ids.size()];
        for (int i = 0; i < r.length; i++) {
            r[i] = rgb.get(i);
            d[i] = ids.get(i);
        }
        paletteIds = d;
        paletteRgb = r;
    }

    /** Safe to call from a worker thread. */
    public static byte[][] quantize(BufferedImage canvas, boolean dither) {
        initPalette();
        return MapQuantizer.quantize(canvas, paletteRgb, paletteIds, dither);
    }

    /** Must be called on the server thread. Gives one map per tile, left to right, top to bottom. */
    public static int give(ServerPlayer player, byte[][] tiles, int tilesX, int tilesY) {
        ServerLevel level = player.getServer().overworld();
        int given = 0;
        for (int ty = 0; ty < tilesY; ty++) {
            for (int tx = 0; tx < tilesX; tx++) {
                ItemStack stack = MapItem.create(level, 0, 0, (byte) 0, false, false);
                MapItemSavedData data = MapItem.getSavedData(stack, level);
                if (data == null) continue;
                System.arraycopy(tiles[ty * tilesX + tx], 0, data.colors, 0, data.colors.length);
                data.setDirty();
                // A normal map would repaint itself with the terrain around you; this is the same call
                // the cartography table uses, and it copies the colours into a locked map.
                MapItem.lockMap(level, stack);
                if (tilesX * tilesY > 1) {
                    stack.setHoverName(Component.literal("Custom Map (" + (tx + 1) + ", " + (ty + 1) + ")")
                            .withStyle(s -> s.withItalic(false)));
                }
                if (!player.getInventory().add(stack)) player.drop(stack, false);
                given++;
            }
        }
        return given;
    }
}
