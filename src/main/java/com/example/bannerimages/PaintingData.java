package com.example.bannerimages;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Custom-image paintings are ordinary vanilla paintings: the item names a vanilla painting variant
 * of the right size (so placement, hitbox and survival checks are all vanilla) and carries the image id
 * in the entity's persistent data. A client renderer draws the image over the front.
 */
public final class PaintingData {
    private PaintingData() {}

    /** A painting size (in blocks) that exists in the game, and one variant that has it. */
    public record Size(int w, int h, ResourceLocation variant) {}

    /** Every painting size available (including modded variants), one entry per size. */
    public static List<Size> sizes() {
        Map<Long, Size> bySize = new TreeMap<>();
        for (Map.Entry<ResourceKey<PaintingVariant>, PaintingVariant> e : BuiltInRegistries.PAINTING_VARIANT.entrySet()) {
            int w = e.getValue().getWidth() / 16;
            int h = e.getValue().getHeight() / 16;
            if (w < 1 || h < 1) continue;
            ResourceLocation key = e.getKey().location();
            long k = w * 1000L + h;
            Size current = bySize.get(k);
            if (current == null || preferred(key, current.variant())) bySize.put(k, new Size(w, h, key));
        }
        return new ArrayList<>(bySize.values());
    }

    public static Optional<Size> find(int w, int h) {
        return sizes().stream().filter(s -> s.w() == w && s.h() == h).findFirst();
    }

    /** The size whose shape is closest to the image's; among equals, the bigger one. */
    public static Size auto(int imageW, int imageH) {
        double aspect = (double) imageW / imageH;
        return sizes().stream()
                .min(Comparator
                        .comparingDouble((Size s) -> Math.abs(Math.log(aspect / ((double) s.w() / s.h()))))
                        .thenComparing(Comparator.comparingInt((Size s) -> s.w() * s.h()).reversed()))
                .orElseThrow();
    }

    public static String describeSizes() {
        StringBuilder sb = new StringBuilder();
        for (Size s : sizes()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(s.w()).append('x').append(s.h());
        }
        return sb.toString();
    }

    public static ItemStack createItem(String imageId, ResourceLocation variant) {
        ItemStack stack = new ItemStack(Items.PAINTING);
        CompoundTag entityTag = stack.getOrCreateTagElement("EntityTag");
        entityTag.putString("variant", variant.toString());
        CompoundTag forgeData = new CompoundTag();
        forgeData.putString(BannerData.KEY, imageId);
        entityTag.put("ForgeData", forgeData);

        stack.setHoverName(Component.literal("Custom Painting").withStyle(s -> s.withItalic(false)));
        CompoundTag display = stack.getOrCreateTagElement("display");
        ListTag lore = new ListTag();
        lore.add(StringTag.valueOf(Component.Serializer.toJson(
                Component.literal("Image " + imageId.substring(0, 8)).withStyle(ChatFormatting.GRAY)
                        .withStyle(s -> s.withItalic(false)))));
        display.put("Lore", lore);
        return stack;
    }

    private static boolean preferred(ResourceLocation a, ResourceLocation b) {
        boolean aVanilla = a.getNamespace().equals("minecraft");
        boolean bVanilla = b.getNamespace().equals("minecraft");
        if (aVanilla != bVanilla) return aVanilla;
        return a.toString().compareTo(b.toString()) < 0;
    }
}
