package com.example.utilitypack.item;

import com.example.utilitypack.module.Bully;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Bully (admin). See Bully module. */
public class BullyItem extends ChargeItem {
    public BullyItem(Properties props) {
        super(props, Bully.RAGE_CHARGE, 0.8f, 0.05f, 0.05f);
    }

    @Override
    protected boolean tap(ServerPlayer p, ItemStack stack) {
        Bully.rightClick(p);
        return true;
    }

    @Override
    protected void charged(ServerPlayer p) {
        Bully.startRage(p);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("[ADMIN]").withStyle(ChatFormatting.DARK_RED));
    }
}
