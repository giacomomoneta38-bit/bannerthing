package com.example.utilitypack.item;

import com.example.utilitypack.module.Scarf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Ralsei's Red Scarf. Held in either hand, it's worn around your neck (third person) and boosts
 * healing by 33 %. Sneak + right-click: Scarf Whip, the scarf lashes out about 8 blocks.
 */
public class RedScarfItem extends Item {
    public RedScarfItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) return InteractionResultHolder.pass(stack);
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            Scarf.whip(sp);
            sp.getCooldowns().addCooldown(this, Scarf.COOLDOWN);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("Healing +33% while held").withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.literal("Sneak + right-click: Scarf Whip").withStyle(ChatFormatting.DARK_GRAY));
    }
}
