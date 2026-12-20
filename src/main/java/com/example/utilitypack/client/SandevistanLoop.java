package com.example.utilitypack.client;

import com.example.utilitypack.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;

/** The Sandevistan hum: loops on a running user, follows them, and stops when they switch it off. Everyone nearby hears it. */
public class SandevistanLoop extends AbstractTickableSoundInstance {
    private static final Map<Integer, SandevistanLoop> PLAYING = new HashMap<>();
    /** Starts just before the activation sound (about 1.25 s) finishes. */
    private static final int START_DELAY_TICKS = 20;

    private final int entityId;

    private SandevistanLoop(int entityId, Entity e) {
        super(ModSounds.SANDEVISTAN_LOOP.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.entityId = entityId;
        this.looping = true;
        this.delay = START_DELAY_TICKS;
        this.volume = 1.0f;
        this.pitch = 1.0f;
        this.x = e.getX();
        this.y = e.getY();
        this.z = e.getZ();
    }

    public static void start(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(entityId);
        if (e == null) return;
        SandevistanLoop old = PLAYING.get(entityId);
        if (old != null && !old.isStopped()) return;
        SandevistanLoop s = new SandevistanLoop(entityId, e);
        PLAYING.put(entityId, s);
        mc.getSoundManager().play(s);
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level == null ? null : mc.level.getEntity(entityId);
        if (e == null || e.isRemoved() || !ClientTimeSlow.isSlowOwner(e)) {
            PLAYING.remove(entityId, this);
            this.stop();
            return;
        }
        this.x = e.getX();
        this.y = e.getY();
        this.z = e.getZ();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
