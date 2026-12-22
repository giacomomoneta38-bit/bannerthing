package com.example.kickoff;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Kickoff: soccer. A ball with real spin, dribbling, charged curling shots with a lineup preview, goals, a shoulder camera. */
@Mod(Kickoff.MODID)
public class Kickoff {
    public static final String MODID = "kickoff";

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> FORMER_STRIKER = SOUNDS.register("former_striker",
            () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation(MODID, "former_striker")));
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final RegistryObject<GoalBlock> GOAL = BLOCKS.register("goal",
            () -> new GoalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.3f).sound(SoundType.WOOL)
                    .noCollission().noOcclusion().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));
    public static final RegistryObject<GoalpostBlock> GOALPOST = BLOCKS.register("goalpost",
            () -> new GoalpostBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.5f).sound(SoundType.METAL).noOcclusion()));

    public static final RegistryObject<GoalWiringBlock> WIRING = BLOCKS.register("goal_wiring",
            () -> new GoalWiringBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.3f).sound(SoundType.WOOL).noOcclusion()));

    public static final RegistryObject<EntityType<SoccerBall>> BALL = ENTITIES.register("soccer_ball",
            () -> EntityType.Builder.<SoccerBall>of(SoccerBall::new, MobCategory.MISC).sized(0.5f, 0.5f)
                    .clientTrackingRange(10).updateInterval(1).build("soccer_ball"));

    public static final RegistryObject<Item> BALL_ITEM = ITEMS.register("soccer_ball", () -> new BallItem(false, new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> STRONG_BALL_ITEM = ITEMS.register("strong_ball",
            () -> new BallItem(true, new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final RegistryObject<Item> WIRING_ITEM = ITEMS.register("goal_wiring", () -> new BlockItem(WIRING.get(), new Item.Properties()));
    public static final RegistryObject<Item> GOAL_ITEM = ITEMS.register("goal", () -> new BlockItem(GOAL.get(), new Item.Properties()));
    public static final RegistryObject<Item> GOALPOST_ITEM = ITEMS.register("goalpost", () -> new BlockItem(GOALPOST.get(), new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.literal("Kickoff"))
            .icon(() -> BALL_ITEM.get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(BALL_ITEM.get());
                out.accept(STRONG_BALL_ITEM.get());
                out.accept(GOAL_ITEM.get());
                out.accept(GOALPOST_ITEM.get());
                out.accept(WIRING_ITEM.get());
            }).build());

    public Kickoff() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        TABS.register(modBus);
        SOUNDS.register(modBus);
        Net.register();
        MinecraftForge.EVENT_BUS.register(new BallEvents());
        MinecraftForge.EVENT_BUS.register(new FormerStriker());
    }
}
