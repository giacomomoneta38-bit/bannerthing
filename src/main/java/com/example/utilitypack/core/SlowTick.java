package com.example.utilitypack.core;

/** Decides which game ticks a slowed entity skips, spread as evenly as possible. */
public final class SlowTick {
    private SlowTick() {}

    /** slow = 0.7 skips 7 of every 10 ticks, so the entity runs at 30 % speed. */
    public static boolean skip(long tick, double slow) {
        if (slow <= 0) return false;
        if (slow >= 1) return true;
        return Math.floor((tick + 1) * slow) > Math.floor(tick * slow);
    }
}
