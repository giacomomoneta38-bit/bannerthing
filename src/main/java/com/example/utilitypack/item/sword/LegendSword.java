package com.example.utilitypack.item.sword;

import com.example.utilitypack.module.Swords;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Shared base for Dawnwalker and Nightfall: an energy bar (0-100) shown as the item bar, an
 * awakened (ultimate) state, right-click / sneak-right-click abilities, never breaks.
 * NBT: Energy, Awake (ticks left), Duel (locked awake during the duel), Umbral / Radiant (essence upgrades).
 */
public abstract class LegendSword extends SwordItem {
    public static final int MAX = 100;

    protected LegendSword(int damage, float speed, Properties props) {
        super(Tiers.NETHERITE, damage, speed, props.fireResistant().rarity(Rarity.EPIC).stacksTo(1));
    }

    // ------------------------------------------------------------------ state

    public static int energy(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null ? 0 : t.getInt("Energy");
    }

    public static void setEnergy(ItemStack s, int v) {
        s.getOrCreateTag().putInt("Energy", Math.max(0, Math.min(MAX, v)));
    }

    public static int awake(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null ? 0 : t.getInt("Awake");
    }

    public static boolean isAwake(ItemStack s) {
        return s.getItem() instanceof LegendSword && (awake(s) > 0 || inDuel(s));
    }

    public static boolean inDuel(ItemStack s) {
        CompoundTag t = s.getTag();
        return t != null && t.getBoolean("Duel");
    }

    public static boolean flag(ItemStack s, String key) {
        CompoundTag t = s.getTag();
        return t != null && t.getBoolean(key);
    }

    /** Ticks the ultimate lasts. */
    public abstract int ultimateTicks();

    public abstract int color();

    public abstract String energyName();

    public abstract boolean dawn();

    /** Right-click. */
    protected abstract boolean primary(ServerPlayer p, ItemStack stack);

    /** Sneak + right-click. */
    protected abstract boolean secondary(ServerPlayer p, ItemStack stack);

    // ------------------------------------------------------------------ behaviour

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        if (level.isClientSide()) return InteractionResultHolder.success(stack);
        ServerPlayer p = (ServerPlayer) player;
        boolean ok = p.isShiftKeyDown() ? secondary(p, stack) : primary(p, stack);
        if (ok) p.swing(hand, true);
        return ok ? InteractionResultHolder.success(stack) : InteractionResultHolder.fail(stack);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer p)) return;
        Swords.tickSword(p, stack, this, selected && p.getMainHandItem() == stack);
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * energy(stack) / MAX);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        if (isAwake(stack)) return 0xFFFFFF;
        return energy(stack) >= MAX ? (dawn() ? 0xFFF4B0 : 0xD58CFF) : color();
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new com.example.utilitypack.client.SwordHand(dawn()));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        ChatFormatting c = dawn() ? ChatFormatting.GOLD : ChatFormatting.DARK_PURPLE;
        lines.add(Component.literal(energyName() + ": " + energy(stack) + "/" + MAX).withStyle(c));
        if (isAwake(stack)) lines.add(Component.literal("AWAKENED").withStyle(c, ChatFormatting.BOLD));
        info(lines);
        if (flag(stack, "Umbral")) lines.add(Component.literal("Umbral Essence: Sunrise weakens, Daybreak blinds").withStyle(ChatFormatting.DARK_GRAY));
        if (flag(stack, "Radiant")) lines.add(Component.literal("Radiant Essence: Eclipse heals you, Eternal Night +5 s").withStyle(ChatFormatting.YELLOW));
    }

    protected abstract void info(List<Component> lines);

    protected static Component line(String s) {
        return Component.literal(s).withStyle(ChatFormatting.GRAY);
    }
}
