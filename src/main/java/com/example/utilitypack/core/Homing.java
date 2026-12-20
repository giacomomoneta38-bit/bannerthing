package com.example.utilitypack.core;

/** Vector maths for reflected projectiles. */
public final class Homing {
    private Homing() {}

    /**
     * Turns velocity v a little toward the direction (to - from), keeping its speed.
     * strength 0 = no change, 1 = point straight at the target.
     */
    public static double[] steer(double vx, double vy, double vz, double tx, double ty, double tz, double strength) {
        double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
        if (speed < 1e-9 || tl < 1e-9) return new double[]{vx, vy, vz};
        double s = Math.max(0, Math.min(1, strength));
        double nx = vx / speed * (1 - s) + tx / tl * s;
        double ny = vy / speed * (1 - s) + ty / tl * s;
        double nz = vz / speed * (1 - s) + tz / tl * s;
        double nl = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nl < 1e-9) return new double[]{vx, vy, vz};
        return new double[]{nx / nl * speed, ny / nl * speed, nz / nl * speed};
    }

    /** Angle in degrees between two vectors. */
    public static double angle(double ax, double ay, double az, double bx, double by, double bz) {
        double la = Math.sqrt(ax * ax + ay * ay + az * az), lb = Math.sqrt(bx * bx + by * by + bz * bz);
        if (la < 1e-9 || lb < 1e-9) return 0;
        double c = (ax * bx + ay * by + az * bz) / (la * lb);
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, c))));
    }
}
