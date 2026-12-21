package com.example.utilitypack.module;

import com.example.utilitypack.item.RocketBootsItem;
import com.example.utilitypack.mixin.ServerGamePacketListenerAccessor;
import com.example.utilitypack.registry.ModEnchantments;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server side of Rocket Boots and Double Jump. Movement happens on the client (like vanilla jumping);
 * the server keeps fall damage and the floating-kick out of it, and shows the flames to everyone.
 */
public class Jets {
    /** player -> current jet power 0..1 (0 = off) */
    private static final Map<UUID, Float> THRUST = new HashMap<>();

    public static void thrust(ServerPlayer p, float power) {
        if (!(p.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof RocketBootsItem)) power = 0;
        Float was = THRUST.get(p.getUUID());
        if (power <= 0.01f) {
            THRUST.remove(p.getUUID());
            return;
        }
        if (was == null) p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7f, 0.7f);
        THRUST.put(p.getUUID(), Math.min(1f, power));
    }

    public static void doubleJump(ServerPlayer p) {
        if (EnchantmentHelper.getEnchantmentLevel(ModEnchantments.DOUBLE_JUMP.get(), p) <= 0) return;
        p.fallDistance = 0;
        ServerLevel l = p.serverLevel();
        l.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 10, 0.3, 0.05, 0.3, 0.02);
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.35f, 1.8f);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || THRUST.isEmpty()) return;
        THRUST.entrySet().removeIf(e -> {
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isAlive() || !(p.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof RocketBootsItem)) return true;
            float power = e.getValue();
            p.fallDistance = 0;
            ((ServerGamePacketListenerAccessor) p.connection).utilitypack$setAboveGroundTickCount(0);
            ServerLevel l = p.serverLevel();
            // a jet under each foot
            float yaw = (float) Math.toRadians(p.yBodyRot);
            Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw)).scale(0.15);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 f = p.position().add(side.scale(s));
                l.sendParticles(ParticleTypes.FLAME, f.x, f.y - 0.05, f.z, 1 + (int) (power * 2), 0.03, 0.02, 0.03, 0.01);
                if (l.random.nextFloat() < power) l.sendParticles(ParticleTypes.SMOKE, f.x, f.y - 0.2, f.z, 1, 0.05, 0.05, 0.05, 0.01);
                if (power > 0.8f && l.random.nextInt(3) == 0) l.sendParticles(ParticleTypes.SMALL_FLAME, f.x, f.y - 0.3, f.z, 1, 0.02, 0.1, 0.02, 0);
            }
            if (p.tickCount % 6 == 0) l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BLAZE_BURN, SoundSource.PLAYERS, 0.25f + power * 0.35f, 0.6f + power * 0.5f);
            return false;
        });
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        THRUST.remove(event.getEntity().getUUID());
    }
}
