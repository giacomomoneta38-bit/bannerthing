package com.example.utilitypack.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

import java.util.function.IntPredicate;

/** A sound that sits on an entity and stops by itself once `keep` says so. */
public class FollowSound extends AbstractTickableSoundInstance {
    private final int entityId;
    private final IntPredicate keep;

    public FollowSound(SoundEvent sound, Entity e, boolean loop, IntPredicate keep) {
        super(sound, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.entityId = e.getId();
        this.keep = keep;
        this.looping = loop;
        this.volume = 1.0f;
        this.x = e.getX();
        this.y = e.getY();
        this.z = e.getZ();
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level == null ? null : mc.level.getEntity(entityId);
        if (e == null || e.isRemoved() || !keep.test(entityId)) {
            stop();
            return;
        }
        x = e.getX();
        y = e.getY();
        z = e.getZ();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
