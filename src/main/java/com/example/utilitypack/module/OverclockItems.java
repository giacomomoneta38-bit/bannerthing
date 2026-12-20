package com.example.utilitypack.module;

import com.example.utilitypack.core.Grades;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The implant and the syringe are ordinary vanilla items carrying a tag, so a vanilla client
 * can hold them. The resource pack gives them their looks through CustomModelData.
 */
public final class OverclockItems {
    public static final int CMD_IMPLANT = 7001;
    public static final int CMD_SYRINGE = 7002;
    public static final String TAG = "UtilityPack";

    private OverclockItems() {}

    public static ItemStack implant(int grade) {
        int g = Math.max(Grades.MIN_GRADE, Math.min(Grades.MAX_GRADE, grade));
        Grades.Stats st = Grades.of(g);
        ItemStack stack = new ItemStack(Items.CARVED_PUMPKIN);
        CompoundTag root = stack.getOrCreateTag();
        root.putInt("CustomModelData", CMD_IMPLANT);
        CompoundTag mine = new CompoundTag();
        mine.putString("Type", "implant");
        mine.putInt("Grade", g);
        root.put(TAG, mine);
        stack.setHoverName(Component.literal("Sandevistan " + st.label())
                .withStyle(s -> s.withItalic(false).withColor(ChatFormatting.AQUA)));
        lore(stack,
                line("Spinal operating system.", ChatFormatting.GRAY),
                line("Wear it on your head slot.", ChatFormatting.DARK_GRAY),
                line("Speed +" + Math.round(st.speedBonus() * 100) + "%  Slow field " + (int) st.radius() + "m",
                        ChatFormatting.DARK_AQUA));
        return stack;
    }

    public static ItemStack syringe(int count) {
        ItemStack stack = new ItemStack(Items.ECHO_SHARD, Math.max(1, count));
        applySyringeTag(stack);
        return stack;
    }

    /** Same tag the crafting recipe writes. */
    public static void applySyringeTag(ItemStack stack) {
        CompoundTag root = stack.getOrCreateTag();
        root.putInt("CustomModelData", CMD_SYRINGE);
        CompoundTag mine = new CompoundTag();
        mine.putString("Type", "syringe");
        root.put(TAG, mine);
        stack.setHoverName(Component.literal("Suspicious Syringe")
                .withStyle(s -> s.withItalic(false).withColor(ChatFormatting.LIGHT_PURPLE)));
        lore(stack,
                line("Do not ask what is in it.", ChatFormatting.GRAY),
                line("Right-click to inject.", ChatFormatting.DARK_GRAY));
    }

    public static int implantGrade(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(Items.CARVED_PUMPKIN)) return 0;
        CompoundTag tag = stack.getTagElement(TAG);
        if (tag == null || !"implant".equals(tag.getString("Type"))) return 0;
        return Math.max(Grades.MIN_GRADE, Math.min(Grades.MAX_GRADE, tag.getInt("Grade")));
    }

    public static boolean isSyringe(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(Items.ECHO_SHARD)) return false;
        CompoundTag tag = stack.getTagElement(TAG);
        return tag != null && "syringe".equals(tag.getString("Type"));
    }

    private static Component line(String text, ChatFormatting color) {
        return Component.literal(text).withStyle(s -> s.withItalic(false).withColor(color));
    }

    private static void lore(ItemStack stack, Component... lines) {
        ListTag list = new ListTag();
        for (Component c : lines) list.add(StringTag.valueOf(Component.Serializer.toJson(c)));
        stack.getOrCreateTagElement("display").put("Lore", list);
    }
}
