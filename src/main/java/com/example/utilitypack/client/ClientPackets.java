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
        ClientTimeSlow.setZone(m.entityId(), m.active(), m.radius(), m.slow());
        if (m.active()) SandevistanLoop.start(m.entityId());
    }

    public static void trail(Net.Trail m) {
        Afterimages.start(m.entityId(), m.style(), m.ticks());
    }

    // ---------------------------------------------------------------- Jarona dash

    private static Vec3 dashDir = Vec3.ZERO;
    private static float dashSpeed;
    private static int dashTicks;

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
    }

    /** Start of client tick, before the player moves. */
    public static void tickDash() {
        if (dashTicks <= 0) return;
        Player p = Minecraft.getInstance().player;
        if (p == null) {
            dashTicks = 0;
            return;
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

    public static void reset() {
        dashTicks = 0;
        flash = prevFlash = 0;
        if (muteUntil >= 0) Minecraft.getInstance().getSoundManager().resume();
        muteUntil = -1;
    }
}
