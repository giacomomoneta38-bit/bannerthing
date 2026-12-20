package com.example.utilitypack.client;

import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

/** Plays another sound lower, for the slowed world. Only used for one-shot (non-looping, non-ticking) sounds. */
public class PitchedSound implements SoundInstance {
    private final SoundInstance d;
    private final float factor;

    public PitchedSound(SoundInstance delegate, float factor) {
        this.d = delegate;
        this.factor = factor;
    }

    @Override public ResourceLocation getLocation() { return d.getLocation(); }
    @Nullable @Override public WeighedSoundEvents resolve(SoundManager m) { return d.resolve(m); }
    @Override public Sound getSound() { return d.getSound(); }
    @Override public SoundSource getSource() { return d.getSource(); }
    @Override public boolean isLooping() { return d.isLooping(); }
    @Override public boolean isRelative() { return d.isRelative(); }
    @Override public int getDelay() { return d.getDelay(); }
    @Override public float getVolume() { return d.getVolume(); }
    @Override public float getPitch() { return d.getPitch() * factor; }
    @Override public double getX() { return d.getX(); }
    @Override public double getY() { return d.getY(); }
    @Override public double getZ() { return d.getZ(); }
    @Override public Attenuation getAttenuation() { return d.getAttenuation(); }
    @Override public boolean canStartSilent() { return d.canStartSilent(); }
    @Override public boolean canPlaySound() { return d.canPlaySound(); }

    // Forge hook; no @Override so this still compiles if the signature ever differs
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary lib, Sound sound, boolean looping) {
        return d.getStream(lib, sound, looping);
    }
}
