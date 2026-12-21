package com.example.utilitypack.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * X-Ray Goggles (helmet). Worn: see living things through walls with a night-vision overlay.
 * Battery lasts 30 s; once it's flat it has to fully recharge (3 min) before working again, and it
 * recharges whenever the goggles aren't in use. Uses 1 durability per second of use (500 total).
 */
public class XrayGogglesItem extends ArmorItem {
    public static final int BATTERY = 600;               // 30 s of use
    public static final float RECHARGE = BATTERY / 3600f; // full in 3 minutes

    public XrayGogglesItem(Properties props) {
        super(ModArmorMaterial.XRAY_GOGGLES, Type.HELMET, props);
    }

    public static float battery(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null || !t.contains("Battery") ? BATTERY : t.getFloat("Battery");
    }

    public static boolean flat(ItemStack s) {
        return s.hasTag() && s.getTag().getBoolean("Flat");
    }

    /** Working right now (worn by someone, charged, not waiting to recharge). */
    public static boolean active(ItemStack s) {
        return s.hasTag() && s.getTag().getBoolean("On");
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide() || !(entity instanceof Player p) || level.getGameTime() % 5 != 0) return;
        CompoundTag t = stack.getOrCreateTag();
        float bat = battery(stack);
        boolean worn = p.getItemBySlot(EquipmentSlot.HEAD) == stack;
        boolean flat = t.getBoolean("Flat");
        boolean on = worn && !flat && bat > 0;
        if (on) {
            bat = Math.max(0, bat - 5);
            int used = t.getInt("Used") + 5;
            if (used >= 20) {
                used -= 20;
                stack.hurtAndBreak(1, p, pl -> pl.broadcastBreakEvent(EquipmentSlot.HEAD));
            }
            t.putInt("Used", used);
            if (bat <= 0) {
                flat = true;
                on = false;
                p.playNotifySound(net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.6f);
            }
        } else {
            bat = Math.min(BATTERY, bat + RECHARGE * 5);
            if (flat && bat >= BATTERY) {
                flat = false;
                if (worn) p.playNotifySound(net.minecraft.sounds.SoundEvents.BEACON_POWER_SELECT, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.8f);
            }
        }
        // only write when something visible changed, to avoid resending the item constantly
        int shown = (int) (bat / BATTERY * 100);
        if (t.getInt("Pct") != shown || t.getBoolean("On") != on || t.getBoolean("Flat") != flat) {
            t.putInt("Pct", shown);
            t.putBoolean("On", on);
            t.putBoolean("Flat", flat);
        }
        t.putFloat("Battery", bat);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        int pct = stack.hasTag() && stack.getTag().contains("Pct") ? stack.getTag().getInt("Pct") : 100;
        lines.add(Component.literal("See living things through walls").withStyle(ChatFormatting.GREEN));
        lines.add(Component.literal("Battery: " + pct + "%" + (flat(stack) ? " (recharging)" : "")).withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("30 s of use, 3 min to recharge").withStyle(ChatFormatting.DARK_GRAY));
    }
}
