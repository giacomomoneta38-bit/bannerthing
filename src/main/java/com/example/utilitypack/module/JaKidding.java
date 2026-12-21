package com.example.utilitypack.module;

import com.example.utilitypack.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Jarona's base-form hold: hold right-click as long as you like, Jarona fires when you let go.
 * Left-click while holding cancels it ("ja kidding!"), and a hit in the next half second misses:
 * you blink a few blocks back instead.
 */
public class JaKidding {
    private static final int DODGE_TICKS = 10;
    /** Players holding a base-form Jarona (fires on release). */
    private static final Set<UUID> HOLDING = new HashSet<>();
    /** player -> last tick of their dodge */
    private static final Map<UUID, Long> DODGE = new HashMap<>();

    public static void beginHold(ServerPlayer p) {
        HOLDING.add(p.getUUID());
    }

    public static boolean holding(ServerPlayer p) {
        return HOLDING.contains(p.getUUID());
    }

    /** Let go: true if this was a base-form hold (so fire). */
    public static boolean release(ServerPlayer p) {
        return HOLDING.remove(p.getUUID());
    }

    /** Left-click while holding. */
    public static void cancel(ServerPlayer p) {
        if (!HOLDING.remove(p.getUUID())) return;
        p.stopUsingItem();
        ServerLevel l = p.serverLevel();
        l.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.JAKIDDING.get(), SoundSource.PLAYERS, 1.4f, 1f);
        DODGE.put(p.getUUID(), l.getGameTime() + DODGE_TICKS);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Long until = DODGE.get(p.getUUID());
        if (until == null) return;
        ServerLevel l = p.serverLevel();
        if (l.getGameTime() > until) {
            DODGE.remove(p.getUUID());
            return;
        }
        event.setCanceled(true);
        DODGE.remove(p.getUUID()); // one dodge per cancel
        Vec3 from = p.position();
        Vec3 back = p.getLookAngle().multiply(1, 0, 1);
        back = back.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : back.normalize().scale(-1);
        Vec3 to = from;
        for (double d = 4; d >= 1; d -= 0.5) { // as far back as there's room, up to 4 blocks
            Vec3 c = from.add(back.scale(d));
            if (l.noCollision(p, p.getBoundingBox().move(c.subtract(from)))) {
                to = c;
                break;
            }
        }
        l.sendParticles(ParticleTypes.END_ROD, from.x, from.y + 1, from.z, 20, 0.3, 0.6, 0.3, 0.05);
        p.teleportTo(to.x, to.y, to.z);
        p.invulnerableTime = Math.max(p.invulnerableTime, 10);
        l.sendParticles(ParticleTypes.CLOUD, to.x, to.y + 0.5, to.z, 10, 0.3, 0.3, 0.3, 0.02);
        l.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.6f);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        HOLDING.remove(event.getEntity().getUUID());
        DODGE.remove(event.getEntity().getUUID());
    }
}
