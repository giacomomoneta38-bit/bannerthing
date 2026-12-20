package com.example.bannerimages.image;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;

/**
 * Turns whatever the player linked (PNG/JPEG/GIF/BMP) into a standard banner-shaped PNG.
 * A banner flag is 20x40 pixels, i.e. 1:2, so output is always 256x512 (or smaller if the
 * PNG would not fit in one network packet). No Minecraft classes are used here.
 */
public final class ImageProcessor {
    public static final int WIDTH = 256;
    public static final int HEIGHT = 512;
    /** Custom payload packets are capped at 1 MiB, so stay under that. */
    public static final int MAX_OUTPUT_BYTES = 900_000;

    private static final int MAX_SIDE = 8192;
    private static final long MAX_PIXELS = 16_000_000L;

    public enum Mode {
        /** Whole image visible, white cloth shows above/below or beside it. */
        FIT,
        /** Banner fully covered, image cropped around the centre. */
        FILL,
        /** Whole image squashed to the banner shape. */
        STRETCH;

        public static Mode parse(String s) {
            if (s == null) return null;
            switch (s.toLowerCase(Locale.ROOT)) {
                case "fit": return FIT;
                case "fill": return FILL;
                case "stretch": return STRETCH;
                default: return null;
            }
        }
    }

    private ImageProcessor() {}

    public static byte[] normalize(byte[] source, Mode mode) throws ImageException {
        BufferedImage src = decode(source);
        int w = WIDTH;
        int h = HEIGHT;
        byte[] png = encode(render(src, w, h, mode));
        while (png.length > MAX_OUTPUT_BYTES && w > 64) {
            w = (w * 3 / 4) & ~1;
            h = w * 2;
            png = encode(render(src, w, h, mode));
        }
        if (png.length > MAX_OUTPUT_BYTES) {
            throw new ImageException("That image is too detailed to store. Try a simpler one.");
        }
        return png;
    }

    private static BufferedImage decode(byte[] bytes) throws ImageException {
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new ImageException("That link isn't an image I can read (PNG, JPEG, GIF and BMP work).");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int w = reader.getWidth(0);
                int h = reader.getHeight(0);
                if (w <= 0 || h <= 0 || w > MAX_SIDE || h > MAX_SIDE || (long) w * h > MAX_PIXELS) {
                    throw new ImageException("That image is too large (" + w + "x" + h + ").");
                }
                BufferedImage img = reader.read(0);
                if (img == null) throw new ImageException("Could not read that image.");
                return img;
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            throw new ImageException("Could not read that image.", e);
        }
    }

    private static BufferedImage render(BufferedImage src, int w, int h, Mode mode) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        switch (mode) {
            case STRETCH:
                return resize(onWhite(src, 0, 0, sw, sh), w, h);
            case FILL: {
                // Largest centred region of the source with a 1:2 shape.
                int cw;
                int ch;
                if ((long) sw * 2 > sh) { // wider than 1:2 -> crop the sides
                    ch = sh;
                    cw = Math.max(1, sh / 2);
                } else {                  // narrower than 1:2 -> crop top and bottom
                    cw = sw;
                    ch = Math.min(sh, sw * 2);
                }
                int cx = (sw - cw) / 2;
                int cy = (sh - ch) / 2;
                return resize(onWhite(src, cx, cy, cw, ch), w, h);
            }
            case FIT:
            default: {
                double scale = Math.min((double) w / sw, (double) h / sh);
                int dw = Math.max(1, (int) Math.round(sw * scale));
                int dh = Math.max(1, (int) Math.round(sh * scale));
                BufferedImage scaled = resize(onWhite(src, 0, 0, sw, sh), dw, dh);
                BufferedImage canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = canvas.createGraphics();
                try {
                    g.setColor(Color.WHITE);
                    g.fillRect(0, 0, w, h);
                    g.drawImage(scaled, (w - dw) / 2, (h - dh) / 2, null);
                } finally {
                    g.dispose();
                }
                return canvas;
            }
        }
    }

    /** Copies a region onto opaque white so transparency and odd colour models become plain RGB. */
    private static BufferedImage onWhite(BufferedImage src, int x, int y, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.drawImage(src, 0, 0, w, h, x, y, x + w, y + h, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    /** Halves repeatedly while far larger than the target, which keeps big photos from aliasing. */
    private static BufferedImage resize(BufferedImage in, int tw, int th) {
        BufferedImage cur = in;
        while (cur.getWidth() >= tw * 2 && cur.getHeight() >= th * 2) {
            cur = step(cur, cur.getWidth() / 2, cur.getHeight() / 2);
        }
        if (cur.getWidth() == tw && cur.getHeight() == th) return cur;
        return step(cur, tw, th);
    }

    private static BufferedImage step(BufferedImage in, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(in, 0, 0, w, h, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    private static byte[] encode(BufferedImage img) throws ImageException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(img, "png", out)) throw new ImageException("Could not encode image.");
        } catch (IOException e) {
            throw new ImageException("Could not encode image.", e);
        }
        return out.toByteArray();
    }
}
