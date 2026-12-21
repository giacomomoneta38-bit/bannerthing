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

    /** Size in pixels of the finished picture (banner 256x512, painting 128px per block, map 128px per map). */
    public record Target(int w, int h) {
        public static final Target BANNER = new Target(WIDTH, HEIGHT);
    }

    /** A rectangle of the canvas that the crop is measured against (normally the whole canvas). */
    public record Frame(int x, int y, int w, int h) {
        public static Frame whole(Target t) {
            return new Frame(0, 0, t.w(), t.h());
        }

        Frame scaled(double sx, double sy) {
            return new Frame((int) Math.round(x * sx), (int) Math.round(y * sy),
                    Math.max(1, (int) Math.round(w * sx)), Math.max(1, (int) Math.round(h * sy)));
        }
    }

    private ImageProcessor() {}

    /**
     * Where the image sits on the banner. Everything is relative to "fit" (whole image just
     * inside the banner), so it doesn't depend on resolution and the GUI preview and the server
     * agree even though the preview is smaller than the original.
     *
     * @param cx centre of the banner, as a fraction (0..1) across the source image
     * @param cy centre of the banner, as a fraction (0..1) down the source image
     * @param zx horizontal size relative to fit (1 = fit, 2 = twice as wide)
     * @param zy vertical size relative to fit
     */
    public record Crop(double cx, double cy, double zx, double zy,
                       int rot, boolean flipX, boolean flipY, int bg) {
        public static final double MIN_ZOOM = 0.05;
        public static final double MAX_ZOOM = 16.0;

        /** Plain crop: no rotation or flipping, white background. */
        public Crop(double cx, double cy, double zx, double zy) {
            this(cx, cy, zx, zy, 0, false, false, 0xFFFFFF);
        }

        public Crop clamped() throws ImageException {
            if (!Double.isFinite(cx) || !Double.isFinite(cy) || !Double.isFinite(zx) || !Double.isFinite(zy)) {
                throw new ImageException("Invalid crop values.");
            }
            return new Crop(clamp(cx, 0, 1), clamp(cy, 0, 1),
                    clamp(zx, MIN_ZOOM, MAX_ZOOM), clamp(zy, MIN_ZOOM, MAX_ZOOM),
                    rot & 3, flipX, flipY, bg & 0xFFFFFF);
        }

        public static Crop forMode(Mode mode, int sw, int sh) {
            return forMode(mode, sw, sh, Target.BANNER);
        }

        public static Crop forMode(Mode mode, int sw, int sh, Target t) {
            double fit = Math.min((double) t.w() / sw, (double) t.h() / sh);
            switch (mode) {
                case FILL: {
                    double z = Math.max((double) t.w() / sw, (double) t.h() / sh) / fit;
                    return new Crop(0.5, 0.5, z, z);
                }
                case STRETCH:
                    return new Crop(0.5, 0.5, t.w() / (sw * fit), t.h() / (sh * fit));
                case FIT:
                default:
                    return new Crop(0.5, 0.5, 1, 1);
            }
        }

        private static double clamp(double v, double lo, double hi) {
            return Math.max(lo, Math.min(hi, v));
        }
    }

    public static byte[] normalize(byte[] source, Mode mode) throws ImageException {
        return normalize(source, mode, Target.BANNER);
    }

    public static byte[] normalize(byte[] source, Crop crop) throws ImageException {
        return normalize(source, crop, Target.BANNER);
    }

    public static byte[] normalize(byte[] source, Mode mode, Target target) throws ImageException {
        BufferedImage src = decode(source);
        return normalizeImage(src, Crop.forMode(mode, src.getWidth(), src.getHeight(), target), target, Frame.whole(target));
    }

    public static byte[] normalize(byte[] source, Crop crop, Target target) throws ImageException {
        return normalizeImage(decode(source), crop, target, Frame.whole(target));
    }

    public static byte[] normalize(byte[] source, Mode mode, Target target, Frame frame) throws ImageException {
        BufferedImage src = decode(source);
        return normalizeImage(src, Crop.forMode(mode, src.getWidth(), src.getHeight(), new Target(frame.w(), frame.h())), target, frame);
    }

    public static byte[] normalize(byte[] source, Crop crop, Target target, Frame frame) throws ImageException {
        return normalizeImage(decode(source), crop, target, frame);
    }

    /** The finished picture as pixels (used for maps, which are quantised instead of saved as PNG). */
    public static BufferedImage renderCanvas(byte[] source, Mode mode, Target target) throws ImageException {
        BufferedImage src = decode(source);
        return render(src, target.w(), target.h(), Crop.forMode(mode, src.getWidth(), src.getHeight(), target).clamped());
    }

    public static BufferedImage renderCanvas(byte[] source, Crop crop, Target target) throws ImageException {
        crop = crop.clamped();
        BufferedImage src = ImageTransform.apply(decode(source), crop.rot(), crop.flipX(), crop.flipY());
        return render(src, target.w(), target.h(), crop);
    }

    /** {width, height} of the image, read without decoding all the pixels. */
    public static int[] dimensions(byte[] source) throws ImageException {
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(source))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new ImageException("That link isn't an image I can read (PNG, JPEG, GIF and BMP work).");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                return new int[]{reader.getWidth(0), reader.getHeight(0)};
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            throw new ImageException("Could not read that image.", e);
        }
    }

    /** A smaller copy for the editor GUI: same shape as the original, small enough for one packet. */
    public static byte[] preview(byte[] source) throws ImageException {
        BufferedImage src = decode(source);
        BufferedImage opaque = src.getColorModel().hasAlpha() ? toArgb(src) : toRgb(src);
        int max = 768;
        while (true) {
            double scale = Math.min(1.0, (double) max / Math.max(opaque.getWidth(), opaque.getHeight()));
            int pw = Math.max(1, (int) Math.round(opaque.getWidth() * scale));
            int ph = Math.max(1, (int) Math.round(opaque.getHeight() * scale));
            byte[] png = encode(resize(opaque, pw, ph));
            if (png.length <= MAX_OUTPUT_BYTES) return png;
            if (max <= 128) throw new ImageException("That image is too detailed to preview.");
            max = max * 3 / 4;
        }
    }

    private static byte[] normalizeImage(BufferedImage src, Crop crop, Target target, Frame frame) throws ImageException {
        crop = crop.clamped();
        src = ImageTransform.apply(src, crop.rot(), crop.flipX(), crop.flipY());
        int w = target.w();
        int h = target.h();
        byte[] png = encode(render(src, w, h, crop, frame));
        while (png.length > MAX_OUTPUT_BYTES && w > 32 && h > 32) {
            w = Math.max(16, w * 3 / 4);
            h = Math.max(16, h * 3 / 4);
            png = encode(render(src, w, h, crop, frame.scaled((double) w / target.w(), (double) h / target.h())));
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

    private static BufferedImage render(BufferedImage src, int w, int h, Crop crop) {
        return render(src, w, h, crop, new Frame(0, 0, w, h));
    }

    private static BufferedImage render(BufferedImage src, int w, int h, Crop crop, Frame frame) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        BufferedImage canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.setColor(new Color(crop.bg()));
            g.fillRect(0, 0, w, h);

            // Where the whole image would land on the canvas (sized and centred on the frame).
            double fit = Math.min((double) frame.w() / sw, (double) frame.h() / sh);
            double dw = sw * fit * crop.zx();
            double dh = sh * fit * crop.zy();
            double dx = frame.x() + frame.w() / 2.0 - crop.cx() * dw;
            double dy = frame.y() + frame.h() / 2.0 - crop.cy() * dh;

            // Only the part that lands on the canvas matters; cropping first keeps zoomed-in
            // renders cheap and sharp.
            int vx0 = Math.max(0, (int) Math.floor(dx));
            int vy0 = Math.max(0, (int) Math.floor(dy));
            int vx1 = Math.min(w, (int) Math.ceil(dx + dw));
            int vy1 = Math.min(h, (int) Math.ceil(dy + dh));
            if (vx1 <= vx0 || vy1 <= vy0) return canvas;

            int ix0 = clampInt((int) Math.floor((vx0 - dx) / dw * sw), 0, sw - 1);
            int iy0 = clampInt((int) Math.floor((vy0 - dy) / dh * sh), 0, sh - 1);
            int ix1 = clampInt((int) Math.ceil((vx1 - dx) / dw * sw), ix0 + 1, sw);
            int iy1 = clampInt((int) Math.ceil((vy1 - dy) / dh * sh), iy0 + 1, sh);

            double pxX = dw / sw; // canvas pixels per source pixel, horizontally
            double pxY = dh / sh;
            int rx = (int) Math.round(dx + ix0 * pxX);
            int ry = (int) Math.round(dy + iy0 * pxY);
            int rw = Math.max(1, (int) Math.round((ix1 - ix0) * pxX));
            int rh = Math.max(1, (int) Math.round((iy1 - iy0) * pxY));

            BufferedImage region = onColor(src, ix0, iy0, ix1 - ix0, iy1 - iy0, crop.bg());
            g.drawImage(resize(region, rw, rh), rx, ry, null);
        } finally {
            g.dispose();
        }
        return canvas;
    }

    private static int clampInt(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** Copies a region onto an opaque colour so transparency and odd colour models become plain RGB. */
    private static BufferedImage onColor(BufferedImage src, int x, int y, int w, int h, int rgb) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setColor(new Color(rgb));
            g.fillRect(0, 0, w, h);
            g.drawImage(src, 0, 0, w, h, x, y, x + w, y + h, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    private static BufferedImage toArgb(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try {
            g.drawImage(src, 0, 0, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    private static BufferedImage toRgb(BufferedImage src) {
        return onColor(src, 0, 0, src.getWidth(), src.getHeight(), 0xFFFFFF);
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
        int type = in.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage out = new BufferedImage(w, h, type);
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
