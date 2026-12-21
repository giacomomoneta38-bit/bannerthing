package com.example.utilitypack.item;

import com.example.utilitypack.module.Jarona;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Flowery's Jarona. Command-only.
 * - Right-click: Jarona.
 * - Sneak + hold 5 s: become Omega Flowery.
 * - As Omega: tap = buffed Jarona, hold 2 s = Last Jarona.
 */
public class JaronaItem extends Item {
    public JaronaItem(Properties props) {
        super(props);
    }

    private static boolean omega(Level level, Player player) {
        if (level.isClientSide()) return Jarona.OMEGA_CLIENT.contains(player.getId());
        return player instanceof ServerPlayer sp && Jarona.isOmega(sp);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean omega = omega(level, player);
        if (omega || player.isShiftKeyDown()) {
            // hold to charge (Omega) or to wind up the Last Jarona
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        if (!level.isClientSide() && player instanceof ServerPlayer sp && !Jarona.start(sp, false)) {
            return InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer p)) return;
        int elapsed = getUseDuration(stack) - remaining;
        if (Jarona.isOmega(p)) {
            if (elapsed >= Jarona.LAST_HOLD) {
                p.stopUsingItem();
                Jarona.start(p, true);
            }
            return;
        }
        if (!p.isShiftKeyDown()) {
            p.stopUsingItem(); // let go of sneak: charge lost
            return;
        }
        if (Jarona.chargeTick(p, elapsed)) p.stopUsingItem();
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer p)) return;
        int elapsed = getUseDuration(stack) - remaining;
        // as Omega, a quick tap is a (buffed) normal Jarona
        if (Jarona.isOmega(p) && elapsed < Jarona.LAST_HOLD) Jarona.start(p, false);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("JARONA!").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
