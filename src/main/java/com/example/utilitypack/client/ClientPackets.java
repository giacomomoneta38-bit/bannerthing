package com.example.utilitypack.client;

import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Client-side handling of server packets. Only ever loaded on the client. */
public final class ClientPackets {
    private ClientPackets() {}

    // ---------------------------------------------------------------- time fields

    public static void zone(Net.Zone m) {
        ClientTimeSlow.setZone(m.entityId(), m.active(), m.radius(), m.slow(), m.stop());
        if (m.active() && !m.stop()) SandevistanLoop.start(m.entityId());
    }

    public static void trail(Net.Trail m) {
        Afterimages.start(m.entityId(), m.style(), m.ticks());
        Minecraft mc = Minecraft.getInstance();
        if (m.style() == Net.Trail.FLASH && mc.player != null && m.entityId() == mc.player.getId()) ClientEvents.jaronaWindup = m.ticks();
    }

    // ---------------------------------------------------------------- Jarona dash

    private static Vec3 dashDir = Vec3.ZERO;
    private static float dashSpeed;
    private static int dashTicks;
    private static boolean dashSteer;

    public static void dash(Net.Dash m) {
        Player p = Minecraft.getInstance().player;
        if (m.ticks() <= 0) {
            if (dashTicks > 0 && p != null) p.setDeltaMovement(p.getDeltaMovement().scale(0.3));
            dashTicks = 0;
            return;
        }
        dashDir = new Vec3(m.dx(), m.dy(), m.dz());
        dashSpeed = m.speed();
        dashTicks = m.ticks();
        dashSteer = m.steer();
    }

    /** Start of client tick, before the player moves. */
    public static void tickDash() {
        if (dashTicks <= 0) return;
        Player p = Minecraft.getInstance().player;
        if (p == null) {
            dashTicks = 0;
            return;
        }
        if (dashSteer) {
            // Last Jarona: curve toward where you look (kept fairly flat, like the start)
            Vec3 look = p.getLookAngle();
            double y = Math.max(-0.45, Math.min(0.45, look.y));
            Vec3 want = new Vec3(look.x, y, look.z);
            if (want.lengthSqr() > 1e-4) dashDir = dashDir.scale(0.86).add(want.normalize().scale(0.14)).normalize();
        }
        p.setDeltaMovement(dashDir.scale(dashSpeed));
        p.fallDistance = 0;
        if (--dashTicks == 0) p.setDeltaMovement(p.getDeltaMovement().scale(0.3));
    }

    // ---------------------------------------------------------------- parry

    private static final int PARRY_SOUND_TICKS = 15; // parry_hit is about 0.71 s
    private static long muteUntil = -1;
    private static int flash, prevFlash;

    public static void parry() {
        Minecraft mc = Minecraft.getInstance();
        var sounds = mc.getSoundManager();
        sounds.stop(ModSounds.PARRY_ACTIVATE.getId(), null);
        sounds.pause(); // everything currently playing freezes...
        sounds.play(SimpleSoundInstance.forUI(ModSounds.PARRY_HIT.get(), 1.0f, 1.0f)); // ...except this
        muteUntil = ClientTimeSlow.counter() + PARRY_SOUND_TICKS;
        flash = prevFlash = 6;
    }

    /** True while the parry sound plays: every other new sound is dropped. */
    public static boolean muting() {
        return muteUntil >= 0;
    }

    public static void tickParry() {
        prevFlash = flash;
        if (flash > 0) flash--;
        if (muteUntil >= 0 && ClientTimeSlow.counter() >= muteUntil) {
            muteUntil = -1;
            Minecraft.getInstance().getSoundManager().resume();
        }
    }

    /** 0..1 white screen flash. */
    public static float flash(float partial) {
        return (prevFlash + (flash - prevFlash) * partial) / 6f;
    }

    // ---------------------------------------------------------------- Final Ride

    private static boolean black;
    private static String line;
    private static int lineAge;
    private static net.minecraft.client.resources.sounds.SoundInstance song;

    public static void finalRide(Net.FinalRideFx m) {
        Minecraft mc = Minecraft.getInstance();
        switch (m.phase()) {
            case Net.FinalRideFx.START -> {
                if (song != null) mc.getSoundManager().stop(song);
                song = SimpleSoundInstance.forUI(ModSounds.FINAL_RIDE.get(), 1.0f, 1.0f);
                mc.getSoundManager().play(song);
            }
            case Net.FinalRideFx.BLACK -> black = true;
            case Net.FinalRideFx.LINE -> {
                black = true;
                line = m.text();
                lineAge = 0;
            }
            default -> {
                black = false;
                line = null;
            }
        }
    }

    public static void tickFinalRide() {
        if (line != null) lineAge++;
    }

    /** Black screen with our own subtitle, drawn over everything. */
    public static void renderFinalRide(net.minecraft.client.gui.GuiGraphics g, int w, int h, float partial) {
        if (!black) return;
        g.fill(0, 0, w, h, 0xFF000000);
        if (line == null) return;
        Minecraft mc = Minecraft.getInstance();
        float a = Math.min(1f, (lineAge + partial) / 15f);
        int alpha = Math.max(4, (int) (a * 255));
        float scale = 1.5f;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(w / 2f, h * 0.72f, 0);
        pose.scale(scale, scale, 1f);
        int tw = mc.font.width(line);
        g.drawString(mc.font, line, -tw / 2, 0, (alpha << 24) | 0xF2F2F2, false);
        pose.popPose();
    }

    public static void reset() {
        black = false;
        line = null;
        dashTicks = 0;
        flash = prevFlash = 0;
        if (muteUntil >= 0) Minecraft.getInstance().getSoundManager().resume();
        muteUntil = -1;
    }
}
