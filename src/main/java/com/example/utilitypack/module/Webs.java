package com.example.utilitypack.module;

import com.example.utilitypack.item.WebShooterItem;
import com.example.utilitypack.mixin.ServerGamePacketListenerAccessor;
import com.example.utilitypack.net.Net;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server side of web swinging: shares everyone's web lines, plays the sounds, and keeps swingers from
 * taking fall damage (or getting kicked for "flying") until they land.
 */
public class Webs {
    /** player -> [right anchor, left anchor] (null = no web) */
    private static final Map<UUID, Vec3[]> WEBS = new HashMap<>();
    /** swung recently and haven't touched the ground since */
    private static final Set<UUID> AIRBORNE = new HashSet<>();

    private static boolean holding(ServerPlayer p) {
        return p.getMainHandItem().getItem() instanceof WebShooterItem || p.getOffhandItem().getItem() instanceof WebShooterItem;
    }

    public static void state(ServerPlayer p, int hand, boolean on, Vec3 at) {
        if (hand < 0 || hand > 1) return;
        if (on && (!holding(p) || at.distanceToSqr(p.getEyePosition()) > 80 * 80)) return;
        Vec3[] w = WEBS.computeIfAbsent(p.getUUID(), k -> new Vec3[2]);
        w[hand] = on ? at : null;
        if (on) {
            AIRBORNE.add(p.getUUID());
            p.level().playSound(null, p.getX(), p.getY() + 1.4, p.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.8f, 1.7f);
            p.level().playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.PLAYERS, 0.6f, 1.5f);
        }
        if (w[0] == null && w[1] == null) WEBS.remove(p.getUUID());
        Net.toTrackingAndSelf(p, new Net.WebLine(p.getId(), (byte) hand, on, on ? at.x : 0, on ? at.y : 0, on ? at.z : 0));
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        int tick = event.getServer().getTickCount();
        AIRBORNE.removeIf(id -> {
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(id);
            if (p == null) return true;
            p.fallDistance = 0;
            ((ServerGamePacketListenerAccessor) p.connection).utilitypack$setAboveGroundTickCount(0);
            return p.onGround() && !WEBS.containsKey(id) || p.isInWater();
        });
        WEBS.entrySet().removeIf(e -> {
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(e.getKey());
            if (p == null) return true;
            if (!holding(p)) {
                for (int h = 0; h < 2; h++) Net.toTrackingAndSelf(p, new Net.WebLine(p.getId(), (byte) h, false, 0, 0, 0));
                return true;
            }
            // re-send now and then so people who just came into view see the webs too
            if (tick % 20 == 0) for (int h = 0; h < 2; h++) {
                Vec3 a = e.getValue()[h];
                if (a != null) Net.toTrackingAndSelf(p, new Net.WebLine(p.getId(), (byte) h, true, a.x, a.y, a.z));
            }
            return false;
        });
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        WEBS.remove(event.getEntity().getUUID());
        AIRBORNE.remove(event.getEntity().getUUID());
    }
}
