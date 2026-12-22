package com.example.kickoff;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The goal: fill the mouth of a goal with these. A ball that gets into one is a goal (for the other team),
 * and the net catches it. Right-click with an empty hand to switch it between the red and blue team.
 */
public class GoalBlock extends Block {
    public enum Team implements StringRepresentable {
        RED("red", 0xFF5555), BLUE("blue", 0x5599FF);

        public final String name;
        public final int color;

        Team(String name, int color) {
            this.name = name;
            this.color = color;
        }

        public Team other() {
            return this == RED ? BLUE : RED;
        }

        public String label() {
            return this == RED ? "Red" : "Blue";
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Team> TEAM = EnumProperty.create("team", Team.class);

    public GoalBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(TEAM, Team.RED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(TEAM);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            Team t = state.getValue(TEAM).other();
            level.setBlock(pos, state.setValue(TEAM, t), 3);
            level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1f, 1.2f);
            player.displayClientMessage(Component.literal(t.label() + " team's goal").withStyle(s -> s.withColor(t.color)), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    @SuppressWarnings("deprecation")
    public float getShadeBrightness(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return 1f;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return true;
    }
}
