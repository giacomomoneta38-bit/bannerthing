package com.example.utilitypack.module;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.image.ImageDownloader;
import com.example.utilitypack.image.ImageException;
import com.example.utilitypack.image.ImageProcessor;
import com.example.utilitypack.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * /juggernaut: turn a player into a "boss" with a big health bar (icon + long bar) that everyone
 * sees, optional extra health, and boss music for everyone. Set up in a GUI; the icon can be the
 * player's face or any image from a link, cropped in an editor.
 */
public class Juggernaut {
    private static final UUID HEALTH_ID = UUID.fromString("5a1e7c3d-2b4f-4e8a-9c6d-7f0e1a2b3c4d");
    private static final int ICON_SIZE = 64;
    private static final long MAX_DOWNLOAD = 10L * 1024 * 1024;

    public record Settings(UUID target, String display, int color, float maxHealth, String music, boolean loop,
                           boolean removeOnDeath, byte iconMode, byte[] icon) {}

    private static final Map<UUID, Settings> JUGGS = new LinkedHashMap<>();
    private static final Map<UUID, float[]> LAST_SENT = new HashMap<>();
    /** admin -> original bytes of the image they're editing */
    private static final Map<UUID, byte[]> SESSIONS = new HashMap<>();
    private static final ExecutorService DOWNLOADS = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "utilitypack-juggernaut-download");
        t.setDaemon(true);
        return t;
    });

    // ------------------------------------------------------------------ GUI flow

    public static void open(ServerPlayer admin) {
        List<String> names = new ArrayList<>();
        for (ServerPlayer p : admin.server.getPlayerList().getPlayers()) names.add(p.getGameProfile().getName());
        List<String> juggs = new ArrayList<>();
        for (UUID id : JUGGS.keySet()) {
            ServerPlayer p = admin.server.getPlayerList().getPlayer(id);
            if (p != null) juggs.add(p.getGameProfile().getName());
        }
        Net.toPlayer(admin, new Net.JuggOpen(names, juggs));
    }

    public static void loadImage(ServerPlayer admin, String url) {
        MinecraftServer server = admin.server;
        UUID id = admin.getUUID();
        DOWNLOADS.submit(() -> {
            byte[] bytes;
            byte[] preview;
            String error = "";
            try {
                bytes = ImageDownloader.download(url.trim(), MAX_DOWNLOAD, false);
                preview = ImageProcessor.preview(bytes);
            } catch (ImageException e) {
                bytes = null;
                preview = new byte[0];
                error = e.getMessage();
            } catch (Exception e) {
                bytes = null;
                preview = new byte[0];
                error = "Couldn't load that image.";
                UtilityPack.LOGGER.warn("Juggernaut icon download failed", e);
            }
            byte[] fb = bytes, fp = preview;
            String fe = error;
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p == null) return;
                if (fb != null) SESSIONS.put(id, fb);
                Net.toPlayer(p, new Net.JuggImage(fp, fe));
            });
        });
    }

    public static void apply(ServerPlayer admin, Net.JuggApply m) {
        ServerPlayer target = admin.server.getPlayerList().getPlayerByName(m.target());
        if (target == null) {
            admin.displayClientMessage(Component.literal("Juggernaut: that player isn't online.").withStyle(ChatFormatting.RED), false);
            return;
        }
        Settings old = JUGGS.get(target.getUUID());
        byte[] icon = old != null ? old.icon() : new byte[0];
        if (m.iconMode() == 2 && m.newImage()) {
            byte[] src = SESSIONS.get(admin.getUUID());
            if (src == null) {
                admin.displayClientMessage(Component.literal("Juggernaut: load an image first.").withStyle(ChatFormatting.RED), false);
                return;
            }
            try {
                ImageProcessor.Crop crop = new ImageProcessor.Crop(m.cx(), m.cy(), m.zoom(), m.zoom(), 0, false, false, 0x101010);
                icon = ImageProcessor.normalize(src, crop, new ImageProcessor.Target(ICON_SIZE, ICON_SIZE));
            } catch (ImageException e) {
                admin.displayClientMessage(Component.literal("Juggernaut: " + e.getMessage()).withStyle(ChatFormatting.RED), false);
                return;
            }
        }
        if (m.iconMode() != 2) icon = new byte[0];
        String display = m.display().isBlank() ? target.getGameProfile().getName() : m.display().trim();
        if (display.length() > 40) display = display.substring(0, 40);
        Settings s = new Settings(target.getUUID(), display, m.color(), m.maxHealth(), m.music(), m.loop(),
                m.removeOnDeath(), m.iconMode(), icon);
        JUGGS.put(target.getUUID(), s);
        applyHealth(target, s, true);
        broadcast(admin.server, s);
        LAST_SENT.remove(target.getUUID());
        admin.displayClientMessage(Component.literal(target.getGameProfile().getName() + " is now a Juggernaut.").withStyle(ChatFormatting.GOLD), false);
    }

    public static void clear(ServerPlayer admin, String name) {
        ServerPlayer target = admin.server.getPlayerList().getPlayerByName(name);
        UUID id = target != null ? target.getUUID() : null;
        if (id == null || !JUGGS.containsKey(id)) {
            admin.displayClientMessage(Component.literal("Juggernaut: " + name + " isn't a Juggernaut.").withStyle(ChatFormatting.RED), false);
            return;
        }
        remove(admin.server, id);
        admin.displayClientMessage(Component.literal(name + " is no longer a Juggernaut.").withStyle(ChatFormatting.GRAY), false);
    }

    private static void remove(MinecraftServer server, UUID id) {
        JUGGS.remove(id);
        LAST_SENT.remove(id);
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) {
            AttributeInstance a = p.getAttribute(Attributes.MAX_HEALTH);
            if (a != null) a.removeModifier(HEALTH_ID);
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
        for (ServerPlayer o : server.getPlayerList().getPlayers()) Net.toPlayer(o, new Net.JuggRemove(id));
    }

    private static void applyHealth(ServerPlayer p, Settings s, boolean heal) {
        AttributeInstance a = p.getAttribute(Attributes.MAX_HEALTH);
        if (a == null) return;
        a.removeModifier(HEALTH_ID);
        if (s.maxHealth() > 0) {
            double extra = s.maxHealth() - a.getValue();
            if (extra != 0) a.addTransientModifier(new AttributeModifier(HEALTH_ID, "utilitypack.juggernaut", extra, AttributeModifier.Operation.ADDITION));
        }
        if (heal) p.setHealth(p.getMaxHealth());
        else if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static Net.JuggState state(Settings s) {
        return new Net.JuggState(s.target(), s.display(), s.color(), s.iconMode(), s.icon(), s.music(), s.loop());
    }

    private static void broadcast(MinecraftServer server, Settings s) {
        Net.JuggState msg = state(s);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) Net.toPlayer(o, msg);
    }

    // ------------------------------------------------------------------ upkeep

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || JUGGS.isEmpty()) return;
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 3 != 0) return;
        for (Settings s : JUGGS.values()) {
            ServerPlayer p = server.getPlayerList().getPlayer(s.target());
            float hp = p == null ? 0 : p.getHealth();
            float max = p == null ? 1 : p.getMaxHealth();
            float[] last = LAST_SENT.get(s.target());
            if (last != null && last[0] == hp && last[1] == max) continue;
            LAST_SENT.put(s.target(), new float[]{hp, max});
            Net.JuggHealth msg = new Net.JuggHealth(s.target(), hp, max);
            for (ServerPlayer o : server.getPlayerList().getPlayers()) Net.toPlayer(o, msg);
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        for (Settings s : JUGGS.values()) Net.toPlayer(p, state(s));
        LAST_SENT.clear(); // resend health to everyone, the newcomer included
        Settings mine = JUGGS.get(p.getUUID());
        if (mine != null) applyHealth(p, mine, false);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Settings mine = JUGGS.get(p.getUUID());
        if (mine != null) applyHealth(p, mine, true);
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Settings s = JUGGS.get(p.getUUID());
        if (s != null && s.removeOnDeath()) p.server.execute(() -> remove(p.server, p.getUUID()));
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SESSIONS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        JUGGS.clear();
        LAST_SENT.clear();
        SESSIONS.clear();
    }
}
