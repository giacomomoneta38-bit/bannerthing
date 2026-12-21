package com.example.utilitypack.registry;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.block.AmbienceBlock;
import com.example.utilitypack.block.AmbienceBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, UtilityPack.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, UtilityPack.MODID);

    public static final RegistryObject<AmbienceBlock> AMBIENCE = BLOCKS.register("ambience_block",
            () -> new AmbienceBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(1.5f, 6f).sound(SoundType.WOOD)));

    public static final RegistryObject<com.example.utilitypack.block.SovereignAltarBlock> SOVEREIGN_ALTAR = BLOCKS.register("sovereign_altar",
            () -> new com.example.utilitypack.block.SovereignAltarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0f, 3600000f).noLootTable().lightLevel(s -> 9).sound(SoundType.GILDED_BLACKSTONE).noOcclusion()));


    // ---------------- Scarlet Forest + Hometown blocks
    private static BlockBehaviour.Properties wood(MapColor c) {
        return BlockBehaviour.Properties.of().mapColor(c).strength(2.0f).sound(SoundType.WOOD).ignitedByLava();
    }

    private static BlockBehaviour.Properties leaves(MapColor c) {
        return BlockBehaviour.Properties.of().mapColor(c).strength(0.2f).randomTicks().sound(SoundType.GRASS).noOcclusion()
                .isValidSpawn((s, l, p, t) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)
                .ignitedByLava().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY);
    }

    public static final RegistryObject<Block> SCARLET_GRASS_BLOCK = BLOCKS.register("scarlet_grass_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.6f).sound(SoundType.GRASS)));
    public static final RegistryObject<Block> SCARLET_LEAVES = BLOCKS.register("scarlet_leaves",
            () -> new net.minecraft.world.level.block.LeavesBlock(leaves(MapColor.COLOR_RED)));
    public static final RegistryObject<Block> SCARLET_LOG = BLOCKS.register("scarlet_log",
            () -> new net.minecraft.world.level.block.RotatedPillarBlock(wood(MapColor.COLOR_BLACK)));
    public static final RegistryObject<Block> SCARLET_WOOD = BLOCKS.register("scarlet_wood",
            () -> new net.minecraft.world.level.block.RotatedPillarBlock(wood(MapColor.COLOR_BLACK)));
    public static final RegistryObject<Block> SCARLET_PLANKS = BLOCKS.register("scarlet_planks",
            () -> new Block(wood(MapColor.CRIMSON_STEM)));
    public static final RegistryObject<Block> SCARLET_BRICKS = BLOCKS.register("scarlet_bricks",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_NYLIUM).strength(1.5f, 6f).requiresCorrectToolForDrops().sound(SoundType.NETHER_BRICKS)));
    public static final RegistryObject<Block> SCARLET_GRASS = BLOCKS.register("scarlet_grass",
            () -> new net.minecraft.world.level.block.TallGrassBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).replaceable()
                    .noCollission().instabreak().sound(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XYZ).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final RegistryObject<Block> GLOWING_SCARLET_MOSS = BLOCKS.register("glowing_scarlet_moss",
            () -> new net.minecraft.world.level.block.CarpetBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(0.1f)
                    .sound(SoundType.MOSS_CARPET).lightLevel(s -> 10).noOcclusion()));
    public static final RegistryObject<Block> AUTUMN_LEAVES = BLOCKS.register("autumn_leaves",
            () -> new net.minecraft.world.level.block.LeavesBlock(leaves(MapColor.COLOR_ORANGE)));
    public static final RegistryObject<Block> GOLDEN_AUTUMN_LEAVES = BLOCKS.register("golden_autumn_leaves",
            () -> new net.minecraft.world.level.block.LeavesBlock(leaves(MapColor.GOLD)));
    public static final RegistryObject<Block> HOMETOWN_GRASS_BLOCK = BLOCKS.register("hometown_grass_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6f).sound(SoundType.GRASS)));
    public static final RegistryObject<Block> AUTUMN_LOG = BLOCKS.register("autumn_log",
            () -> new net.minecraft.world.level.block.RotatedPillarBlock(wood(MapColor.COLOR_BROWN)));
    public static final RegistryObject<Block> AUTUMN_WOOD = BLOCKS.register("autumn_wood",
            () -> new net.minecraft.world.level.block.RotatedPillarBlock(wood(MapColor.COLOR_BROWN)));
    public static final RegistryObject<Block> AUTUMN_PLANKS = BLOCKS.register("autumn_planks",
            () -> new Block(wood(MapColor.COLOR_ORANGE)));
    public static final RegistryObject<Block> ASPHALT = BLOCKS.register("asphalt",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5f, 6f).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final RegistryObject<Block> ASPHALT_LINE = BLOCKS.register("asphalt_line",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5f, 6f).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final RegistryObject<Block> SIDEWALK = BLOCKS.register("sidewalk",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(1.5f, 6f).requiresCorrectToolForDrops().sound(SoundType.STONE)));
    public static final RegistryObject<Block> FALLEN_LEAVES = BLOCKS.register("fallen_leaves",
            () -> new net.minecraft.world.level.block.CarpetBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.1f)
                    .sound(SoundType.AZALEA_LEAVES).noOcclusion().replaceable()));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<AmbienceBlockEntity>> AMBIENCE_ENTITY = BLOCK_ENTITIES.register("ambience_block",
            () -> BlockEntityType.Builder.of(AmbienceBlockEntity::new, AMBIENCE.get()).build(null));

    private ModBlocks() {}
}
