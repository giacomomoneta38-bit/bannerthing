package com.example.trickshot;

import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Trickshot: see where your arrows will land, bend them, and keep score.
 * Needed on the server (for curved shots and hit tracking) and on the clients of players who want it.
 * Everyone else can join without it: the mod adds no items, blocks or sounds.
 */
@Mod(Trickshot.MODID)
public class Trickshot {
    public static final String MODID = "trickshot";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Trickshot() {
        Net.register();
        MinecraftForge.EVENT_BUS.register(new ShotServer());
    }
}
