package com.example.utilitypack.item.staff;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Shared bits for the combat staffs: durability use, cooldown, repair with a blaze rod, tooltip. */
public abstract class StaffItem extends Item {
    private final int cooldown;
    private final String[] info;

    protected StaffItem(Properties props, int cooldownTicks, String... info) {
        super(props.stacksTo(1).durability(400));
        this.cooldown = cooldownTicks;
        this.info = info;
    }

    /** After a successful cast. */
    protected void spent(ServerPlayer p, ItemStack stack, InteractionHand hand) {
        p.getCooldowns().addCooldown(this, cooldown);
        stack.hurtAndBreak(1, p, pl -> pl.broadcastBreakEvent(hand));
        p.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(Items.BLAZE_ROD);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        for (String s : info) lines.add(Component.literal(s).withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Cooldown " + (cooldown % 20 == 0 ? String.valueOf(cooldown / 20) : String.valueOf(cooldown / 20f)) + " s")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
