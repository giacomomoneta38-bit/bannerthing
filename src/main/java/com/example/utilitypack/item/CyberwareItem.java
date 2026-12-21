package com.example.utilitypack.item;

import com.example.utilitypack.module.Cyberware;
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

/** An admin cyberware chip. Right-click to install it (the item is used up). */
public class CyberwareItem extends Item {
    private final String id;
    private final String[] info;

    public CyberwareItem(Properties props, String id, String... info) {
        super(props.stacksTo(1));
        this.id = id;
        this.info = info;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer p) {
            if (!Cyberware.install(p, id)) return InteractionResultHolder.fail(stack);
            if (!p.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("[ADMIN] Cyberware. Right-click to install").withStyle(ChatFormatting.DARK_RED));
        for (String s : info) lines.add(Component.literal(s).withStyle(ChatFormatting.GRAY));
    }
}
