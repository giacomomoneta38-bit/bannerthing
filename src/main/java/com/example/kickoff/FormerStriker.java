package com.example.kickoff;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * /formerstriker &lt;player&gt;: their next shot is the Former Striker. The charge is already full and the shot is
 * forced dead straight; they let go of right-click and the cutscene plays (their body, the camera, the music),
 * the ball follows the animation, and at the strike it leaves at a speed nothing else in the game comes close to.
 */
public class FormerStriker {
    /** Blocks per tick: the strongest direct shot in the game by a long way (a Strong Ball super shot is 3.6). */
    public static final double SPEED = 6.0;

    private static final Set<UUID> ARMED = new HashSet<>();
    private static final Map<UUID, Run> RUNS = new HashMap<>();
    private static Track track;

    private record Track(int launchTick, int totalTicks, List<Vec3> ball, Vec3 dir) {}

    private static final class Run {
        final ServerPlayer player;
        final SoccerBall ball;
        final Vec3 origin;
        final float yaw;
        int t;

        Run(ServerPlayer player, SoccerBall ball) {
            this.player = player;
            this.ball = ball;
            this.origin = player.position();
            this.yaw = player.getYRot();
        }

        /** The player's own frame (right, up, back from their feet) into the world. */
        Vec3 world(Vec3 v) {
            double th = Math.toRadians(180 - yaw), c = Math.cos(th), s = Math.sin(th);
            return origin.add(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
        }

        Vec3 turn(Vec3 v) {
            return world(v).subtract(origin);
        }
    }

    private static Track track() {
        if (track != null) return track;
        try (var in = FormerStriker.class.getResourceAsStream("/data/kickoff/cutscenes/former_striker.json")) {
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            List<Vec3> ball = new ArrayList<>();
            for (var e : o.getAsJsonArray("ball")) {
                JsonArray a = e.getAsJsonArray();
                ball.add(new Vec3(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()));
            }
            JsonArray d = o.getAsJsonArray("direction");
            track = new Track(o.get("launch_tick").getAsInt(), o.get("total_ticks").getAsInt(), ball,
                    new Vec3(d.get(0).getAsDouble(), d.get(1).getAsDouble(), d.get(2).getAsDouble()));
        } catch (Exception e) {
            throw new RuntimeException("Kickoff: couldn't read the Former Striker cutscene", e);
        }
        return track;
    }

    public static boolean armed(ServerPlayer p) {
        return ARMED.contains(p.getUUID());
    }

    public static boolean inCutscene(ServerPlayer p) {
        return RUNS.containsKey(p.getUUID());
    }

    public static boolean scripting(SoccerBall b) {
        for (Run r : RUNS.values()) if (r.ball == b) return true;
        return false;
    }

    /** They let go of the shot: roll it. */
    public static void start(ServerPlayer p, SoccerBall ball) {
        ARMED.remove(p.getUUID());
        Net.to(p, new Net.ArmedPacket(false));
        Run r = new Run(p, ball);
        RUNS.put(p.getUUID(), r);
        ball.beginScript();
        ball.scriptTo(r.world(track().ball().get(0)));
        Net.toTrackingAndSelf(p, new Net.CutscenePacket(p.getId(), true, r.origin.x, r.origin.y, r.origin.z, r.yaw));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), Kickoff.FORMER_STRIKER.get(), SoundSource.PLAYERS, 4f, 1f);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RUNS.isEmpty()) return;
        Track tr = track();
        Iterator<Run> it = RUNS.values().iterator();
        while (it.hasNext()) {
            Run r = it.next();
            ServerPlayer p = r.player;
            if (p.isRemoved() || !p.isAlive() || r.ball.isRemoved()) {
                end(r);
                it.remove();
                continue;
            }
            int t = r.t++;
            // they're in the cutscene: held where they stood
            if (p.position().distanceToSqr(r.origin) > 0.01) p.teleportTo(r.origin.x, r.origin.y, r.origin.z);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
            if (t < tr.launchTick()) r.ball.scriptTo(r.world(tr.ball().get(Math.min(t, tr.ball().size() - 1))));
            else if (t == tr.launchTick()) r.ball.formerStrike(p, r.turn(tr.dir()).normalize().scale(SPEED));
            if (t >= tr.totalTicks()) {
                end(r);
                it.remove();
            }
        }
    }

    private static void end(Run r) {
        if (!r.ball.isRemoved()) r.ball.endScript();
        if (!r.player.isRemoved()) Net.toTrackingAndSelf(r.player, new Net.CutscenePacket(r.player.getId(), false, 0, 0, 0, 0));
    }

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("formerstriker").requires(s -> s.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    ARMED.add(p.getUUID());
                    Net.to(p, new Net.ArmedPacket(true));
                    c.getSource().sendSuccess(() -> Component.literal(p.getGameProfile().getName() + "'s next shot is the Former Striker."), true);
                    return 1;
                })));
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ARMED.remove(event.getEntity().getUUID());
    }
}
