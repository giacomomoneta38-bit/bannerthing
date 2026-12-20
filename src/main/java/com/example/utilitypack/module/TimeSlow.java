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
 * Server side of the slowed time. Every entity (mob, arrow, item, falling block, TNT...) inside an
 * active field only gets some of its ticks, so it really runs in slow motion: movement, AI, attack
 * timers, fuses, gravity, all of it. Players are left alone here (their own client moves them);
 * Overclock slows them through movement speed instead.
 *
 * Called from ServerLevelMixin for every entity tick.
 */
public final class TimeSlow {
    public record Zone(ServerPlayer owner, double radius, double slow) {}

    private static final Map<UUID, Zone> ZONES = new HashMap<>();

    private TimeSlow() {}

    public static void set(ServerPlayer owner, double radius, double slow) {
        ZONES.put(owner.getUUID(), new Zone(owner, radius, slow));
    }

    public static void remove(ServerPlayer owner) {
        ZONES.remove(owner.getUUID());
    }

    public static void clear() {
        ZONES.clear();
    }

    public static Iterable<Zone> zones() {
        return ZONES.values();
    }

    public static boolean isOwner(Entity e) {
        return e instanceof Player && ZONES.containsKey(e.getUUID());
    }

    /** Strongest slow affecting this spot (0 = none). Owners are never slowed. */
    public static double slowAt(Entity e) {
        if (ZONES.isEmpty() || isOwner(e)) return 0;
        double slow = 0;
        for (Zone z : ZONES.values()) {
            if (z.owner.level() != e.level() || !z.owner.isAlive()) continue;
            if (e.distanceToSqr(z.owner) <= z.radius * z.radius) slow = Math.max(slow, z.slow);
        }
        return slow;
    }

    public static boolean shouldSkip(ServerLevel level, Entity e) {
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
