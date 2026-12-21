package com.example.utilitypack.roaring;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** Everything about the Roaring that has to survive a restart. Kept in the overworld's data. */
public class RoaringData extends SavedData {
    /** NONE: nothing. SECRET: a Usurper has accepted, nobody knows. ACTIVE: the Roaring is on. ENDING: an ending is playing. CORRUPTED: the Usurper won. */
    public enum Phase { NONE, SECRET, ACTIVE, ENDING, CORRUPTED }

    public Phase phase = Phase.NONE;
    public UUID usurper;
    public String usurperName = "";
    public ResourceLocation fountainDim;
    public BlockPos fountain;
    public float progress;
    public boolean transformed, heraldSpawned, titans;
    /** 1 = the Usurper is winning, 2 = the survivors are winning. */
    public int ending;
    public int endingTick;

    public static RoaringData get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(RoaringData::load, RoaringData::new, "utilitypack_roaring");
    }

    static RoaringData load(CompoundTag t) {
        RoaringData d = new RoaringData();
        try {
            d.phase = Phase.valueOf(t.getString("Phase"));
        } catch (IllegalArgumentException e) {
            d.phase = Phase.NONE;
        }
        if (t.hasUUID("Usurper")) d.usurper = t.getUUID("Usurper");
        d.usurperName = t.getString("UsurperName");
        if (t.contains("FountainDim")) d.fountainDim = new ResourceLocation(t.getString("FountainDim"));
        if (t.contains("Fountain")) d.fountain = BlockPos.of(t.getLong("Fountain"));
        d.progress = t.getFloat("Progress");
        d.transformed = t.getBoolean("Transformed");
        d.heraldSpawned = t.getBoolean("Herald");
        d.titans = t.getBoolean("Titans");
        d.ending = t.getInt("Ending");
        d.endingTick = t.getInt("EndingTick");
        // an ending interrupted by a restart just finishes straight away
        if (d.phase == Phase.ENDING) d.endingTick = Math.max(d.endingTick, 100000);
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putString("Phase", phase.name());
        if (usurper != null) t.putUUID("Usurper", usurper);
        t.putString("UsurperName", usurperName);
        if (fountainDim != null) t.putString("FountainDim", fountainDim.toString());
        if (fountain != null) t.putLong("Fountain", fountain.asLong());
        t.putFloat("Progress", progress);
        t.putBoolean("Transformed", transformed);
        t.putBoolean("Herald", heraldSpawned);
        t.putBoolean("Titans", titans);
        t.putInt("Ending", ending);
        t.putInt("EndingTick", endingTick);
        return t;
    }

    public int stage() {
        if (phase != Phase.ACTIVE && phase != Phase.ENDING) return 0;
        if (progress < 15) return 1;
        if (progress < 40) return 2;
        if (progress < 75) return 3;
        return 4;
    }

    public void clear() {
        phase = Phase.NONE;
        usurper = null;
        usurperName = "";
        progress = 0;
        transformed = heraldSpawned = titans = false;
        ending = 0;
        endingTick = 0;
        setDirty();
    }
}
