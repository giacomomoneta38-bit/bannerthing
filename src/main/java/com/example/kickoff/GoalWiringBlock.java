package com.example.kickoff;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/**
 * Goal Wiring: a proper net. Thin panels that join each other and hook onto goalposts, like panes.
 * The ball barely bounces off it: the net swallows the shot.
 */
public class GoalWiringBlock extends IronBarsBlock {
    public GoalWiringBlock(Properties props) {
        super(props);
    }

    private boolean joins(BlockGetter level, BlockPos pos, Direction d) {
        BlockPos at = pos.relative(d);
        BlockState s = level.getBlockState(at);
        return s.getBlock() instanceof GoalWiringBlock || s.getBlock() instanceof GoalpostBlock || s.getBlock() instanceof IronBarsBlock
                || s.is(BlockTags.WALLS) || (!isExceptionForConnection(s) && s.isFaceSturdy(level, at, d.getOpposite()));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockGetter level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        FluidState fluid = ctx.getLevel().getFluidState(pos);
        return defaultBlockState().setValue(NORTH, joins(level, pos, Direction.NORTH)).setValue(SOUTH, joins(level, pos, Direction.SOUTH))
                .setValue(WEST, joins(level, pos, Direction.WEST)).setValue(EAST, joins(level, pos, Direction.EAST))
                .setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        if (!dir.getAxis().isHorizontal()) return state;
        return state.setValue(PROPERTY_BY_DIRECTION.get(dir), joins(level, pos, dir));
    }
}
