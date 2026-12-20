package com.example.utilitypack;

import com.example.utilitypack.module.TreeChopper;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

/** Small server-side utilities. Nothing here needs to be installed on the client. */
@Mod(UtilityPack.MODID)
public class UtilityPack {
    public static final String MODID = "utilitypack";
    public static final Logger LOGGER = LogUtils.getLogger();

    public UtilityPack() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, UtilityConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(new TreeChopper());
    }
}
