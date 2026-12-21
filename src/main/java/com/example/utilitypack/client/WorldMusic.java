package com.example.utilitypack.client;

import com.example.utilitypack.block.AmbienceBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;

/**
 * Background songs that fade in and out: boss music during Ender Dragon / Wither fights, and the
 * Ambience Block's song while you're inside its radius. Boss music wins over ambience; Juggernaut
 * music and cinematics pause both. Vanilla music is held off while either plays.
 */
public final class WorldMusic {
    private static String dragonSong = "", witherSong = "";
    private static Fading current;
    private static int scan;
    private static String wanted = "";
    private static float wantedVolume = 1f;

    private WorldMusic() {}

    public static void bossSongs(String dragon, String wither) {
        dragonSong = dragon;
        witherSong = wither;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            stopNow();
            return;
        }
        if (--scan <= 0) {
            scan = 10;
            pick(mc, p);
        }
        String want = Cinematics.active() || JuggernautClient.musicPlaying() ? "" : wanted;
        if (current != null && (!current.id.equals(want) || !mc.getSoundManager().isActive(current))) {
            if (!mc.getSoundManager().isActive(current)) current = null; // was cut (a cinematic stopped everything)
            else current.fadeOut();
        }
        if (current != null && current.fading && current.isStopped()) current = null;
        if (current == null && !want.isEmpty()) {
            ResourceLocation id = ResourceLocation.tryParse(want);
            if (id != null) {
                current = new Fading(want, id, wantedVolume);
                mc.getSoundManager().play(current);
            }
        }
        if (current != null) {
            current.max = wantedVolume;
            mc.getMusicManager().stopPlaying();
        }
    }

    /** Decide what should play: a nearby boss first, then the loudest Ambience Block you're inside. */
    private static void pick(Minecraft mc, LocalPlayer p) {
        String boss = "";
        double best = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!e.isAlive()) continue;
            double d = e.distanceToSqr(p);
            if (e instanceof EnderDragon && d < 256 * 256 && d < best && !dragonSong.isEmpty()) {
                best = d;
                boss = dragonSong;
            } else if (e instanceof WitherBoss && d < 80 * 80 && d < best && !witherSong.isEmpty()) {
                best = d;
                boss = witherSong;
            }
        }
        if (!boss.isEmpty()) {
            wanted = boss;
            wantedVolume = 1f;
            return;
        }
        String song = "";
        float vol = 1f;
        double closest = Double.MAX_VALUE;
        for (AmbienceBlockEntity be : AmbienceBlockEntity.CLIENT_LOADED) {
            if (be.isRemoved() || be.getLevel() != mc.level || be.song().isEmpty()) continue;
            double d = be.getBlockPos().getCenter().distanceToSqr(p.position());
            if (d <= (double) be.radius() * be.radius() && d < closest) {
                closest = d;
                song = be.song();
                vol = be.volume();
            }
        }
        wanted = song;
        wantedVolume = vol;
    }

    public static void stopNow() {
        if (current != null) Minecraft.getInstance().getSoundManager().stop(current);
        current = null;
        wanted = "";
    }

    /** A looping song that fades in, and fades out when asked. */
    private static final class Fading extends AbstractTickableSoundInstance {
        final String id;
        float level;
        float max;
        boolean fading;

        Fading(String key, ResourceLocation id, float max) {
            super(SoundEvent.createVariableRangeEvent(id), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            this.id = key;
            this.max = max;
            this.looping = true;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.volume = 0.001f;
        }

        void fadeOut() {
            fading = true;
        }

        @Override
        public void tick() {
            level = fading ? level - 0.04f : Math.min(1f, level + 0.04f); // ~1.25 s fades
            if (level <= 0f && fading) {
                stop();
                return;
            }
            volume = Math.max(0.001f, level * max);
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }
}
