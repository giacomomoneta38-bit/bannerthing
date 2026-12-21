package com.example.utilitypack.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Rocket Boots: hold jump in mid-air to fire the jets. Can't be enchanted. */
public class RocketBootsItem extends ArmorItem {
    public RocketBootsItem(Properties props) {
        super(ModArmorMaterial.ROCKET, Type.BOOTS, props);
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public int getEnchantmentValue() {
        return 0;
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return false;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, net.minecraft.world.item.enchantment.Enchantment ench) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Hold jump in mid-air to fire the jets").withStyle(ChatFormatting.GOLD));
        tip.add(Component.literal("They spool up slowly, and run dry after a while").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Refuel by standing on the ground").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Can't be enchanted").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
