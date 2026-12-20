package com.example.utilitypack.core;

/** Detects a quick double-tap of the sneak key. */
public final class SneakTap {
    public static final int WINDOW_TICKS = 8;

    private boolean last;
    private long lastTap = -1000;

    /** Call once per tick. Returns true on the tick of the second tap. */
    public boolean update(boolean sneaking, long tick) {
        boolean fire = false;
        if (sneaking && !last) {
            if (tick - lastTap <= WINDOW_TICKS) {
                fire = true;
                lastTap = -1000;
            } else {
                lastTap = tick;
            }
        }
        last = sneaking;
        return fire;
    }
}
