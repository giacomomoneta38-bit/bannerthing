package com.example.bannerimages;

import com.example.bannerimages.image.ImageProcessor;

/**
 * What the player is making. For a painting, w x h is in blocks; for a map it is the number of
 * maps across and down; for a banner it is ignored (banners are a fixed shape).
 */
public record ProductRequest(Kind kind, int w, int h, boolean dither) {
    public enum Kind { BANNER, PAINTING, MAP, BED }

    public static ProductRequest banner() {
        return new ProductRequest(Kind.BANNER, 1, 2, true);
    }

    public static ProductRequest bed() {
        return new ProductRequest(Kind.BED, 1, 2, true);
    }

    /** The blanket on top of a bed: 16 px across, 26 px long (everything but the pillow). */
    public static final ImageProcessor.Target BED_TARGET = new ImageProcessor.Target(128, 208);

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
                return BED_TARGET;
            case BANNER:
            default:
                return ImageProcessor.Target.BANNER;
        }
    }
}
