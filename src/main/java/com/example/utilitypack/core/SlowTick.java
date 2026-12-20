package com.example.utilitypack.core;

/** Decides which game ticks a slowed thing skips, spread as evenly as possible. */
public final class SlowTick {
    private SlowTick() {}

    /** slow = 0.7 skips 7 of every 10 ticks, so the thing runs at 30 % speed. */
    public static boolean skip(long tick, double slow) {
        if (slow <= 0) return false;
        if (slow >= 1) return true;
        return Math.floor((tick + 1) * slow) > Math.floor(tick * slow);
    }

    /** Ticks from this one to the next tick that is NOT skipped (at least 1). */
    public static int gapAfter(long tick, double slow) {
        if (slow <= 0) return 1;
        for (int k = 1; k < 200; k++) {
            if (!skip(tick + k, slow)) return k;
        }
        return 200;
    }

    /**
     * Render progress for something that only moves on real ticks.
     * lastReal = tick it last moved, gap = ticks until it moves again, now = current tick,
     * partial = the frame's 0..1 progress into the current tick.
     */
    public static float stretch(long lastReal, int gap, long now, float partial) {
        if (gap <= 1) return partial;
        long since = now - lastReal;
        if (since < 0 || since >= gap) return partial;
        float f = (since + partial) / gap;
        return f < 0 ? 0 : (f > 1 ? 1 : f);
    }
}
