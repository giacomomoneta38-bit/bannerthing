package com.example.kickoff;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;

/**
 * White goal frame. Posts join up with each other in any direction (uprights, crossbars, corners), reach down
 * to the ground and up to a ceiling, and hook onto Goal Wiring beside them. The ball rings off with a bouncier bounce.
 */
public class GoalpostBlock extends Block {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH, SOUTH = BlockStateProperties.SOUTH,
            EAST = BlockStateProperties.EAST, WEST = BlockStateProperties.WEST, UP = BlockStateProperties.UP, DOWN = BlockStateProperties.DOWN;
    private static final Map<Direction, BooleanProperty> BY_DIR = Map.of(Direction.NORTH, NORTH, Direction.SOUTH, SOUTH,
            Direction.EAST, EAST, Direction.WEST, WEST, Direction.UP, UP, Direction.DOWN, DOWN);
    private static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    private static final Map<Direction, VoxelShape> ARMS = Map.of(
            Direction.NORTH, Block.box(5, 5, 0, 11, 11, 5), Direction.SOUTH, Block.box(5, 5, 11, 11, 11, 16),
            Direction.WEST, Block.box(0, 5, 5, 5, 11, 11), Direction.EAST, Block.box(11, 5, 5, 16, 11, 11),
            Direction.DOWN, Block.box(5, 0, 5, 11, 5, 11), Direction.UP, Block.box(5, 11, 5, 11, 16, 11));
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    public GoalpostBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(SOUTH, false).setValue(EAST, false)
                .setValue(WEST, false).setValue(UP, false).setValue(DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(NORTH, SOUTH, EAST, WEST, UP, DOWN);
    }

    private boolean joins(LevelAccessor level, BlockPos pos, Direction d) {
        BlockPos at = pos.relative(d);
        BlockState s = level.getBlockState(at);
        if (s.getBlock() instanceof GoalpostBlock) return true;
        if (s.getBlock() instanceof GoalWiringBlock) return d.getAxis().isHorizontal();
        // stand on the ground / hang from a ceiling
        return d.getAxis() == Direction.Axis.Y && s.isFaceSturdy(level, at, d.getOpposite());
    }

    private BlockState connect(LevelAccessor level, BlockPos pos, BlockState state) {
        for (Direction d : Direction.values()) state = state.setValue(BY_DIR.get(d), joins(level, pos, d));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = connect(ctx.getLevel(), ctx.getClickedPos(), defaultBlockState());
        // nothing to join yet: stand up as a post along the face you placed it on
        boolean any = false;
        for (Direction d : Direction.values()) any |= s.getValue(BY_DIR.get(d));
        if (!any) {
            Direction.Axis a = ctx.getClickedFace().getAxis();
            for (Direction d : Direction.values()) if (d.getAxis() == a) s = s.setValue(BY_DIR.get(d), true);
        }
        return s;
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        boolean join = joins(level, pos, dir);
        // keep a placed post's arms even with nothing there yet, unless that side now has something it can't join
        if (!join && neighbor.isAir() && state.getValue(BY_DIR.get(dir))) return state;
        return state.setValue(BY_DIR.get(dir), join);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shapes.computeIfAbsent(state, s -> {
            VoxelShape v = CORE;
            for (Direction d : Direction.values()) if (s.getValue(BY_DIR.get(d))) v = Shapes.or(v, ARMS.get(d));
            return v;
        });
    }
}
