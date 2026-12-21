package com.example.utilitypack.block;

import com.example.utilitypack.core.Songs;
import com.example.utilitypack.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Song, radius (1..100) and volume of an Ambience Block. Synced to clients, who do the playing. */
public class AmbienceBlockEntity extends BlockEntity {
    public static final int MAX_RADIUS = 100;
    /** Ambience blocks loaded on this client. */
    public static final Set<AmbienceBlockEntity> CLIENT_LOADED = ConcurrentHashMap.newKeySet();

    private String song = "";
    private int radius = 16;
    private float volume = 1.0f;

    public AmbienceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.AMBIENCE_ENTITY.get(), pos, state);
    }

    public String song() { return song; }
    public int radius() { return radius; }
    public float volume() { return volume; }

    public void set(String song, int radius, float volume) {
        this.song = Songs.valid(song) ? song : "";
        this.radius = Mth.clamp(radius, 1, MAX_RADIUS);
        this.volume = Mth.clamp(volume, 0f, 1f);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        song = tag.getString("Song");
        radius = tag.contains("Radius") ? Mth.clamp(tag.getInt("Radius"), 1, MAX_RADIUS) : 16;
        volume = tag.contains("Volume") ? Mth.clamp(tag.getFloat("Volume"), 0f, 1f) : 1f;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Song", song);
        tag.putInt("Radius", radius);
        tag.putFloat("Volume", volume);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide()) CLIENT_LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        CLIENT_LOADED.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        CLIENT_LOADED.remove(this);
    }
}
