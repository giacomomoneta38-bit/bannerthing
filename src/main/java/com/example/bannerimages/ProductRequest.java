package com.example.bannerimages;

import com.example.bannerimages.image.ImageProcessor;

/**
 * What the player is making. For a painting, w x h is in blocks; for a map it is the number of
 * maps across and down; for a banner or bed it is ignored (fixed shapes).
 * Beds only: {@code pillow} = the picture also covers the pillow; {@code lock} = the picture is
 * fitted (fit / fill / stretch, zoom, position) to the blanket alone, and whatever spills past
 * it shows on the pillow.
 */
public record ProductRequest(Kind kind, int w, int h, boolean dither, boolean pillow, boolean lock) {
    public enum Kind { BANNER, PAINTING, MAP, BED }

    public ProductRequest(Kind kind, int w, int h, boolean dither) {
        this(kind, w, h, dither, false, false);
    }

    public static ProductRequest banner() {
        return new ProductRequest(Kind.BANNER, 1, 2, true);
    }

    public static ProductRequest bed() {
        return bed(false, false);
    }

    public static ProductRequest bed(boolean pillow, boolean lock) {
        return new ProductRequest(Kind.BED, 1, 2, true, pillow, pillow && lock);
    }

    /** The top of a bed, 8 px of picture per bed pixel: 16 px across; the blanket is 26 px long, the pillow 6 more. */
    public static final int BED_W = 128;
    public static final int BLANKET_H = 208;
    public static final int WHOLE_H = 256;

    /** Size in pixels of the finished picture. */
    public ImageProcessor.Target target() {
        switch (kind) {
            case PAINTING: {
                // 128 px per block, scaled down for very large paintings to keep the file small.
                int perBlock = Math.max(16, Math.min(128, 1024 / Math.max(w, h)));
                return new ImageProcessor.Target(w * perBlock, h * perBlock);
            }
            case MAP:
                return new ImageProcessor.Target(128 * w, 128 * h);
            case BED:
                return new ImageProcessor.Target(BED_W, pillow ? WHOLE_H : BLANKET_H);
            case BANNER:
            default:
                return ImageProcessor.Target.BANNER;
        }
    }

    /** The part of the picture that fit / fill / stretch and the crop are measured against. */
    public ImageProcessor.Frame frame() {
        ImageProcessor.Target t = target();
        if (kind == Kind.BED && pillow && lock) {
            // the pillow is the top of the picture; the blanket is everything under it
            return new ImageProcessor.Frame(0, WHOLE_H - BLANKET_H, BED_W, BLANKET_H);
        }
        return new ImageProcessor.Frame(0, 0, t.w(), t.h());
    }
}
