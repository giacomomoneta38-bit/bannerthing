package com.example.utilitypack.core;

/** Heat meter: rises while active, falls while idle, locks out after overheating. */
public final class HeatModel {
    public static final double MAX = 100.0;
    /** Can't start a new run above this much heat. */
    public static final double START_LIMIT = 85.0;

    private double heat;
    private boolean crashed;

    public double heat() { return heat; }
    public boolean crashed() { return crashed; }
    public double fraction() { return heat / MAX; }

    public boolean canActivate() {
        return !crashed && heat < START_LIMIT;
    }

    /** One active tick. Returns true on the tick the meter overheats. */
    public boolean tickActive(Grades.Stats s) {
        heat += s.heatPerTick();
        if (heat >= MAX) {
            heat = MAX;
            crashed = true;
            return true;
        }
        return false;
    }

    /** One idle tick. While crashed the meter drains evenly over the lockout time. */
    public void tickIdle(Grades.Stats s) {
        if (crashed) {
            double step = MAX / Math.max(1, s.crashTicks());
            heat -= step;
            if (heat <= 0) {
                heat = 0;
                crashed = false;
            }
        } else if (heat > 0) {
            heat = Math.max(0, heat - s.coolPerTick());
        }
    }

    public void reset() {
        heat = 0;
        crashed = false;
    }
}
