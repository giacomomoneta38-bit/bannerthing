package com.example.utilitypack;

import com.example.utilitypack.module.AutoSmelt;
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
        ModItems.ITEMS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModEnchantments.ENCHANTMENTS.register(modBus);
        AutoSmelt.LOOT.register(modBus);
        Net.init();

        MinecraftForge.EVENT_BUS.register(new TreeChopper());
        MinecraftForge.EVENT_BUS.register(new Overclock());
        MinecraftForge.EVENT_BUS.register(new Parry());
        MinecraftForge.EVENT_BUS.register(new Jarona());
        MinecraftForge.EVENT_BUS.register(new FinalRide());
        MinecraftForge.EVENT_BUS.register(new ModCommands());
    }
}
