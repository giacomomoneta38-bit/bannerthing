package com.example.utilitypack.item.sword;

import com.example.utilitypack.module.Swords;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Nightfall. Last Light: builds Entropy on hits. Eclipse (right-click): dark orb that weakens.
 * Eventide (sneak + right-click): darkness field that slows and pulls. Eternal Night (ultimate key).
 */
public class NightfallItem extends LegendSword {
    public NightfallItem(Properties props) {
        super(5, -2.7f, props);
    }

    @Override public int ultimateTicks() { return 400; }
    @Override public int color() { return 0x7A3FC4; }
    @Override public String energyName() { return "Entropy"; }
    @Override public boolean dawn() { return false; }

    @Override
    protected boolean primary(ServerPlayer p, ItemStack stack) {
        return Swords.eclipse(p, stack);
    }

    @Override
    protected boolean secondary(ServerPlayer p, ItemStack stack) {
        return Swords.eventide(p, stack);
    }

    @Override
    protected void info(List<Component> lines) {
        lines.add(line("Last Light: Entropy builds when you hit enemies"));
        lines.add(line("Right-click - Eclipse: dark orb, weakens what it hits"));
        lines.add(line("Sneak + right-click - Eventide: field that slows and pulls"));
        lines.add(line("Ultimate key at 100 - Eternal Night: void greatsword for 20 s"));
    }
}
