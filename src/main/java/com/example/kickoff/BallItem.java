package com.example.kickoff;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Puts a ball down. That spot is where it comes back to after a goal (the kickoff spot). */
public class BallItem extends Item {
    public final boolean strong;

    public BallItem(boolean strong, Properties props) {
        super(props);
        this.strong = strong;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
        SoccerBall ball = Kickoff.BALL.get().create(level);
        if (ball == null) return InteractionResult.FAIL;
        ball.placeAt(at.getX() + 0.5, at.getY() + BallPhysics.R, at.getZ() + 0.5);
        ball.setStrong(strong);
        level.addFreshEntity(ball);
        if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        if (strong) {
            tip.add(Component.literal("Hits harder and bends way more").withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal("Perfect release at full power: SUPER SHOT").withStyle(ChatFormatting.RED));
        }
        tip.add(Component.literal("Place it: that spot is the kickoff spot").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Walk into it to dribble, hold right-click to shoot").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Sneak + right-click it to pick it up").withStyle(ChatFormatting.DARK_GRAY));
    }
}
