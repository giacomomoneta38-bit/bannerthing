package com.example.utilitypack.client;

import com.example.utilitypack.module.Themes;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;

/** Plays each player's song (Bully / Genius / Salesman) from their position. */
public final class MusicClient {
    private static final Map<Integer, Integer> TRACKS = new HashMap<>();
    private static final Map<Integer, FollowSound> PLAYING = new HashMap<>();

    private MusicClient() {}

    private static SoundEvent sound(Themes.Track t) {
        return switch (t) {
            case BULLY_AMBIENCE -> ModSounds.BULLY_AMBIENCE.get();
            case BULLY_RAGE -> ModSounds.BULLY_RAGE_THEME.get();
            case GENIUS -> ModSounds.GENIUS_THEME.get();
            case GENIUS_2 -> ModSounds.GENIUS_THEME_2.get();
            case SALESMAN -> ModSounds.SALESMAN_THEME.get();
            case SALESMAN_BIG -> ModSounds.SALESMAN_BIG_THEME.get();
            default -> null;
        };
    }

    public static void set(int entityId, int track) {
        Minecraft mc = Minecraft.getInstance();
        FollowSound old = PLAYING.remove(entityId);
        if (old != null) mc.getSoundManager().stop(old);
        if (track <= 0) {
            TRACKS.remove(entityId);
            return;
        }
        TRACKS.put(entityId, track);
        start(entityId, track);
    }

    private static void start(int entityId, int track) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(entityId);
        Themes.Track t = Themes.Track.byId(track);
        SoundEvent s = sound(t);
        if (e == null || s == null) return;
        FollowSound fs = new FollowSound(s, e, t.ticks == 0, id -> TRACKS.getOrDefault(id, 0) == track);
        PLAYING.put(entityId, fs);
        mc.getSoundManager().play(fs);
    }

    /** After a cinematic cut every sound: start the songs again. */
    public static void restart() {
        for (Map.Entry<Integer, Integer> en : TRACKS.entrySet()) start(en.getKey(), en.getValue());
    }

    public static void clear() {
        TRACKS.clear();
        PLAYING.clear();
    }
}
