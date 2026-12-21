package com.example.utilitypack.client;

import com.example.utilitypack.item.RocketBootsItem;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModEnchantments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/**
 * Rocket Boots and Double Jump, on your side.
 * Rocket Boots behave like a jet: hold jump in mid-air and the engine spools up (weak at first, then
 * strong), let go and it spools back down instead of cutting out. Fuel drains while firing and refills
 * on the ground.
 */
public final class JetsClient {
    private static final int FUEL_MAX = 200;      // 10 s of burn
    private static float spool, prevSpool;
    private static int fuel = FUEL_MAX, airTicks;
    private static float sent = -1;
    private static boolean jumpWasDown, doubleJumped;
    private static Hum hum;

    private JetsClient() {}

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        prevSpool = spool;
        if (p == null) return;
        boolean jump = mc.options.keyJump.isDown();
        boolean grounded = p.onGround() || p.isInWater() || p.isInLava() || p.onClimbable() || p.isPassenger() || p.isFallFlying()
                || p.getAbilities().flying || p.isSpectator();
        airTicks = grounded ? 0 : airTicks + 1;
        if (grounded) doubleJumped = false;

        boolean boots = p.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof RocketBootsItem;
        if (boots) {
            if (grounded) fuel = Math.min(FUEL_MAX, fuel + 4);
            boolean firing = !grounded && jump && fuel > 0 && airTicks > 4;
            // a jet: slow to spool up, a moment to spool down
            spool = firing ? Math.min(1f, spool + 0.03f) : Math.max(0f, spool - (grounded ? 0.2f : 0.06f));
            if (firing) fuel--;
            if (spool > 0 && !grounded) {
                Vec3 v = p.getDeltaMovement();
                double thrust = 0.115 * spool + (firing ? 0.02 : 0);
                double vy = Math.min(0.6, v.y + thrust);
                double vx = v.x, vz = v.z;
                if (spool > 0.35f && (p.zza != 0 || p.xxa != 0)) {
                    // some air control while the jets are going
                    Vec3 dir = new Vec3(p.xxa, 0, p.zza).normalize().yRot((float) Math.toRadians(-p.getYRot()));
                    vx += dir.x * 0.025 * spool;
                    vz += dir.z * 0.025 * spool;
                    double hs = Math.sqrt(vx * vx + vz * vz);
                    if (hs > 0.55) {
                        vx *= 0.55 / hs;
                        vz *= 0.55 / hs;
                    }
                }
                p.setDeltaMovement(vx, vy, vz);
                p.fallDistance = 0;
            }
            float report = grounded ? 0 : spool;
            if (Math.abs(report - sent) > 0.1f || (report == 0) != (sent == 0)) {
                Net.CHANNEL.sendToServer(new Net.RocketThrust(report));
                sent = report;
            }
            if (spool > 0.02f && (hum == null || hum.isStopped())) {
                hum = new Hum();
                mc.getSoundManager().play(hum);
            }
        } else {
            spool = 0;
            fuel = FUEL_MAX;
            if (sent > 0) {
                Net.CHANNEL.sendToServer(new Net.RocketThrust(0));
                sent = 0;
            }
            // Double Jump (boots enchantment): press jump again in mid-air, once per jump
            boolean pressed = jump && !jumpWasDown;
            if (pressed && !grounded && !doubleJumped && airTicks > 2
                    && EnchantmentHelper.getEnchantmentLevel(ModEnchantments.DOUBLE_JUMP.get(), p) > 0) {
                doubleJumped = true;
                Vec3 v = p.getDeltaMovement();
                p.setDeltaMovement(v.x * 1.1, 0.5, v.z * 1.1);
                p.fallDistance = 0;
                Net.CHANNEL.sendToServer(new Net.DoubleJump());
            }
        }
        jumpWasDown = jump;
    }

    /** Fuel gauge next to the hotbar while you're wearing the boots and it isn't full. */
    public static void renderHud(GuiGraphics g, int w, int h, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof RocketBootsItem)) return;
        if (fuel >= FUEL_MAX && spool <= 0) return;
        int x = w / 2 + 96, y = h - 22, bh = 20;
        g.fill(x, y, x + 6, y + bh, 0xC0000000);
        int filled = (int) (bh * fuel / (float) FUEL_MAX);
        int col = fuel < FUEL_MAX / 5 ? 0xFFE04030 : 0xFFFFA020;
        g.fill(x + 1, y + bh - filled, x + 5, y + bh, col);
        float s = Mth.lerp(partial, prevSpool, spool);
        if (s > 0) g.fill(x + 7, y + bh - (int) (bh * s), x + 9, y + bh, 0xFF60D0FF);
    }

    public static void reset() {
        spool = prevSpool = 0;
        fuel = FUEL_MAX;
        sent = -1;
    }

    /** The engine noise, louder and higher as it spools up. */
    private static final class Hum extends AbstractTickableSoundInstance {
        Hum() {
            super(SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.01f;
            relative = true;
        }

        @Override
        public void tick() {
            if (spool <= 0.01f || Minecraft.getInstance().player == null) {
                stop();
                return;
            }
            volume = 0.15f + spool * 0.55f;
            pitch = 0.6f + spool * 0.6f;
        }
    }
}
