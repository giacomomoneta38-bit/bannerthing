package com.example.bannerimages;

import com.example.bannerimages.net.BannerNetwork;
import com.example.bannerimages.net.BedImagePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.network.PacketDistributor;

/**
 * Custom beds: the image id is kept in both halves' persistent data (Forge's "ForgeData",
 * like banners). Vanilla doesn't send a bed's data to clients, so the server tells them with
 * BedImagePacket when a bed is placed and when a player starts seeing a chunk.
 */
public final class BedData {
    public static final String KEY = BannerData.KEY;

    private BedData() {}

    public static ItemStack createItem(String id) {
        ItemStack stack = new ItemStack(Items.WHITE_BED);
        apply(stack, id);
        return stack;
    }

    public static void apply(ItemStack stack, String id) {
        CompoundTag blockEntityTag = stack.getOrCreateTagElement("BlockEntityTag");
        CompoundTag forgeData = blockEntityTag.getCompound("ForgeData");
        forgeData.putString(KEY, id);
        blockEntityTag.put("ForgeData", forgeData);
        stack.setHoverName(Component.literal("Custom Bed").withStyle(s -> s.withItalic(false)));
        CompoundTag display = stack.getOrCreateTagElement("display");
        ListTag lore = new ListTag();
        lore.add(StringTag.valueOf(Component.Serializer.toJson(
                Component.literal("Image " + id.substring(0, 8)).withStyle(ChatFormatting.GRAY)
                        .withStyle(s -> s.withItalic(false)))));
        display.put("Lore", lore);
    }

    /** The other half of the bed at pos (or null). */
    public static BlockPos otherHalf(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BedBlock)) return null;
        return pos.relative(BedBlock.getConnectedDirection(state));
    }

    /** The image on the bed at pos, looking at both halves. */
    public static String idAt(Level level, BlockPos pos) {
        String id = idOf(level.getBlockEntity(pos));
        if (!id.isEmpty()) return id;
        BlockPos other = otherHalf(level, pos);
        return other == null ? "" : idOf(level.getBlockEntity(other));
    }

    private static String idOf(BlockEntity be) {
        return be instanceof BedBlockEntity ? be.getPersistentData().getString(KEY) : "";
    }

    /** After placing: copy the id to both halves and tell everyone who can see it. */
    public static void placed(ServerLevel level, BlockPos pos) {
        BlockPos other = otherHalf(level, pos);
        String id = idAt(level, pos);
        for (BlockPos p : other == null ? new BlockPos[]{pos} : new BlockPos[]{pos, other}) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof BedBlockEntity) {
                if (!id.isEmpty()) {
                    be.getPersistentData().putString(KEY, id);
                    be.setChanged();
                }
                send(level, p, id); // "" also clears anything a client remembered for this spot
            }
        }
    }

    public static void send(ServerLevel level, BlockPos pos, String id) {
        BannerNetwork.CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> level.getChunkAt(pos)),
                new BedImagePacket(pos, id));
    }

    /** A player started seeing this chunk: tell them about its custom beds. */
    public static void sendChunk(net.minecraft.server.level.ServerPlayer player, LevelChunk chunk) {
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            String id = idOf(be);
            if (!id.isEmpty()) {
                BannerNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BedImagePacket(be.getBlockPos(), id));
            }
        }
    }
}
