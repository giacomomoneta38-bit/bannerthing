package com.example.utilitypack.item.sword;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Duel rewards: Hearts (trophy + passive upgrade) and Essences (unlock an ability on your sword). */
public class TrophyItem extends Item {
    public enum Kind { HEART_OF_DUSK, HEART_OF_DAWN, UMBRAL_ESSENCE, RADIANT_ESSENCE }

    private final Kind kind;

    public TrophyItem(Kind kind) {
        super(new Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
        this.kind = kind;
    }

    public boolean heart() {
        return kind == Kind.HEART_OF_DUSK || kind == Kind.HEART_OF_DAWN;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (heart()) return InteractionResultHolder.pass(stack);
        if (level.isClientSide()) return InteractionResultHolder.success(stack);
        ItemStack sword = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        boolean umbral = kind == Kind.UMBRAL_ESSENCE;
        boolean fits = umbral ? sword.getItem() instanceof DawnwalkerItem : sword.getItem() instanceof NightfallItem;
        String key = umbral ? "Umbral" : "Radiant";
        if (!fits) {
            player.displayClientMessage(Component.literal("Hold " + (umbral ? "Dawnwalker" : "Nightfall") + " in your other hand to infuse it")
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
        if (LegendSword.flag(sword, key)) {
            player.displayClientMessage(Component.literal("Already infused").withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
        sword.getOrCreateTag().putBoolean(key, true);
        stack.shrink(1);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, umbral ? 0.6f : 1.4f);
        if (player instanceof ServerPlayer sp) sp.displayClientMessage(Component.literal(umbral
                ? "Dawnwalker absorbs the night: Sunrise now weakens, Daybreak blinds"
                : "Nightfall absorbs the light: Eclipse now heals you, Eternal Night lasts longer").withStyle(umbral ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE), false);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        switch (kind) {
            case HEART_OF_DUSK -> {
                lines.add(Component.literal("What remains of Nightfall. Proof of the Last Sovereign.").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
                lines.add(Component.literal("Carried: your sword charges 25% faster, ultimates last 25% longer").withStyle(ChatFormatting.GRAY));
            }
            case HEART_OF_DAWN -> {
                lines.add(Component.literal("What remains of Dawnwalker. Proof of the Last Sovereign.").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
                lines.add(Component.literal("Carried: your sword charges 25% faster, ultimates last 25% longer").withStyle(ChatFormatting.GRAY));
            }
            case UMBRAL_ESSENCE -> {
                lines.add(Component.literal("Night's essence, taken by the dawn.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                lines.add(Component.literal("Right-click with Dawnwalker in the other hand: Sunrise weakens, Daybreak blinds").withStyle(ChatFormatting.GRAY));
            }
            case RADIANT_ESSENCE -> {
                lines.add(Component.literal("Dawn's essence, taken by the night.").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
                lines.add(Component.literal("Right-click with Nightfall in the other hand: Eclipse heals you, Eternal Night +5 s").withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
