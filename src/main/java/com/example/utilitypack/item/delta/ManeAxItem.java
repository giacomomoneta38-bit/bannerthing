package com.example.utilitypack.item.delta;

import com.example.utilitypack.module.DeltaGear;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The Mane Ax: a real axe (chops, strips logs) that can throw a Rude Buster. */
public class ManeAxItem extends AxeItem {
    public ManeAxItem() {
        super(Tiers.DIAMOND, 6.0f, -3.0f, new Properties().rarity(Rarity.RARE));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) return InteractionResultHolder.success(stack);
        return DeltaGear.rudeBuster((ServerPlayer) player, stack, hand) ? InteractionResultHolder.success(stack) : InteractionResultHolder.fail(stack);
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new com.example.utilitypack.client.AxSwing());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("Right-click the air - Rude Buster:").withStyle(ChatFormatting.DARK_PURPLE));
        lines.add(Component.literal("a big purple slash that flies forward (6 s)").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
