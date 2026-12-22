package com.example.trickshot;

import net.minecraft.world.phys.Vec3;

/**
 * The shot styles, and the extra push each one gives an arrow every tick.
 * Shared by the server (which actually moves the arrows) and the client (which draws the preview),
 * so the line you see is the path the arrow takes.
 */
public enum Style {
    STRAIGHT("Straight"),
    LEFT_HOOK("Left hook"),
    RIGHT_HOOK("Right hook"),
    DROP_SHOT("Drop shot"),
    FLAT_SHOT("Flat shot");

    public static final int MIN_STRENGTH = 1, MAX_STRENGTH = 5;
    /** Flat shots leave faster and hit softer. */
    public static final double FLAT_SPEED = 1.25, FLAT_DAMAGE = 0.8;

    public final String label;

    Style(String label) {
        this.label = label;
    }

    public Style next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public static Style byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : STRAIGHT;
    }

    /**
     * Extra acceleration for one tick of flight.
     * @param right the shooter's right, flat (from the launch direction)
     * @param age   ticks since the arrow left the bow
     */
    public Vec3 push(Vec3 right, int strength, int age) {
        double s = Math.max(MIN_STRENGTH, Math.min(MAX_STRENGTH, strength));
        return switch (this) {
            case STRAIGHT -> Vec3.ZERO;
            case LEFT_HOOK -> right.scale(-0.004 * s);
            case RIGHT_HOOK -> right.scale(0.004 * s);
            case DROP_SHOT -> age < 6 ? new Vec3(0, 0.012, 0) : new Vec3(0, -0.015 - 0.008 * s, 0); // floats, then dives
            case FLAT_SHOT -> new Vec3(0, Math.min(0.045, 0.02 + 0.005 * s), 0);                       // fights gravity
        };
    }

    /** The shooter's flat right-hand direction for an arrow launched with this velocity. */
    public static Vec3 rightOf(Vec3 v) {
        Vec3 flat = new Vec3(v.x, 0, v.z);
        if (flat.lengthSqr() < 1e-6) return new Vec3(1, 0, 0);
        flat = flat.normalize();
        return new Vec3(-flat.z, 0, flat.x);
    }
}
