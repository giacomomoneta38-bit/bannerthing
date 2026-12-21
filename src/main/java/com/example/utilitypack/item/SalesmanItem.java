package com.example.utilitypack.item;

import com.example.utilitypack.entity.YellowShot;
import com.example.utilitypack.module.Themes;
import com.example.utilitypack.registry.ModEntities;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Salesman (admin): right-click shoots a yellow shot. Sneak + hold 3 s: the Salesman theme;
 * do it again while that plays: [BIG] mode (the big theme, and [BIG SHOT]s) until the big theme ends.
 */
public class SalesmanItem extends ChargeItem {
    public SalesmanItem(Properties props) {
        super(props, 60, 1f, 0.9f, 0.1f);
    }

    public static boolean big(ServerPlayer p) {
        return Themes.current(p) == Themes.Track.SALESMAN_BIG;
    }

    @Override
    protected boolean tap(ServerPlayer p, ItemStack stack) {
        boolean big = big(p);
        YellowShot shot = new YellowShot(big ? ModEntities.BIG_SHOT.get() : ModEntities.YELLOW_SHOT.get(), p, p.level());
        shot.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, big ? 1.8f : 2.4f, 0.5f);
        p.level().addFreshEntity(shot);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.YELLOW_SHOT.get(), SoundSource.PLAYERS,
                big ? 1.3f : 1.0f, big ? 0.75f : 1.0f);
        if (big) p.serverLevel().sendParticles(ParticleTypes.FLASH, shot.getX(), shot.getY(), shot.getZ(), 1, 0, 0, 0, 0);
        p.getCooldowns().addCooldown(this, big ? 8 : 4);
        return true;
    }

    @Override
    protected void charged(ServerPlayer p) {
        Themes.Track now = Themes.current(p);
        if (now == Themes.Track.SALESMAN) {
            Themes.play(p, Themes.Track.SALESMAN_BIG);
            p.serverLevel().sendParticles(ParticleTypes.FLASH, p.getX(), p.getY(1.0), p.getZ(), 1, 0, 0, 0, 0);
            p.displayClientMessage(Component.literal("[BIG]").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD), true);
        } else if (now != Themes.Track.SALESMAN_BIG) {
            Themes.play(p, Themes.Track.SALESMAN);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("[ADMIN]").withStyle(ChatFormatting.DARK_RED));
    }
}
