package com.example.utilitypack.core;

import com.example.utilitypack.UtilityPack;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Hang detector. If the server stops ticking for 10 s (and isn't just paused), writes what the server
 * thread is doing into the log and into utilitypack-hang-*.txt in the game folder, so a freeze can be
 * tracked down. Does nothing to the game itself.
 */
public class HangWatch {
    private static volatile Thread watcher;

    @SubscribeEvent
    public void onStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        Thread serverThread = server.getRunningThread();
        Thread t = new Thread(() -> {
            int lastTick = -1;
            long since = System.currentTimeMillis();
            long nextDump = 0;
            while (!Thread.currentThread().isInterrupted() && server.isRunning()) {
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    return;
                }
                int tick = server.getTickCount();
                long now = System.currentTimeMillis();
                if (tick != lastTick) {
                    lastTick = tick;
                    since = now;
                    nextDump = 0;
                    continue;
                }
                long stalled = now - since;
                if (stalled < 10_000 || now < nextDump) continue;
                StackTraceElement[] stack = serverThread.getStackTrace();
                if (idle(stack)) continue; // paused (singleplayer menu) or just sleeping between ticks
                nextDump = now + 60_000;
                StringBuilder sb = new StringBuilder();
                sb.append("Utility Pack hang detector: the server hasn't finished a tick for ").append(stalled / 1000)
                        .append(" s (tick ").append(tick).append("). Server thread is ").append(serverThread.getState()).append(":\n");
                for (StackTraceElement e : stack) sb.append("    at ").append(e).append('\n');
                UtilityPack.LOGGER.error(sb.toString());
                try {
                    String name = "utilitypack-hang-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".txt";
                    Files.writeString(Path.of(name), sb.toString(), StandardCharsets.UTF_8);
                } catch (IOException ignored) {
                }
            }
        }, "Utility Pack hang watch");
        t.setDaemon(true);
        t.start();
        watcher = t;
    }

    /** A paused or idle server waits between ticks in one of these; a stuck tick is somewhere in game code. */
    private static boolean idle(StackTraceElement[] stack) {
        for (int i = 0; i < Math.min(stack.length, 15); i++) {
            String s = stack[i].toString();
            if (s.contains("waitUntilNextTick") || s.contains("managedBlock")) return true;
        }
        return false;
    }

    @SubscribeEvent
    public void onStopping(ServerStoppingEvent event) {
        Thread t = watcher;
        if (t != null) t.interrupt();
        watcher = null;
    }
}
