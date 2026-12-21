package com.example.utilitypack.module;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.net.Net;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Which song plays during Ender Dragon / Wither fights. Set with /bossmusic; stored in the config. */
public class BossMusic {
    public static void sync(ServerPlayer p) {
        boolean on = UtilityConfig.bossMusicOn();
        Net.toPlayer(p, new Net.BossSongs(on ? UtilityConfig.dragonMusic() : "", on ? UtilityConfig.witherMusic() : ""));
    }

    public static void syncAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(p);
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) sync(p);
    }
}
