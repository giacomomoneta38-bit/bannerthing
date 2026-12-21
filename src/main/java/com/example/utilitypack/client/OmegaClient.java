package com.example.utilitypack.client;

import com.example.utilitypack.core.Colors;
import com.example.utilitypack.module.Jarona;
import com.example.utilitypack.registry.ModSounds;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.joml.Vector3f;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Omega Flowery look: rainbow rings and white sparkles around the player; the theme follows them while active.
 */
public final class OmegaClient {
    private static final Map<Integer, Byte> STATES = new HashMap<>();
    private static final Map<Integer, FollowSound> THEMES = new HashMap<>();

    private OmegaClient() {}

    public static void state(int entityId, byte phase) {
        if (phase <= 0) {
            STATES.remove(entityId);
            Jarona.OMEGA_CLIENT.remove(entityId);
            FollowSound s = THEMES.remove(entityId);
            if (s != null) Minecraft.getInstance().getSoundManager().stop(s);
            return;
        }
        STATES.put(entityId, phase);
        if (phase >= 2) {
            Jarona.OMEGA_CLIENT.add(entityId);
            startTheme(entityId);
        }
    }

    private static void startTheme(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(entityId);
        FollowSound old = THEMES.get(entityId);
        if (e == null || (old != null && !old.isStopped() && mc.getSoundManager().isActive(old))) return;
        FollowSound s = new FollowSound(ModSounds.OMEGA_THEME.get(), e, false, id -> STATES.getOrDefault(id, (byte) 0) >= 2);
        THEMES.put(entityId, s);
        mc.getSoundManager().play(s);
    }

    /** After something cut every sound (the finisher), pick the theme back up. */
    public static void restartSounds() {
        for (Map.Entry<Integer, Byte> en : STATES.entrySet()) {
            if (en.getValue() >= 2) {
                THEMES.remove(en.getKey());
                startTheme(en.getKey());
            }
        }
    }

    public static void clear() {
        STATES.clear();
        CHARGING.clear();
        THEMES.clear();
        Jarona.OMEGA_CLIENT.clear();
    }

    private static final Map<Integer, FollowSound> CHARGING = new HashMap<>();

    /** Sneaking + holding Jarona (not yet Omega) = charging. */
    private static boolean charging(Entity e) {
        return e instanceof net.minecraft.world.entity.player.Player p && p.isAlive() && p.isUsingItem() && p.isCrouching()
                && p.getUseItem().is(com.example.utilitypack.registry.ModItems.JARONA.get()) && !Jarona.OMEGA_CLIENT.contains(p.getId());
    }

    private static void tickCharging(Minecraft mc) {
        CHARGING.values().removeIf(FollowSound::isStopped);
        for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
            if (!charging(p) || CHARGING.containsKey(p.getId())) continue;
            FollowSound s = new FollowSound(ModSounds.OMEGA_POWERING_UP.get(), p, false, id -> {
                Entity e = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(id);
                return e != null && charging(e);
            });
            CHARGING.put(p.getId(), s);
            mc.getSoundManager().play(s);
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) tickCharging(mc);
        if (mc.level == null || STATES.isEmpty()) return;
        for (int id : STATES.keySet()) {
            Entity e = mc.level.getEntity(id);
            if (e == null) continue;
            var r = mc.level.random;
            long t = mc.level.getGameTime();
            // two rainbow rings turning opposite ways around the body
            for (int ring = 0; ring < 2; ring++) {
                double h = ring == 0 ? 0.35 : 1.45;
                double spin = (ring == 0 ? 1 : -1) * t * 0.18;
                for (int i = 0; i < 3; i++) {
                    double a = spin + i * (Math.PI * 2 / 3);
                    float[] c = Colors.hsv(t * 0.02 + i / 3.0 + ring * 0.5, 0.8, 1.0);
                    mc.level.addParticle(new DustParticleOptions(new Vector3f(c[0], c[1], c[2]), 1.1f),
                            e.getX() + Math.cos(a) * 0.95, e.getY() + h, e.getZ() + Math.sin(a) * 0.95, 0, 0, 0);
                }
            }
            // white sparkles drifting up, and the odd starburst
            mc.level.addParticle(ParticleTypes.END_ROD,
                    e.getX() + (r.nextDouble() - 0.5) * 1.6, e.getY() + r.nextDouble() * 2.0, e.getZ() + (r.nextDouble() - 0.5) * 1.6,
                    0, 0.03, 0);
            if (r.nextInt(4) == 0) {
                mc.level.addParticle(ParticleTypes.FIREWORK,
                        e.getX() + (r.nextDouble() - 0.5) * 2.2, e.getY() + 0.3 + r.nextDouble() * 2.0, e.getZ() + (r.nextDouble() - 0.5) * 2.2,
                        0, 0, 0);
            }
            if (r.nextInt(6) == 0) {
                mc.level.addParticle(ParticleTypes.GLOW, e.getX() + (r.nextDouble() - 0.5) * 1.2, e.getY() + 2.1,
                        e.getZ() + (r.nextDouble() - 0.5) * 1.2, 0, 0.02, 0);
            }
        }
    }

}
