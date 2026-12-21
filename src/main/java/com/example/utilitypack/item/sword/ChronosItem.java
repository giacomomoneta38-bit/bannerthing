package com.example.utilitypack.item.sword;

import com.example.utilitypack.module.Chronos;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Chronos: projectiles near you slow to a crawl, your swings come faster, and at full Time the
 * ultimate key freezes nearby enemies for 4 seconds. Time builds when you land hits.
 */
public class ChronosItem extends SwordItem {
    public ChronosItem(Properties props) {
        super(Tiers.NETHERITE, 3, -2.0f, props.fireResistant().rarity(Rarity.EPIC).stacksTo(1));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide() && entity instanceof ServerPlayer p && selected && p.getMainHandItem() == stack) Chronos.held(p, stack);
    }

    @Override public boolean isDamageable(ItemStack stack) { return false; }
    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13f * LegendSword.energy(stack) / LegendSword.MAX); }
    @Override public int getBarColor(ItemStack stack) { return LegendSword.energy(stack) >= LegendSword.MAX ? 0xBFF4FF : 0x6FB8E8; }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("Time: " + LegendSword.energy(stack) + "/" + LegendSword.MAX).withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal("Held: projectiles within 7 blocks slow down").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Held: your swings come faster").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Ultimate key at 100 - Stopwatch: freeze enemies within 10 blocks for 4 s").withStyle(ChatFormatting.GRAY));
    }
}
