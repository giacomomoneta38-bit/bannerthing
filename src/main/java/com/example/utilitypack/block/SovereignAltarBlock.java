package com.example.utilitypack.block;

import com.example.utilitypack.item.sword.DawnwalkerItem;
import com.example.utilitypack.item.sword.NightfallItem;
import com.example.utilitypack.world.Underthrone;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;

/**
 * The door the King went down through. Right-click it holding Dawnwalker or Nightfall to descend
 * to the Underthrone (everyone within 6 blocks comes with you). In the Underthrone, it takes you home.
 */
public class SovereignAltarBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 12, 15);

    public SovereignAltarBlock(Properties props) {
        super(props);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ServerPlayer p = (ServerPlayer) player;
        if (level.dimension() == Underthrone.LEVEL) {
            Underthrone.leave(p);
            return InteractionResult.CONSUME;
        }
        ItemStack s = p.getMainHandItem();
        if (!(s.getItem() instanceof DawnwalkerItem) && !(s.getItem() instanceof NightfallItem)) {
            p.displayClientMessage(Component.literal("The door does not know you.").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
            return InteractionResult.CONSUME;
        }
        Underthrone.descend(p, pos);
        return InteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        for (int i = 0; i < 2; i++)
            level.addParticle(r.nextBoolean() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME,
                    pos.getX() + 0.2 + r.nextDouble() * 0.6, pos.getY() + 0.8, pos.getZ() + 0.2 + r.nextDouble() * 0.6, 0, 0.03, 0);
        if (r.nextInt(4) == 0) level.addParticle(ParticleTypes.ASH, pos.getX() + r.nextDouble(), pos.getY() + 1.2, pos.getZ() + r.nextDouble(), 0, 0, 0);
    }
}
