package com.example.bannerimages;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Where the image id lives. It is stored under Forge's "ForgeData" compound inside the
 * banner's normal "BlockEntityTag", so vanilla places it into the banner block entity's
 * persistent data, saves it with the world and syncs it to clients.
 */
public final class BannerData {
    /** Key inside ForgeData / BlockEntity#getPersistentData(). */
    public static final String KEY = "BannerImage";

    private BannerData() {}

    public static ItemStack createItem(String id) {
        ItemStack stack = new ItemStack(Items.WHITE_BANNER);
        apply(stack, id);
        return stack;
    }

    public static void apply(ItemStack stack, String id) {
        CompoundTag blockEntityTag = stack.getOrCreateTagElement("BlockEntityTag");
        CompoundTag forgeData = blockEntityTag.getCompound("ForgeData");
        forgeData.putString(KEY, id);
        blockEntityTag.put("ForgeData", forgeData);

        stack.setHoverName(Component.literal("Custom Banner").withStyle(s -> s.withItalic(false)));
        CompoundTag display = stack.getOrCreateTagElement("display");
        ListTag lore = new ListTag();
        lore.add(StringTag.valueOf(Component.Serializer.toJson(
                Component.literal("Image " + id.substring(0, 8)).withStyle(ChatFormatting.GRAY)
                        .withStyle(s -> s.withItalic(false)))));
        display.put("Lore", lore);
    }
}
