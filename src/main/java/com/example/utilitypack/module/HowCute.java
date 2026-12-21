package com.example.utilitypack.module;

import com.example.utilitypack.net.Net;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** /howcute: the two players and anyone within 30 blocks of them get the pink "BEST FRIENDS <3" screen and the song; the pair glow with hearts. */
public class HowCute {
    public static final int TICKS = 397; // how_cute.ogg, 19.8 s

    private record Pair(UUID a, UUID b, long end) {}

    private static final List<Pair> PAIRS = new ArrayList<>();

    public static void start(ServerPlayer a, ServerPlayer b) {
        PAIRS.add(new Pair(a.getUUID(), b.getUUID(), a.server.overworld().getGameTime() + TICKS));
        Net.HowCute msg = new Net.HowCute(a.getGameProfile().getName(), b.getGameProfile().getName(), TICKS);
        // the pair, plus anyone within 30 blocks of either of them
        for (ServerPlayer p : a.server.getPlayerList().getPlayers()) {
            if (p == a || p == b || near(p, a) || near(p, b)) Net.toPlayer(p, msg);
        }
    }

    private static boolean near(ServerPlayer p, ServerPlayer q) {
        return p.level() == q.level() && p.distanceToSqr(q) <= 30 * 30;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PAIRS.isEmpty()) return;
        long now = event.getServer().overworld().getGameTime();
        PAIRS.removeIf(p -> now > p.end());
        if (now % 4 != 0) return;
        for (Pair pair : PAIRS) {
            for (UUID id : new UUID[]{pair.a(), pair.b()}) {
                ServerPlayer p = event.getServer().getPlayerList().getPlayer(id);
                if (p != null) p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 2.1, p.getZ(), 2, 0.5, 0.3, 0.5, 0.0);
            }
        }
    }
}
