package com.example.bannerimages.image;

import java.awt.image.BufferedImage;

/**
 * Converts a picture to Minecraft map colours: each pixel becomes the id of the nearest colour in
 * the map palette, optionally with Floyd-Steinberg dithering so gradients and photos look right
 * with only ~240 colours. Pure Java: the palette is passed in so this can be tested without Minecraft.
 */
public final class MapQuantizer {
    public static final int TILE = 128;

    private MapQuantizer() {}

    /**
     * @param image      width and height must be multiples of 128
     * @param paletteRgb the usable colours as 0xRRGGBB
     * @param paletteIds the map colour id byte for each palette entry (same order)
     * @return one 16384-byte colour array per 128x128 tile, row by row (index = ty * tilesX + tx)
     */
    public static byte[][] quantize(BufferedImage image, int[] paletteRgb, byte[] paletteIds, boolean dither) {
        int w = image.getWidth();
        int h = image.getHeight();
        if (w % TILE != 0 || h % TILE != 0) throw new IllegalArgumentException("size must be a multiple of 128");
        int tilesX = w / TILE;
        int tilesY = h / TILE;

        // Working copy of the colours as floats so dithering error can accumulate.
        float[] r = new float[w * h];
        float[] g = new float[w * h];
        float[] b = new float[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = image.getRGB(x, y);
                int i = y * w + x;
                r[i] = (rgb >> 16) & 0xff;
                g[i] = (rgb >> 8) & 0xff;
                b[i] = rgb & 0xff;
            }
        }

        byte[] out = new byte[w * h];
        for (int y = 0; y < h; y++) {
            boolean ltr = (y & 1) == 0; // serpentine scan avoids diagonal streaks
            for (int n = 0; n < w; n++) {
                int x = ltr ? n : w - 1 - n;
                int i = y * w + x;
                float pr = clamp255(r[i]);
                float pg = clamp255(g[i]);
                float pb = clamp255(b[i]);
                int best = nearest(pr, pg, pb, paletteRgb);
                out[i] = paletteIds[best];
                if (!dither) continue;

                int c = paletteRgb[best];
                float er = pr - ((c >> 16) & 0xff);
                float eg = pg - ((c >> 8) & 0xff);
                float eb = pb - (c & 0xff);
                int dir = ltr ? 1 : -1;
                spread(r, g, b, w, h, x + dir, y, er, eg, eb, 7f / 16f);
                spread(r, g, b, w, h, x - dir, y + 1, er, eg, eb, 3f / 16f);
                spread(r, g, b, w, h, x, y + 1, er, eg, eb, 5f / 16f);
                spread(r, g, b, w, h, x + dir, y + 1, er, eg, eb, 1f / 16f);
            }
        }

        byte[][] tiles = new byte[tilesX * tilesY][TILE * TILE];
        for (int ty = 0; ty < tilesY; ty++) {
            for (int tx = 0; tx < tilesX; tx++) {
                byte[] tile = tiles[ty * tilesX + tx];
                for (int y = 0; y < TILE; y++) {
                    System.arraycopy(out, (ty * TILE + y) * w + tx * TILE, tile, y * TILE, TILE);
                }
            }
        }
        return tiles;
    }

    private static void spread(float[] r, float[] g, float[] b, int w, int h, int x, int y,
                               float er, float eg, float eb, float k) {
        if (x < 0 || x >= w || y < 0 || y >= h) return;
        int i = y * w + x;
        r[i] += er * k;
        g[i] += eg * k;
        b[i] += eb * k;
    }

    /** "Redmean" colour distance: close to how the eye weighs colours, and cheap. */
    private static int nearest(float pr, float pg, float pb, int[] palette) {
        int best = 0;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < palette.length; i++) {
            int c = palette[i];
            float cr = (c >> 16) & 0xff;
            float cg = (c >> 8) & 0xff;
            float cb = c & 0xff;
            float rm = (pr + cr) * 0.5f;
            float dr = pr - cr;
            float dg = pg - cg;
            float db = pb - cb;
            float d = (2f + rm / 256f) * dr * dr + 4f * dg * dg + (2f + (255f - rm) / 256f) * db * db;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private static float clamp255(float v) {
        return v < 0 ? 0 : Math.min(v, 255);
    }
}
