package com.example.utilitypack.item;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.module.Jarona;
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

/** Flowery's Jarona. Command-only. */
public class JaronaItem extends Item {
    public JaronaItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            if (!Jarona.start(sp)) return InteractionResultHolder.fail(stack);
            sp.getCooldowns().addCooldown(this, Math.max(UtilityConfig.jaronaCooldownTicks(), 20));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("JARONA!").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
