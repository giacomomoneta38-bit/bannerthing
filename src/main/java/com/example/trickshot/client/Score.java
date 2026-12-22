package com.example.trickshot.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Your shooting stats for this session. Only you see them. */
public final class Score {
    public static int shots, hits, streak, best;
    public static float longest;
    /** Shows the score for a bit after each arrow lands. */
    public static long shownUntil;

    private Score() {}

    public static void landed(boolean hit, float distance) {
        shots++;
        Minecraft mc = Minecraft.getInstance();
        if (hit) {
            hits++;
            streak++;
            best = Math.max(best, streak);
            longest = Math.max(longest, distance);
            float pitch = 1f + Math.min(0.8f, distance / 60f); // farther shots ding higher
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ARROW_HIT_PLAYER, pitch, 0.6f));
        } else streak = 0;
        shownUntil = System.currentTimeMillis() + 4000;
    }

    public static void reset() {
        shots = hits = streak = best = 0;
        longest = 0;
    }
}
