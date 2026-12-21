package com.example.utilitypack.module;

import com.example.utilitypack.entity.StaffBolt;
import com.example.utilitypack.net.Net;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Running state for the Graviton (held + thrown things), Grapple (pulls) and Meteor (warning circles). */
public class FunStaffs {
    public static final int HOLD_MAX = 80; // 4 s

    private record Hold(int entityId, long start) {}
    private record Thrown(UUID thrower, int entityId, long until) {}
    private record Pull(Vec3 anchor, long until) {}
    private record Warning(ServerLevel level, Vec3 pos, long until) {}

    private static final Map<UUID, Hold> HOLDS = new HashMap<>();
    private static final List<Thrown> THROWN = new ArrayList<>();
    private static final Map<UUID, Pull> PULLS = new HashMap<>();
    private static final List<Warning> WARNINGS = new ArrayList<>();

    // ------------------------------------------------------------------ Graviton

    public static boolean holding(ServerPlayer p) {
        return HOLDS.containsKey(p.getUUID());
    }

    public static void grab(ServerPlayer p, LivingEntity e) {
        HOLDS.put(p.getUUID(), new Hold(e.getId(), p.level().getGameTime()));
        p.serverLevel().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 0.6f);
    }

    /** Throw whatever you're holding where you look. */
    public static void hurl(ServerPlayer p) {
        Hold h = HOLDS.remove(p.getUUID());
        if (h == null) return;
        Entity e = p.serverLevel().getEntity(h.entityId());
        if (e == null) return;
        e.setDeltaMovement(p.getLookAngle().scale(2.0).add(0, 0.25, 0));
        e.hurtMarked = true;
        e.fallDistance = 0;
        THROWN.add(new Thrown(p.getUUID(), e.getId(), p.level().getGameTime() + 40));
        p.serverLevel().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.6f);
        p.serverLevel().sendParticles(ParticleTypes.SONIC_BOOM, e.getX(), e.getY(0.5), e.getZ(), 1, 0, 0, 0, 0);
    }

    private static void tickHold(ServerPlayer p) {
        Hold h = HOLDS.get(p.getUUID());
        if (h == null) return;
        ServerLevel l = p.serverLevel();
        Entity e = l.getEntity(h.entityId());
        if (e == null || !e.isAlive() || e.distanceToSqr(p) > 20 * 20 || l.getGameTime() - h.start() > HOLD_MAX) {
            HOLDS.remove(p.getUUID()); // let go
            return;
        }
        Vec3 target = p.getEyePosition().add(p.getLookAngle().scale(3.5)).subtract(0, e.getBbHeight() / 2, 0);
        Vec3 v = target.subtract(e.position()).scale(0.35);
        e.setDeltaMovement(v);
        e.hurtMarked = true;
        e.fallDistance = 0;
        if (l.getGameTime() % 2 == 0) {
            double a = l.getGameTime() * 0.4;
            for (int i = 0; i < 3; i++) {
                double b = a + i * Math.PI * 2 / 3;
                l.sendParticles(ParticleTypes.REVERSE_PORTAL, e.getX() + Math.cos(b) * e.getBbWidth(), e.getY(0.5), e.getZ() + Math.sin(b) * e.getBbWidth(), 1, 0, 0.05, 0, 0);
            }
            l.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY(), e.getZ(), 1, 0.3, 0, 0.3, 0);
        }
    }

    private static void tickThrown(long now, net.minecraft.server.MinecraftServer server) {
        if (THROWN.isEmpty()) return;
        THROWN.removeIf(t -> {
            if (now > t.until()) return true;
            Entity e = null;
            for (ServerLevel l : server.getAllLevels()) if ((e = l.getEntity(t.entityId())) != null) break;
            if (!(e instanceof LivingEntity le) || !le.isAlive()) return true;
            boolean wall = le.horizontalCollision;
            boolean ground = le.onGround() && now > t.until() - 36; // ignore the ground for the first 4 ticks
            if (wall || ground) {
                ServerPlayer thrower = server.getPlayerList().getPlayer(t.thrower());
                float dmg = wall ? 6f : 4f; // 3 hearts into a wall, 2 into the ground
                le.hurt(thrower == null ? le.damageSources().flyIntoWall() : le.damageSources().playerAttack(thrower), dmg);
                le.fallDistance = 0;
                ServerLevel l = (ServerLevel) le.level();
                l.sendParticles(ParticleTypes.EXPLOSION, le.getX(), le.getY(0.5), le.getZ(), 1, 0, 0, 0, 0);
                l.playSound(null, le.getX(), le.getY(), le.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, 0.8f);
                return true;
            }
            return false;
        });
    }

    // ------------------------------------------------------------------ Grapple

    /** The hook bit into a block: reel the owner in. Sneak to let go. */
    public static void anchor(ServerPlayer p, Vec3 at) {
        Vec3 from = p.position().add(0, 1, 0);
        Vec3 d = at.subtract(from);
        double dist = d.length();
        if (dist < 1.5) return;
        Vec3 dir = d.normalize();
        int ticks = (int) Math.ceil(dist / 1.25) + 1;
        Net.toPlayer(p, new Net.Dash((float) dir.x, (float) dir.y, (float) dir.z, 1.25f, ticks, false));
        PULLS.put(p.getUUID(), new Pull(at, p.level().getGameTime() + ticks));
        p.serverLevel().playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1f, 0.7f);
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1f, 1.2f);
    }

    private static void tickPull(ServerPlayer p) {
        Pull pull = PULLS.get(p.getUUID());
        if (pull == null) return;
        p.fallDistance = 0;
        if (p.isShiftKeyDown() || p.level().getGameTime() > pull.until()) {
            if (p.isShiftKeyDown()) Net.toPlayer(p, new Net.Dash(0, 0, 0, 0, 0, false));
            PULLS.remove(p.getUUID());
            return;
        }
        if (p.level().getGameTime() % 2 == 0) StaffBolt.ropeLine(p.serverLevel(), p.position().add(0, 1.2, 0), pull.anchor());
    }

    // ------------------------------------------------------------------ Meteor warning circles

    public static void warn(ServerLevel l, Vec3 pos, int ticks) {
        WARNINGS.add(new Warning(l, pos, l.getGameTime() + ticks));
    }

    private static void tickWarnings() {
        WARNINGS.removeIf(w -> {
            long now = w.level().getGameTime();
            if (now > w.until()) return true;
            if (now % 3 == 0) {
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI / 12;
                    w.level().sendParticles(ParticleTypes.FLAME, w.pos().x + Math.cos(a) * 4.5, w.pos().y + 0.1, w.pos().z + Math.sin(a) * 4.5, 1, 0, 0, 0, 0);
                }
                w.level().sendParticles(ParticleTypes.SMALL_FLAME, w.pos().x, w.pos().y + 0.1, w.pos().z, 4, 1.5, 0, 1.5, 0);
            }
            return false;
        });
    }

    // ------------------------------------------------------------------ upkeep

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        tickHold(p);
        tickPull(p);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tickThrown(event.getServer().overworld().getGameTime(), event.getServer());
        tickWarnings();
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        HOLDS.remove(event.getEntity().getUUID());
        PULLS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        HOLDS.clear();
        THROWN.clear();
        PULLS.clear();
        WARNINGS.clear();
    }
}
