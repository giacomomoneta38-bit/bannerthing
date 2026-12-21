package com.example.utilitypack;

import com.example.utilitypack.module.AutoSmelt;
import com.example.utilitypack.module.Bully;
import com.example.utilitypack.module.Juggernaut;
import com.example.utilitypack.module.RainBoots;
import com.example.utilitypack.module.Scarf;
import com.example.utilitypack.module.Themes;
import com.example.utilitypack.registry.ModBlocks;
import com.example.utilitypack.registry.ModEntities;
import com.example.utilitypack.module.BossMusic;
import com.example.utilitypack.registry.ModTabs;
import com.example.utilitypack.module.FinalRide;
import com.example.utilitypack.module.Jarona;
import com.example.utilitypack.module.ModCommands;
import com.example.utilitypack.module.Overclock;
import com.example.utilitypack.module.Parry;
import com.example.utilitypack.module.TreeChopper;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModEnchantments;
import com.example.utilitypack.registry.ModItems;
import com.example.utilitypack.registry.ModSounds;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Utility Pack. Install on the server and on every client. */
@Mod(UtilityPack.MODID)
public class UtilityPack {
    public static final String MODID = "utilitypack";
    public static final Logger LOGGER = LogUtils.getLogger();

    public UtilityPack() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, UtilityConfig.SPEC);

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.BLOCK_ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        com.example.utilitypack.registry.ModRecipes.SERIALIZERS.register(modBus);
        com.example.utilitypack.registry.ModMenus.MENUS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModEnchantments.ENCHANTMENTS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModTabs.TABS.register(modBus);
        modBus.addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e) ->
                {
                    e.put(ModEntities.FIRST_SOVEREIGN.get(), com.example.utilitypack.entity.FirstSovereign.createAttributes().build());
                    e.put(ModEntities.MIMIC_KNIGHT.get(), com.example.utilitypack.entity.MimicKnight.createAttributes().build());
                    e.put(ModEntities.DARKNER_HUSK.get(), com.example.utilitypack.roaring.RoaringMob.huskAttributes().build());
                    e.put(ModEntities.TITANS_HERALD.get(), com.example.utilitypack.roaring.RoaringMob.heraldAttributes().build());
                    e.put(ModEntities.ROARING_WING.get(), com.example.utilitypack.roaring.RoaringWing.attributes().build());
                });
        RainBoots.init();
        AutoSmelt.LOOT.register(modBus);
        Net.init();

        MinecraftForge.EVENT_BUS.register(new TreeChopper());
        MinecraftForge.EVENT_BUS.register(new Overclock());
        MinecraftForge.EVENT_BUS.register(new Parry());
        MinecraftForge.EVENT_BUS.register(new Jarona());
        MinecraftForge.EVENT_BUS.register(new FinalRide());
        MinecraftForge.EVENT_BUS.register(new Themes());
        MinecraftForge.EVENT_BUS.register(new Bully());
        MinecraftForge.EVENT_BUS.register(new RainBoots());
        MinecraftForge.EVENT_BUS.register(new Scarf());
        MinecraftForge.EVENT_BUS.register(new Juggernaut());
        MinecraftForge.EVENT_BUS.register(new BossMusic());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.CombatStaffs());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.Mantis());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.AmethystArmor());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.FunStaffs());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.Swords());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.Chronos());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.DeltaGear());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.roaring.Roaring());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.world.Lore());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.world.BigBuilds());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.MimicKnights());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.Cyberware());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.HowCute());
        MinecraftForge.EVENT_BUS.register(new ModCommands());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.Noelle());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.JaKidding());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.party.Parties());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.Jets());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.module.Webs());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.core.HangWatch());
        MinecraftForge.EVENT_BUS.register(new com.example.utilitypack.gravity.GravityServer());
    }
}
