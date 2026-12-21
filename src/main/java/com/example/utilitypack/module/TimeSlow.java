package com.example.utilitypack.module;

import com.example.utilitypack.core.SlowTick;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server side of slowed / stopped time. Every non-player entity inside an active field only gets
 * some of its ticks (or none, when time is stopped), so it really runs in slow motion.
 * Players are frozen or slowed separately (their own client moves them).
 *
 * A "stop" field (Final Ride) covers the whole dimension and freezes everything except its owner,
 * including Sandevistan users.
 */
public final class TimeSlow {
    public record Zone(ServerPlayer owner, double radius, double slow, boolean stop) {}

    private static final Map<UUID, Zone> ZONES = new HashMap<>();
    /** Single entities held perfectly still (Jarona finisher / Last Jarona victims). */
    private static final java.util.Set<UUID> HELD = new java.util.HashSet<>();

    public static void hold(Entity e) {
        HELD.add(e.getUUID());
    }

    public static void release(Entity e) {
        HELD.remove(e.getUUID());
    }

    private TimeSlow() {}

    public static void set(ServerPlayer owner, double radius, double slow) {
        ZONES.put(owner.getUUID(), new Zone(owner, radius, slow, false));
    }

    public static void setStop(ServerPlayer owner) {
        ZONES.put(owner.getUUID(), new Zone(owner, 1.0E7, 1.0, true));
    }

    public static void remove(ServerPlayer owner) {
        ZONES.remove(owner.getUUID());
    }

    public static void clear() {
        ZONES.clear();
        HELD.clear();
    }

    public static Iterable<Zone> zones() {
        return ZONES.values();
    }

    /** Owner of a Sandevistan (slow, not stop) field. */
    public static boolean isOwner(Entity e) {
        Zone z = e instanceof Player ? ZONES.get(e.getUUID()) : null;
        return z != null && !z.stop;
    }

    /** True if someone else's time stop holds this player in place. */
    public static boolean isFrozen(Entity e) {
        if (ZONES.isEmpty()) return false;
        for (Zone z : ZONES.values()) {
            if (z.stop && z.owner != e && z.owner.level() == e.level()) return true;
        }
        return false;
    }

    /** Strongest slow affecting this spot (0 = none, 1 = stopped). */
    public static double slowAt(Entity e) {
        if (ZONES.isEmpty()) return 0;
        double slow = 0;
        boolean owner = isOwner(e);
        for (Zone z : ZONES.values()) {
            if (z.owner.level() != e.level() || !z.owner.isAlive()) continue;
            if (z.stop) {
                if (z.owner != e) return 1.0;
                continue;
            }
            if (owner) continue;
            if (e.distanceToSqr(z.owner) <= z.radius * z.radius) slow = Math.max(slow, z.slow);
        }
        return slow;
    }

    public static boolean shouldSkip(ServerLevel level, Entity e) {
        if (!HELD.isEmpty() && !(e instanceof Player) && HELD.contains(e.getUUID())) return true;
        if (ZONES.isEmpty() || e instanceof Player) return false;
        for (Entity passenger : e.getIndirectPassengers()) {
            if (passenger instanceof Player) return false;
        }
        double slow = slowAt(e);
        if (slow <= 0 || !SlowTick.skip(level.getGameTime(), slow)) return false;
        // Keep hurt cooldowns running at normal speed, so the (fast) user can hit at a normal rate.
        if (e instanceof LivingEntity le && le.invulnerableTime > 0) le.invulnerableTime--;
        return true;
    }
}
