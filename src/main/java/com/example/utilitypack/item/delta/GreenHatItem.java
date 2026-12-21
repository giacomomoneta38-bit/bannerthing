package com.example.utilitypack.item.delta;

import com.example.utilitypack.item.ModArmorMaterial;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The Green Hat: a soft pointed hat. Heal Prayer for you and friends nearby, and you turn monochrome. */
public class GreenHatItem extends ArmorItem {
    public GreenHatItem() {
        super(ModArmorMaterial.GREEN_HAT, Type.HELMET, new Properties().rarity(Rarity.RARE));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("Heal Prayer: every 8 s you and players").withStyle(ChatFormatting.GREEN));
        lines.add(Component.literal("within 6 blocks heal half a heart").withStyle(ChatFormatting.GREEN));
        lines.add(Component.literal("Your colours fade to grey while you wear it").withStyle(ChatFormatting.GRAY));
    }
}
