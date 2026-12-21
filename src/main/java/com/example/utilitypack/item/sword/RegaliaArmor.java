package com.example.utilitypack.item.sword;

import com.example.utilitypack.item.ModArmorMaterial;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Dawnguard (Dawnwalker's armor) and Duskborne (Nightfall's). Netherite-grade; the full set has a bonus. */
public class RegaliaArmor extends ArmorItem {
    public RegaliaArmor(ModArmorMaterial material, Type type) {
        super(material, type, new Properties().fireResistant().rarity(Rarity.EPIC));
    }

    public boolean dawn() {
        return getMaterial() == ModArmorMaterial.DAWNGUARD;
    }

    /** 1 = full Dawnguard, 2 = full Duskborne, 0 = neither. */
    public static int fullSet(Player p) {
        int dawn = 0, night = 0;
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (p.getItemBySlot(s).getItem() instanceof RegaliaArmor r) {
                if (r.dawn()) dawn++;
                else night++;
            }
        }
        return dawn == 4 ? 1 : night == 4 ? 2 : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        if (dawn()) {
            lines.add(Component.literal("Full set - Radiance:").withStyle(ChatFormatting.GOLD));
            lines.add(Component.literal(" Dawnwalker charges 50% faster").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal(" Immune to Blindness and Darkness").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal(" Sunrise never weakens from spamming").withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.literal("Full set - Umbral Veil:").withStyle(ChatFormatting.DARK_PURPLE));
            lines.add(Component.literal(" Nightfall gains Entropy 50% faster").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal(" Immune to Wither and Darkness, see in the dark").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal(" Nightfall hits heal you for 10%").withStyle(ChatFormatting.GRAY));
        }
    }
}
