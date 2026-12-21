package com.example.utilitypack.core;

import java.util.List;

/** Shared timings for the Jarona cinematics, so the server and the client agree. Plain Java. */
public final class Cine {
    private Cine() {}

    /** Ticks for the finisher: the sfx (2.47 s) plus 0.3 s. */
    public static final int FINISHER_TICKS = 50 + 6;

    /** Last Jarona: fade to white, a beat of black, then the lines, then a short pause. */
    public static final int WHITE_FADE = 30;
    public static final int BLACK_GAP = 12;
    public static final int END_PAUSE = 14;

    /** QTE: the marker crosses the bar in this many ticks; the target sits in this part of the bar. */
    public static final int QTE_TICKS = 40;
    public static final float QTE_ZONE_START = 0.70f;
    public static final float QTE_ZONE_END = 0.86f;
    /** Server waits this long for an answer before calling it a miss. */
    public static final int QTE_TIMEOUT = QTE_TICKS + 30;

    /** Typewriter speed: characters per tick (Deltarune is about 30 a second). */
    public static final double CHARS_PER_TICK = 1.5;

    public static int typeTicks(String line) {
        return (int) Math.ceil(line.length() / CHARS_PER_TICK);
    }

    /** How long a line stays up, typing included. */
    public static int lineTicks(String line) {
        return typeTicks(line) + 35;
    }

    public static int dialogueTicks(List<String> lines) {
        int t = WHITE_FADE + BLACK_GAP + END_PAUSE;
        for (String l : lines) t += lineTicks(l);
        return t;
    }

    /** Marker position 0..1 along the QTE bar at this time. */
    public static float qtePos(float ticks) {
        return Math.max(0f, Math.min(1f, ticks / QTE_TICKS));
    }

    public static boolean qteHit(float ticks) {
        float p = qtePos(ticks);
        return ticks <= QTE_TICKS && p >= QTE_ZONE_START && p <= QTE_ZONE_END;
    }

    public static List<String> failedLines(String victim) {
        return List.of(
                victim + "... you...",
                "Why didn't you counter my attack?!",
                "Are you giving up on everything now!?",
                victim + ", get up!",
                "We can't fight you until you stand up!");
    }

    public static List<String> successLines() {
        return List.of(
                "I... I hesitated... why...",
                "It's not right!! I have to defeat you!!! We have to!!",
                "Get up!!!");
    }

    /** Jarona damage: normal = a percent of the target's max health; Omega = 33 % + 3 hearts. */
    public static float jaronaDamage(float targetMax, double fraction, boolean omega) {
        return omega ? targetMax * 0.33f + 6f : (float) (targetMax * fraction);
    }

    /** A Jarona hit finishes its target when it would kill, or when they're at half health or less. */
    public static boolean finishes(float health, float max, float damage) {
        return health - damage <= 0 || health <= max * 0.5f;
    }

    /** Healing Staff: 25 % of max health + 3 hearts. */
    public static float healAmount(float max) {
        return max * 0.25f + 6f;
    }
}
