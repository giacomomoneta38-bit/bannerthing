package com.example.utilitypack.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Ralsei's Red Scarf. Worn in the head slot (drawn around your neck). While worn: +33 % healing,
 * and sneak + right-click with an empty hand for the Scarf Whip.
 */
public class RedScarfItem extends Item implements Equipable {
    public RedScarfItem(Properties props) {
        super(props);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_LEATHER;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return this.swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("Wear it on your head slot").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Healing +33% while worn").withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.literal("Sneak + right-click with an empty hand: Scarf Whip").withStyle(ChatFormatting.DARK_GRAY));
    }
}
