package com.example.utilitypack.core;

/** Stat table for the implant grades and the one-shot syringe. Plain numbers, no Minecraft classes. */
public final class Grades {
    private Grades() {}

    public record Stats(
            String label,
            double speedBonus,       // movement speed: +X * 100 %
            double attackSpeedBonus, // attack speed: +X * 100 %
            double slow,             // 0..0.95, how much nearby mobs are slowed
            double radius,           // blocks
            double heatPerSecond,    // heat (0..100) gained per second while active
            double coolPerSecond,    // heat lost per second while idle
            int crashSeconds,        // lockout after overheating
            int jumpLevel,           // jump boost level (0 = none)
            int hasteLevel,          // haste level (0 = none)
            int echoHits,            // extra delayed hits after each melee hit
            double echoDamage) {     // fraction of the original hit each echo deals

        public double heatPerTick() { return heatPerSecond / 20.0; }
        public double coolPerTick() { return coolPerSecond / 20.0; }
        public int crashTicks() { return crashSeconds * 20; }
    }

    private static final Stats[] TABLE = {
            new Stats("Mk.I",   0.8, 0.6, 0.50,  8, 5.0, 8.0,  8, 0, 0, 0, 0.0),
            new Stats("Mk.II",  1.2, 1.0, 0.60, 10, 4.5, 8.0, 10, 0, 0, 1, 0.5),
            new Stats("Mk.III", 1.8, 1.5, 0.70, 12, 4.0, 8.0, 12, 1, 1, 2, 0.5),
            new Stats("Mk.IV",  2.4, 2.0, 0.80, 14, 3.5, 9.0, 12, 1, 1, 2, 0.6),
            new Stats("Mk.V",   3.0, 2.5, 0.85, 16, 3.0, 10.0, 14, 2, 2, 3, 0.6),
    };

    /** What a syringe gives for its few seconds (no heat, so the heat numbers are unused). */
    public static final Stats SYRINGE =
            new Stats("Syringe", 1.8, 1.5, 0.70, 12, 0.0, 8.0, 0, 1, 1, 2, 0.5);

    public static final int MIN_GRADE = 1;
    public static final int MAX_GRADE = TABLE.length;

    public static Stats of(int grade) {
        return TABLE[Math.max(MIN_GRADE, Math.min(MAX_GRADE, grade)) - 1];
    }
}
