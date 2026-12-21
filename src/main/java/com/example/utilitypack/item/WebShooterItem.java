package com.example.utilitypack.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Web shooters. Right Hand: hold right-click to swing. Dual Hand: right-click swings from your right
 * hand, left-click from your left. All the swinging happens in WebClient (movement is client-side).
 */
public class WebShooterItem extends Item {
    public final boolean dual;

    public WebShooterItem(boolean dual, Properties props) {
        super(props);
        this.dual = dual;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal(dual ? "Hold right-click / left-click: right / left web" : "Hold right-click: swing").withStyle(ChatFormatting.RED));
        tip.add(Component.literal("Let go to fly off with your speed").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("W pumps the swing, sneak reels in, jump lets go with a hop").withStyle(ChatFormatting.GRAY));
        if (dual) tip.add(Component.literal("Both webs on: they pull tight. Let go of both = slingshot").withStyle(ChatFormatting.BLUE));
    }
}
