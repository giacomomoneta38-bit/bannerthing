package com.example.utilitypack.item.sword;

import com.example.utilitypack.module.Swords;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Dawnwalker. First Light: builds Dawn while held. Sunrise (right-click): a golden wave.
 * Daybreak (sneak + right-click): radiant explosion. Solstice (ultimate key at 100): awaken.
 */
public class DawnwalkerItem extends LegendSword {
    public DawnwalkerItem(Properties props) {
        super(4, -2.4f, props);
    }

    @Override public int ultimateTicks() { return 400; }
    @Override public int color() { return 0xF2B33D; }
    @Override public String energyName() { return "Dawn"; }
    @Override public boolean dawn() { return true; }

    @Override
    protected boolean primary(ServerPlayer p, ItemStack stack) {
        return Swords.sunrise(p, stack);
    }

    @Override
    protected boolean secondary(ServerPlayer p, ItemStack stack) {
        return Swords.daybreak(p, stack);
    }

    @Override
    protected void info(List<Component> lines) {
        lines.add(line("First Light: Dawn builds while held and on hits"));
        lines.add(line("Right-click - Sunrise: golden wave (5 Dawn)"));
        lines.add(line("Sneak + right-click - Daybreak: radiant blast (40+ Dawn)"));
        lines.add(line("Ultimate key at 100 - Solstice: awaken for 20 s"));
    }
}
