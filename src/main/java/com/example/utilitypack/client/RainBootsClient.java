package com.example.utilitypack.client;

import com.example.utilitypack.module.RainBoots;
import com.example.utilitypack.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;

/** Tap jump in mid-air while it rains on you (wearing Rain Boots) to hop off a raindrop. */
public final class RainBootsClient {
    private static boolean wasDown;
    private static int cooldown;

    private RainBootsClient() {}

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (cooldown > 0) cooldown--;
        if (p == null || mc.screen != null) {
            wasDown = false;
            return;
        }
        boolean down = mc.options.keyJump.isDown();
        boolean pressed = down && !wasDown;
        wasDown = down;
        if (!pressed || cooldown > 0) return;
        if (p.onGround() || p.isInWater() || p.isPassenger() || p.getAbilities().flying || p.onClimbable()) return;
        if (!RainBoots.wearing(p) || !RainBoots.inRain(p)) return;

        cooldown = RainBoots.HOP_COOLDOWN;
        p.setDeltaMovement(p.getDeltaMovement().x, 0.432, p.getDeltaMovement().z);
        p.fallDistance = 0;
        for (int i = 0; i < 6; i++) {
            mc.level.addParticle(ParticleTypes.SPLASH, p.getX() + (p.getRandom().nextDouble() - 0.5) * 0.6, p.getY(),
                    p.getZ() + (p.getRandom().nextDouble() - 0.5) * 0.6, 0, 0.05, 0);
        }
        Net.CHANNEL.sendToServer(new Net.RainStep());
    }
}
