package com.example.bannerimages;

import com.example.bannerimages.net.BannerNetwork;
import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(BannerImages.MODID)
public class BannerImages {
    public static final String MODID = "bannerimages";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BannerImages() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, BannerConfig.SPEC);
        BannerLootModifier.REGISTER.register(FMLJavaModLoadingContext.get().getModEventBus());
        BannerNetwork.init();
    }
}
