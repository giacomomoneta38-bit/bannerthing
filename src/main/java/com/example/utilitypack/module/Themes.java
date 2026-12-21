package com.example.utilitypack.module;

import com.example.utilitypack.net.Net;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Songs that play from a player and follow them (everyone nearby hears them). One song per player.
 * Some items' modes last exactly as long as their song (Bully rage, Salesman [BIG]).
 */
public class Themes {
    /** id is what goes over the network; ticks 0 = loops until stopped. */
    public enum Track {
        NONE(0, 0),
        BULLY_AMBIENCE(1, 0),
        BULLY_RAGE(2, 1623),      // 81.1 s
        GENIUS(3, 922),           // 46.1 s
        GENIUS_2(4, 1323),        // 66.1 s
        SALESMAN(5, 1347),        // 67.3 s
        SALESMAN_BIG(6, 2847);    // 142.3 s

        public final int id;
        public final int ticks;

        Track(int id, int ticks) {
            this.id = id;
            this.ticks = ticks;
        }

        public static Track byId(int id) {
            for (Track t : values()) if (t.id == id) return t;
            return NONE;
        }
    }

    private record Playing(Track track, long end) {}

    private static final Map<UUID, Playing> PLAYING = new HashMap<>();

    public static Track current(ServerPlayer p) {
        Playing pl = PLAYING.get(p.getUUID());
        return pl == null ? Track.NONE : pl.track();
    }

    public static void play(ServerPlayer p, Track t) {
        if (t == Track.NONE) {
            stop(p);
            return;
        }
        long end = t.ticks > 0 ? p.level().getGameTime() + t.ticks : Long.MAX_VALUE;
        PLAYING.put(p.getUUID(), new Playing(t, end));
        Net.toLevel(p, new Net.Music(p.getId(), (byte) t.id));
    }

    public static void stop(ServerPlayer p) {
        if (PLAYING.remove(p.getUUID()) != null) Net.toLevel(p, new Net.Music(p.getId(), (byte) 0));
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        Playing pl = PLAYING.get(p.getUUID());
        if (pl != null && p.level().getGameTime() >= pl.end()) stop(p);
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        for (Map.Entry<UUID, Playing> en : PLAYING.entrySet()) {
            ServerPlayer o = p.server.getPlayerList().getPlayer(en.getKey());
            if (o != null && o.level() == p.level()) Net.toPlayer(p, new Net.Music(o.getId(), (byte) en.getValue().track().id));
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) stop(p);
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) stop(p);
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) stop(p);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        PLAYING.clear();
    }
}
