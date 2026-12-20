package com.example.bannerimages.image;

import java.awt.image.BufferedImage;

/**
 * Rotate-then-flip on raw pixels. The editor applies this to its preview and the server applies the
 * very same code to the original, so what you see is what you get. No Minecraft classes.
 *
 * The transform is: rotate clockwise by {@code rot} quarter turns, then mirror left-right if
 * {@code flipX}, then mirror top-bottom if {@code flipY}.
 */
public final class ImageTransform {
    public record Result(int[] pixels, int w, int h) {}

    private ImageTransform() {}

    public static Result apply(int[] px, int w, int h, int rot, boolean flipX, boolean flipY) {
        rot &= 3;
        if (rot == 0 && !flipX && !flipY) return new Result(px, w, h);
        boolean swap = (rot & 1) == 1;
        int nw = swap ? h : w;
        int nh = swap ? w : h;
        int[] out = new int[nw * nh];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int dx;
                int dy;
                switch (rot) {
                    case 1:
                        dx = h - 1 - y;
                        dy = x;
                        break;
                    case 2:
                        dx = w - 1 - x;
                        dy = h - 1 - y;
                        break;
                    case 3:
                        dx = y;
                        dy = w - 1 - x;
                        break;
                    default:
                        dx = x;
                        dy = y;
                }
                if (flipX) dx = nw - 1 - dx;
                if (flipY) dy = nh - 1 - dy;
                out[dy * nw + dx] = px[y * w + x];
            }
        }
        return new Result(out, nw, nh);
    }

    public static BufferedImage apply(BufferedImage img, int rot, boolean flipX, boolean flipY) {
        if ((rot & 3) == 0 && !flipX && !flipY) return img;
        int w = img.getWidth();
        int h = img.getHeight();
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        Result r = apply(px, w, h, rot, flipX, flipY);
        BufferedImage out = new BufferedImage(r.w(), r.h(), BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, r.w(), r.h(), r.pixels(), 0, r.w());
        return out;
    }
}
