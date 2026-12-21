package com.example.utilitypack.client;

import com.example.utilitypack.core.SlowTick;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/**
 * Client half of the slowed time.
 * - Mobs are moved by the server (which already skips their ticks) and drawn smoothly from its updates.
 * - Things the client simulates itself (arrows, items, falling blocks, particles) skip the same share of
 *   client ticks, and are drawn with a stretched partial tick so they glide instead of stutter.
 */
public final class ClientTimeSlow {
    private record Zone(double radius, double slow, boolean stop) {}

    private static final Map<Integer, Zone> ZONES = new HashMap<>();
    /** entity id -> {last tick it really moved, ticks until it moves again} */
    private static final Map<Integer, long[]> LAST = new HashMap<>();
    private static long counter;
    private static long particleLast = -1;
    private static int particleGap = 1;

    private ClientTimeSlow() {}

    public static void setZone(int entityId, boolean active, double radius, double slow, boolean stop) {
        if (entityId < 0) {
            ZONES.clear();
            return;
        }
        if (active) ZONES.put(entityId, new Zone(radius, slow, stop));
        else ZONES.remove(entityId);
    }

    public static void clear() {
        ZONES.clear();
        LAST.clear();
        particleLast = -1;
    }

    public static Iterable<Integer> owners() {
        return ZONES.keySet();
    }

    public static boolean isOwner(Entity e) {
        return e != null && ZONES.containsKey(e.getId());
    }

    /** Owner of a Sandevistan field (not a time stop). */
    public static boolean isSlowOwner(Entity e) {
        if (e == null) return false;
        Zone z = ZONES.get(e.getId());
        return z != null && !z.stop;
    }

    /** Someone else's time stop is holding this entity. */
    public static boolean frozen(Entity e) {
        for (Map.Entry<Integer, Zone> en : ZONES.entrySet()) {
            if (en.getValue().stop && en.getKey() != e.getId()) return true;
        }
        return false;
    }

    public static long counter() {
        return counter;
    }

    /** Start of every client tick. */
    public static void tick() {
        counter++;
        if ((counter & 127) == 0) LAST.values().removeIf(r -> counter - r[0] > 400);
    }

    /**
     * Strongest slow at this entity (1 = stopped). Sandevistan owners aren't slowed by Sandevistan
     * fields unless includeOwner; a time stop catches everyone but its own owner.
     */
    private static double slowAt(Entity e, boolean includeOwner) {
        if (ZONES.isEmpty()) return 0;
        boolean slowOwner = isSlowOwner(e);
        Level level = e.level();
        double slow = 0;
        for (Map.Entry<Integer, Zone> en : ZONES.entrySet()) {
            Zone z = en.getValue();
            if (z.stop) {
                if (en.getKey() != e.getId() || includeOwner) return 1.0;
                continue;
            }
            if (slowOwner && !includeOwner) continue;
            Entity c = level.getEntity(en.getKey());
            if (c == null) continue;
            if (c == e || e.distanceToSqr(c) <= z.radius * z.radius) slow = Math.max(slow, z.slow);
        }
        return slow;
    }

    /** How slowed the world is around the local player (0 = not at all). */
    public static double localSlow() {
        Player p = Minecraft.getInstance().player;
        return p == null ? 0 : slowAt(p, true);
    }

    // ------------------------------------------------------------------ called from mixins

    public static boolean shouldSkip(Entity e) {
        // during a Jarona cinematic you're held still
        if (Cinematics.active() && e == Minecraft.getInstance().player) {
            e.setOldPosAndRot();
            return true;
        }
        if (ZONES.isEmpty()) return false;
        // Time stop: everything except its owner freezes, including you and other players.
        if (frozen(e)) {
            e.setOldPosAndRot(); // no in-between drawing, so frozen things sit perfectly still
            LAST.remove(e.getId());
            return true;
        }
        if (e instanceof LivingEntity) return false;
        for (Entity passenger : e.getIndirectPassengers()) {
            if (passenger instanceof Player) return false;
        }
        double slow = slowAt(e, false);
        if (slow <= 0) {
            LAST.remove(e.getId());
            return false;
        }
        if (SlowTick.skip(counter, slow)) return true;
        LAST.put(e.getId(), new long[]{counter, SlowTick.gapAfter(counter, slow)});
        return false;
    }

    public static float partial(Entity e, float partial) {
        if (LAST.isEmpty()) return partial;
        long[] r = LAST.get(e.getId());
        return r == null ? partial : SlowTick.stretch(r[0], (int) r[1], counter, partial);
    }

    private static boolean particlesFrozen;

    public static boolean skipParticles() {
        double slow = localSlow();
        particlesFrozen = slow >= 1.0;
        if (slow <= 0) {
            particleLast = -1;
            return false;
        }
        if (SlowTick.skip(counter, slow)) return true;
        particleLast = counter;
        particleGap = SlowTick.gapAfter(counter, slow);
        return false;
    }

    public static float particlePartial(float partial) {
        if (particlesFrozen) return 1f;
        return particleLast < 0 ? partial : SlowTick.stretch(particleLast, particleGap, counter, partial);
    }
}
