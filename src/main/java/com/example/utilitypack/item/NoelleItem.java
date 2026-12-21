package com.example.utilitypack.item;

import com.example.utilitypack.module.Noelle;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Noelle. Tap right-click: Ice Shock on whatever you're looking at.
 * Hold right-click on a target for 10 s: lock on, then SNOWGRAVE.
 */
public class NoelleItem extends Item {
    public NoelleItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer p)) return;
        int elapsed = getUseDuration(stack) - remaining;
        if (elapsed >= Noelle.TAP && Noelle.aimTick(p, elapsed)) p.stopUsingItem();
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer p)) return;
        int elapsed = getUseDuration(stack) - remaining;
        if (elapsed < Noelle.TAP) Noelle.iceShock(p);
        else Noelle.cancelAim(p);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Tap right-click: Ice Shock").withStyle(ChatFormatting.AQUA));
        tip.add(Component.literal("Hold on a target for 10 s: SNOWGRAVE").withStyle(ChatFormatting.BLUE));
        tip.add(Component.literal("Proceed.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
