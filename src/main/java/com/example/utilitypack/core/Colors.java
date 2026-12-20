package com.example.utilitypack.core;

/** Colour helpers for afterimages. */
public final class Colors {
    private Colors() {}

    /** HSV (all 0..1, hue wraps) to RGB floats 0..1. */
    public static float[] hsv(double h, double s, double v) {
        h = h - Math.floor(h);
        double c = v * s;
        double hp = h * 6.0;
        double x = c * (1 - Math.abs(hp % 2 - 1));
        double r = 0, g = 0, b = 0;
        int seg = (int) Math.floor(hp) % 6;
        switch (seg) {
            case 0 -> { r = c; g = x; }
            case 1 -> { r = x; g = c; }
            case 2 -> { g = c; b = x; }
            case 3 -> { g = x; b = c; }
            case 4 -> { r = x; b = c; }
            default -> { r = c; b = x; }
        }
        double m = v - c;
        return new float[]{(float) (r + m), (float) (g + m), (float) (b + m)};
    }

    /** Sandevistan echo colour: starts green (like the show) and walks the spectrum. */
    public static float[] sandy(long index) {
        return hsv(0.36 + index * 0.075, 0.9, 1.0);
    }

    /** Jarona: pastel rainbow. */
    public static float[] pastel(long index) {
        return hsv(index * 0.13, 0.42, 1.0);
    }
}
