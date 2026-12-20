package com.example.utilitypack.item;

import com.example.utilitypack.core.Grades;
import com.example.utilitypack.registry.ModItems;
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

/** Goes in the head slot; drawn on the wearer's back. Only obtainable with /sandy give. */
public class SandevistanItem extends Item implements Equipable {
    public SandevistanItem(Properties props) {
        super(props);
    }

    public static ItemStack create(int grade) {
        ItemStack stack = new ItemStack(ModItems.SANDEVISTAN.get());
        stack.getOrCreateTag().putInt("Grade", Grades.clamp(grade));
        return stack;
    }

    public static int grade(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(ModItems.SANDEVISTAN.get())) return 0;
        return Grades.clamp(stack.hasTag() ? stack.getTag().getInt("Grade") : 1);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_NETHERITE;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return this.swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(this.getDescriptionId(stack)).append(" " + Grades.of(grade(stack)).label());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        Grades.Stats st = Grades.of(grade(stack));
        lines.add(Component.literal("Spinal operating system. Wear it on your head slot.").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("World runs at " + st.worldSpeedPercent() + "% within " + (int) st.radius() + " blocks")
                .withStyle(ChatFormatting.DARK_AQUA));
        lines.add(Component.literal("Toggle with the Sandevistan key (Controls menu)").withStyle(ChatFormatting.DARK_GRAY));
    }
}
