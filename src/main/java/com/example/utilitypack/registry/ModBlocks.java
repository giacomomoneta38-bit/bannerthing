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

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<AmbienceBlockEntity>> AMBIENCE_ENTITY = BLOCK_ENTITIES.register("ambience_block",
            () -> BlockEntityType.Builder.of(AmbienceBlockEntity::new, AMBIENCE.get()).build(null));

    private ModBlocks() {}
}
