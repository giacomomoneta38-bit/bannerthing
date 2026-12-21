package com.example.utilitypack.item.delta;

import com.example.utilitypack.module.DeltaGear;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Devilsknife and Hero's Blade: melee weapons with a right-click skill. */
public class DeltaWeapon extends SwordItem {
    public enum Kind { DEVILSKNIFE, HEROES_BLADE }

    private final Kind kind;

    public DeltaWeapon(Kind kind, Tier tier, int damage, float speed) {
        super(tier, damage, speed, new Properties().rarity(kind == Kind.DEVILSKNIFE ? Rarity.EPIC : Rarity.RARE));
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (kind == Kind.HEROES_BLADE) {
            // hold to charge the slash, let go to release it
            if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        if (level.isClientSide()) return InteractionResultHolder.success(stack);
        return DeltaGear.throwScythe((ServerPlayer) player, stack, hand) ? InteractionResultHolder.success(stack) : InteractionResultHolder.fail(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return kind == Kind.HEROES_BLADE ? 72000 : 0;
    }

    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
        return kind == Kind.HEROES_BLADE ? net.minecraft.world.item.UseAnim.SPEAR : net.minecraft.world.item.UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, net.minecraft.world.entity.LivingEntity user, ItemStack stack, int remaining) {
        if (!level.isClientSide() && user instanceof ServerPlayer p) DeltaGear.chargeTick(p, getUseDuration(stack) - remaining);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, net.minecraft.world.entity.LivingEntity user, int remaining) {
        if (!level.isClientSide() && user instanceof ServerPlayer p) DeltaGear.heroSlash(p, stack, getUseDuration(stack) - remaining);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        if (kind == Kind.DEVILSKNIFE) {
            lines.add(Component.literal("Right-click - Chaos Throw: the scythe spins out,").withStyle(ChatFormatting.LIGHT_PURPLE));
            lines.add(Component.literal("cuts through everything and comes back (4 s)").withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            lines.add(Component.literal("Hold right-click - Charged Slash: let go to send").withStyle(ChatFormatting.RED));
            lines.add(Component.literal("a crescent forward; up to 7 hearts at full charge (2 s)").withStyle(ChatFormatting.RED));
            lines.add(Component.literal("Trails light when you swing it").withStyle(ChatFormatting.GRAY));
        }
    }
}
