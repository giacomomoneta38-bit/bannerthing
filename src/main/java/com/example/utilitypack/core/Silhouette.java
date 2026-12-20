package com.example.utilitypack.core;

import java.util.ArrayList;
import java.util.List;

/** Outline of a standing player, as offsets from the feet, facing the way the player faces. */
public final class Silhouette {
    private Silhouette() {}

    private static final List<double[]> LOCAL = build();

    private static List<double[]> build() {
        List<double[]> p = new ArrayList<>();
        // head ring
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            p.add(new double[]{Math.cos(a) * 0.2, 1.62 + Math.sin(a) * 0.2});
        }
        // shoulders and waist
        for (double x = -0.3; x <= 0.301; x += 0.15) {
            p.add(new double[]{x, 1.4});
            p.add(new double[]{x, 0.75});
        }
        // torso sides, arms, legs
        for (double y = 0.9; y <= 1.3; y += 0.2) {
            p.add(new double[]{-0.3, y});
            p.add(new double[]{0.3, y});
            p.add(new double[]{-0.42, y});
            p.add(new double[]{0.42, y});
        }
        for (double y = 0.0; y <= 0.7; y += 0.2333) {
            p.add(new double[]{-0.12, y});
            p.add(new double[]{0.12, y});
        }
        return p;
    }

    /** Points as {dx, dy, dz} in world axes for a player with this yaw (degrees, Minecraft convention). */
    public static List<double[]> points(float yawDegrees) {
        double yaw = Math.toRadians(yawDegrees);
        // the player's right-hand direction in the world (flat)
        double rx = -Math.cos(yaw);
        double rz = -Math.sin(yaw);
        List<double[]> out = new ArrayList<>(LOCAL.size());
        for (double[] l : LOCAL) out.add(new double[]{rx * l[0], l[1], rz * l[0]});
        return out;
    }
}
