package com.example.utilitypack.roaring;

import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/** What this client knows about the Roaring (filled in from RoaringState; safe to touch from common code). */
public final class RoaringShared {
    public static volatile int stage;
    public static volatile float progress;
    public static volatile UUID usurper;
    public static volatile int flags;
    public static volatile long fountain;
    public static volatile int endingTick;

    private RoaringShared() {}

    public static boolean active() {
        return stage > 0;
    }

    public static boolean transformed() {
        return (flags & 1) != 0;
    }

    public static boolean titans() {
        return (flags & 2) != 0;
    }

    public static boolean usurperWinning() {
        return (flags & 4) != 0;
    }

    public static boolean survivorsWinning() {
        return (flags & 8) != 0;
    }

    public static boolean corrupted() {
        return (flags & 16) != 0;
    }

    public static boolean isRevealedUsurper(Player p) {
        return usurper != null && stage > 0 && !corrupted() && usurper.equals(p.getUUID());
    }
}
