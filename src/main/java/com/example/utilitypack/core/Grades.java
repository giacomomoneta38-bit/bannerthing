package com.example.utilitypack.core;

/** Stat table for the implant grades and the one-shot syringe. Plain numbers, no Minecraft classes. */
public final class Grades {
    private Grades() {}

    public record Stats(
            String label,
            double slow,          // 0..0.95: fraction of time the world loses (0.8 = world runs at 20 %)
            double radius,        // blocks around the user that are slowed
            double heatPerSecond, // heat (0..100) gained per second while active
            double coolPerSecond, // heat lost per second while idle
            int crashSeconds) {   // lockout after overheating

        public double heatPerTick() { return heatPerSecond / 20.0; }
        public double coolPerTick() { return coolPerSecond / 20.0; }
        public int crashTicks() { return crashSeconds * 20; }
        /** How fast the world runs, as a percentage. */
        public int worldSpeedPercent() { return (int) Math.round((1.0 - slow) * 100); }
    }

    private static final Stats[] TABLE = {
            new Stats("Mk.I",   0.65, 24, 7.0,  8.0,  8),
            new Stats("Mk.II",  0.75, 28, 6.0,  8.0, 10),
            new Stats("Mk.III", 0.82, 32, 5.0,  9.0, 10),
            new Stats("Mk.IV",  0.88, 40, 4.5,  9.0, 12),
            new Stats("Mk.V",   0.92, 48, 4.0, 10.0, 12),
    };

    /** What a syringe gives for its few seconds (no heat). */
    public static final Stats SYRINGE = new Stats("Syringe", 0.85, 32, 0.0, 9.0, 0);

    public static final int MIN_GRADE = 1;
    public static final int MAX_GRADE = TABLE.length;

    public static Stats of(int grade) {
        return TABLE[clamp(grade) - 1];
    }

    public static int clamp(int grade) {
        return Math.max(MIN_GRADE, Math.min(MAX_GRADE, grade));
    }
}
