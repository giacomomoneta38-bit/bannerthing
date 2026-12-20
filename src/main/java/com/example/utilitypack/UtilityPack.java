package com.example.utilitypack;

import com.example.utilitypack.module.AutoSmelt;
import com.example.utilitypack.module.Overclock;
import com.example.utilitypack.module.TreeChopper;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Small server-side utilities. Nothing here needs to be installed on the client. */
@Mod(UtilityPack.MODID)
public class UtilityPack {
    public static final String MODID = "utilitypack";
    public static final Logger LOGGER = LogUtils.getLogger();

    public UtilityPack() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, UtilityConfig.SPEC);

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        AutoSmelt.ENCHANTMENTS.register(modBus);
        AutoSmelt.LOOT.register(modBus);

        MinecraftForge.EVENT_BUS.register(new TreeChopper());
        MinecraftForge.EVENT_BUS.register(new Overclock());
    }
}
