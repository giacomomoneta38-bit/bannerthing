package com.example.utilitypack.item;

import com.example.utilitypack.module.Themes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Genius (admin): right-click toggles the Genius theme; sneak + hold 3 s plays theme 2. */
public class GeniusItem extends ChargeItem {
    public GeniusItem(Properties props) {
        super(props, 60, 0.3f, 0.6f, 1f);
    }

    @Override
    protected boolean tap(ServerPlayer p, ItemStack stack) {
        if (Themes.current(p) == Themes.Track.GENIUS) Themes.stop(p);
        else Themes.play(p, Themes.Track.GENIUS);
        return true;
    }

    @Override
    protected void charged(ServerPlayer p) {
        Themes.play(p, Themes.Track.GENIUS_2);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("[ADMIN]").withStyle(ChatFormatting.DARK_RED));
    }
}
