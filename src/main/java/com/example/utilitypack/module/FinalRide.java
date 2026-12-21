package com.example.utilitypack.module;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Final Ride. Time stops for everyone but the user while the song plays. Each punch lands on a
 * frozen target once (50 % of its max health + 15) but is held until the end. When the song ends
 * the screen goes black for everyone with two subtitle lines, the user dies, time comes back, and
 * every punched target takes its hit, gets launched, and hears the impact.
 */
public class FinalRide {
    public static final ResourceKey<DamageType> DEATH =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UtilityPack.MODID, "final_ride"));
    public static final ResourceKey<DamageType> PUNCH =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UtilityPack.MODID, "final_ride_punch"));

    private static final int SONG_TICKS = 191;              // final_ride.ogg is 9.53 s
    private static final int BLACK_AT = SONG_TICKS;
    private static final int LINE1_AT = BLACK_AT + 20;
    private static final int LINE2_AT = LINE1_AT + 70;
    private static final int KILL_AT = LINE2_AT + 50;
    private static final int END_AT = KILL_AT + 20;

    private record Punch(int entityId, Vec3 dir, float amount) {}

    private static final class Ride {
        final ServerPlayer owner;
        final ServerLevel level;
        final Map<UUID, Punch> punched = new LinkedHashMap<>();
        int t;
        boolean roaring; // stage 4 of the Roaring: the hero's last ride

        Ride(ServerPlayer owner) {
            this.owner = owner;
            this.level = owner.serverLevel();
        }
    }

    private static Ride active;

    public static boolean start(ServerPlayer p) {
        if (active != null || TimeSlow.isFrozen(p)) return false;
        active = new Ride(p);
        active.roaring = com.example.utilitypack.roaring.Roaring.heroRide(p);
        TimeSlow.setStop(p);
        Net.toLevel(p, new Net.Zone(p.getId(), true, 1.0E7f, 1.0f, true));
        Net.toLevel(p, new Net.FinalRideFx(Net.FinalRideFx.START, ""));
        return true;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || active == null) return;
        Ride r = active;
        r.t++;
        boolean ownerGone = r.owner.isRemoved() || r.owner.hasDisconnected();
        if (ownerGone) {
            end(r);
            return;
        }
        // died early to something else: skip straight to the black screen
        if (!r.owner.isAlive() && r.t < BLACK_AT) r.t = BLACK_AT;

        if (r.t == BLACK_AT) send(r, Net.FinalRideFx.BLACK, "");
        else if (r.t == LINE1_AT) send(r, Net.FinalRideFx.LINE, "I wish we could go to the moon...");
        else if (r.t == LINE2_AT) send(r, Net.FinalRideFx.LINE, "Together.");
        else if (r.roaring && r.t == LINE2_AT + 60) send(r, Net.FinalRideFx.LINE, "\u00a76Shine on. Without me.");
        else if (r.t == KILL_AT + (r.roaring ? 60 : 0) && r.owner.isAlive()) {
            DamageSource src = new DamageSource(r.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DEATH));
            r.owner.hurt(src, Float.MAX_VALUE);
            if (r.owner.isAlive()) r.owner.kill();
        } else if (r.t >= END_AT + (r.roaring ? 60 : 0)) end(r);
    }

    private static void send(Ride r, byte phase, String text) {
        Net.toLevel(r.owner, new Net.FinalRideFx(phase, text));
    }

    private static void end(Ride r) {
        active = null;
        TimeSlow.remove(r.owner);
        Net.toLevel(r.owner, new Net.Zone(r.owner.getId(), false, 0, 0, true));
        send(r, Net.FinalRideFx.END, "");

        DamageSource src = new DamageSource(r.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(PUNCH), r.owner);
        for (Punch p : r.punched.values()) {
            Entity e = r.level.getEntity(p.entityId());
            if (!(e instanceof LivingEntity target) || !target.isAlive()) continue;
            target.invulnerableTime = 0;
            target.hurt(src, p.amount());
            target.knockback(3.5, -p.dir().x, -p.dir().z);
            target.setDeltaMovement(target.getDeltaMovement().add(0, 0.7, 0));
            target.hurtMarked = true;
            Vec3 at = target.getBoundingBox().getCenter();
            r.level.playSound(null, at.x, at.y, at.z, ModSounds.DONUT.get(), SoundSource.PLAYERS, 1.5f, 1.0f);
            r.level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            if (r.roaring && com.example.utilitypack.roaring.Roaring.isRideTarget(target)) {
                r.level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 120, 0.4, 0.6, 0.4, 0.35);
                r.level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 3, 0.2, 0.2, 0.2, 0);
                r.level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 2f, 0.7f);
            }
        }
        if (r.roaring) {
            boolean hit = false;
            for (UUID id : r.punched.keySet()) {
                Entity e = r.level.getEntity(id);
                if (e instanceof LivingEntity le && com.example.utilitypack.roaring.Roaring.isRideTarget(le)) hit = true;
            }
            com.example.utilitypack.roaring.Roaring.heroRideEnd(r.owner, hit);
        }
    }

    // ------------------------------------------------------------------ punches during the ride

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onAttack(LivingAttackEvent event) {
        Ride r = active;
        if (r == null) return;
        LivingEntity target = event.getEntity();
        if (target == r.owner || target.level().isClientSide()) return;
        if (event.getSource().getEntity() != r.owner || event.getSource().getDirectEntity() != r.owner) return;
        if (event.getSource().is(PUNCH)) return; // the delayed hit itself
        event.setCanceled(true); // nothing lands until the end
        if (r.punched.containsKey(target.getUUID()) || r.t >= BLACK_AT) return;

        Vec3 d = target.position().subtract(r.owner.position());
        Vec3 dir = new Vec3(d.x, 0, d.z);
        dir = dir.lengthSqr() < 1e-4 ? r.owner.getLookAngle() : dir.normalize();
        r.punched.put(target.getUUID(), new Punch(target.getId(), dir, target.getMaxHealth() * 0.5f + 15f));
        if (r.roaring && com.example.utilitypack.roaring.Roaring.isRideTarget(target)) {
            Vec3 c = target.getBoundingBox().getCenter();
            r.level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 40, 0.3, 0.5, 0.3, 0.2);
            r.level.playSound(null, c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2f, 0.5f);
        }

        Vec3 at = target.getBoundingBox().getCenter();
        r.level.playSound(null, at.x, at.y, at.z, ModSounds.HEAVY_PUNCH.get(), SoundSource.PLAYERS, 1.5f, 1.0f);
        r.level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        r.level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 25, 0.3, 0.3, 0.3, 0.5);
    }

    // ------------------------------------------------------------------ frozen players can't act

    @SubscribeEvent
    public void onAttackEntity(AttackEntityEvent event) {
        if (TimeSlow.isFrozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (TimeSlow.isFrozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (TimeSlow.isFrozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (TimeSlow.isFrozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onHitBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (TimeSlow.isFrozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent event) {
        if (TimeSlow.isFrozen(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player p && TimeSlow.isFrozen(p)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        active = null;
    }
}
