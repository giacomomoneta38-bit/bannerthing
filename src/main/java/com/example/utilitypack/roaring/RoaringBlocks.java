package com.example.utilitypack.roaring;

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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The Fountain of Darkness and what's left of it afterwards, plus the Roaring's plain items. */
public final class RoaringBlocks {
    private RoaringBlocks() {}

    private static final VoxelShape BASIN = Block.box(0, 0, 0, 16, 12, 16);

    public static class Fountain extends Block {
        public Fountain(Properties p) {
            super(p);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return BASIN;
        }

        @Override
        @SuppressWarnings("deprecation")
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (level instanceof ServerLevel l && player instanceof ServerPlayer p) Roaring.useFountain(p, l, pos);
            return InteractionResult.sidedSuccess(level.isClientSide());
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
            level.addParticle(ParticleTypes.SQUID_INK, pos.getX() + 0.2 + r.nextDouble() * 0.6, pos.getY() + 0.8, pos.getZ() + 0.2 + r.nextDouble() * 0.6, 0, 0.01, 0);
            if (r.nextInt(3) == 0) level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 0.05, 0);
        }
    }

    public static class Sealed extends Block {
        public Sealed(Properties p) {
            super(p);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return BASIN;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
            if (r.nextInt(4) == 0) level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 0, 0.02, 0);
        }
    }

    /** A plain item with a lore line. */
    public static class Lore extends Item {
        private final String[] lines;
        private final boolean foil;

        public Lore(Rarity rarity, boolean foil, String... lines) {
            super(new Properties().rarity(rarity).stacksTo(1).fireResistant());
            this.lines = lines;
            this.foil = foil;
        }

        @Override
        public boolean isFoil(ItemStack stack) {
            return foil;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> out, TooltipFlag flag) {
            for (String s : lines) out.add(Component.literal(s).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }

    /** Cosmetic helmets: the Lightbearer's Halo (survivors) and the Usurper's Horns (a won Roaring). */
    public static class Cosmetic extends net.minecraft.world.item.ArmorItem {
        private final String line;

        public Cosmetic(String line) {
            super(com.example.utilitypack.item.ModArmorMaterial.CROWN, Type.HELMET, new Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC));
            this.line = line;
        }

        @Override
        public boolean isDamageable(ItemStack stack) {
            return false;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> out, TooltipFlag flag) {
            out.add(Component.literal(line).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            out.add(Component.literal("Cosmetic").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
