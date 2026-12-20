package com.example.utilitypack.core;

/** Timing for one tree-chop: total ticks = the sum of what mining each log would take. */
public final class ChopProgress {
    private final int total;
    private int elapsed;

    public ChopProgress(int totalTicks) {
        this.total = Math.max(1, totalTicks);
    }

    /** Ticks vanilla needs to break one block, given its per-tick destroy progress. */
    public static int ticksFor(float progressPerTick) {
        if (!(progressPerTick > 0f)) return 1_000_000;
        int t = (int) Math.ceil(1.0 / progressPerTick);
        return Math.min(1_000_000, Math.max(1, t));
    }

    /** Total for a whole tree. capTicks &lt;= 0 means no cap. */
    public static int totalTicks(float[] progressPerLog, int capTicks) {
        long sum = 0;
        for (float p : progressPerLog) sum += ticksFor(p);
        if (capTicks > 0) sum = Math.min(sum, capTicks);
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1, sum));
    }

    public void tick() {
        if (elapsed < total) elapsed++;
    }

    public boolean done() {
        return elapsed >= total;
    }

    public float fraction() {
        return (float) elapsed / (float) total;
    }

    public int percent() {
        return (int) (fraction() * 100f);
    }

    /** Vanilla crack-overlay stage, 0..9. */
    public int stage() {
        return Math.min(9, (int) (fraction() * 10f));
    }

    public int total() {
        return total;
    }

    public int elapsed() {
        return elapsed;
    }
}
