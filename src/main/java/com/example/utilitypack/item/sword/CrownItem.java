package com.example.utilitypack.item.sword;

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

/** Cosmetic crown (no armor). Drawn by CrownLayer, aura particles from Swords. */
public class CrownItem extends ArmorItem {
    private final boolean solar;

    public CrownItem(boolean solar) {
        super(ModArmorMaterial.CROWN, Type.HELMET, new Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
        this.solar = solar;
    }

    public boolean solar() {
        return solar;
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal(solar ? "Worn by the one whose light remained." : "Worn by the one whose darkness remained.")
                .withStyle(solar ? ChatFormatting.GOLD : ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        lines.add(Component.literal("Cosmetic. Has its own aura.").withStyle(ChatFormatting.GRAY));
    }
}
