package com.example.utilitypack.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

/**
 * Ambience Block: plays a chosen song for everyone within its radius (up to 100 blocks).
 * Creative / commands only. Right-click (operators only) to set it up.
 */
public class AmbienceBlock extends BaseEntityBlock {
    public AmbienceBlock(Properties props) {
        super(props);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AmbienceBlockEntity(pos, state);
    }

    /** Operators only (permission level 2). */
    public static boolean canEdit(Player p) {
        return p.hasPermissions(2);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!canEdit(player)) return InteractionResult.PASS;
        if (level.isClientSide() && level.getBlockEntity(pos) instanceof AmbienceBlockEntity be) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.utilitypack.client.AmbienceScreen.open(be));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
