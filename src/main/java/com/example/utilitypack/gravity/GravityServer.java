package com.example.utilitypack.gravity;

import com.example.utilitypack.mixin.ServerGamePacketListenerAccessor;
import com.example.utilitypack.net.Net;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Players standing on walls/ceilings: no fall damage, no "flying" kick, and everyone sees them turned. */
public class GravityServer {
    private static final Set<UUID> ON_SURFACE = new HashSet<>();

    public static void state(ServerPlayer p, int face, float yaw, float pitch) {
        if (face < 0 || face > 5) return;
        if (face == 0) ON_SURFACE.remove(p.getUUID());
        else ON_SURFACE.add(p.getUUID());
        p.fallDistance = 0;
        Net.toTracking(p, new Net.GravityOther(p.getId(), (byte) face, yaw, pitch));
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ON_SURFACE.isEmpty()) return;
        ON_SURFACE.removeIf(id -> {
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(id);
            if (p == null) return true;
            p.fallDistance = 0;
            ((ServerGamePacketListenerAccessor) p.connection).utilitypack$setAboveGroundTickCount(0);
            return false;
        });
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ON_SURFACE.remove(event.getEntity().getUUID());
    }
}
