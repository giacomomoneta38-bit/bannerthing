package com.example.utilitypack.module;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.core.Homing;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModEnchantments;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * ULTRAKILL-style parry. Right-click a sword with Parry to open a short window of full i-frames.
 * A projectile that hits you inside it does nothing to you; it flies back at twice the speed it hit you with, gently
 * homing on whoever shot it.
 */
public class Parry {
    /** After a successful parry you are fully immune for this long (ticks). */
    private static final int IMMUNE_TICKS = 10;
    /** Parry III: the extra window each parry gives you (0.2 s). */
    private static final int CHAIN_TICKS = 4;
    /** Reflected projectiles home for this long (ticks). */
    private static final int HOMING_TICKS = 60;

    private record Homer(ServerLevel level, UUID projectile, int targetId, long until, UUID parrier, long ignoreParrierUntil) {}

    /** player -> last tick of their parry window */
    private static final Map<UUID, Long> WINDOWS = new HashMap<>();
    /** player -> last tick of post-parry immunity */
    private static final Map<UUID, Long> IMMUNE = new HashMap<>();
    /** projectile -> homing data */
    private static final Map<UUID, Homer> HOMING = new HashMap<>();

    // ------------------------------------------------------------------ opening the window

    /** Ticks added to every window to cover the trip from your click to the server. */
    private static final int LATENCY_GRACE = 2;
    /** player -> first tick they may parry again */
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    /**
     * Called from the client's right-click (ParryRequest), whatever you're looking at: air, a block,
     * or an entity. While the window is open you have full i-frames; projectiles get sent back.
     */
    public static void open(ServerPlayer p) {
        if (TimeSlow.isFrozen(p) || !p.isAlive() || p.isSpectator()) return;
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof SwordItem)) return;
        int level = EnchantmentHelper.getTagEnchantmentLevel(ModEnchantments.PARRY.get(), stack);
        if (level <= 0) return;
        long now = p.level().getGameTime();
        Long next = NEXT.get(p.getUUID());
        if (next != null && now < next) return;

        int window = ModEnchantments.ParryEnchantment.windowTicks(level);
        WINDOWS.put(p.getUUID(), now + window + LATENCY_GRACE);
        NEXT.put(p.getUUID(), now + window + Math.max(1, UtilityConfig.parryCooldown()));
        p.swing(InteractionHand.MAIN_HAND, true);
        p.level().playSound(null, p, ModSounds.PARRY_ACTIVATE.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
    }

    private static boolean inWindow(ServerPlayer p) {
        Long end = WINDOWS.get(p.getUUID());
        return end != null && p.level().getGameTime() <= end;
    }

    private static boolean immune(ServerPlayer p) {
        Long end = IMMUNE.get(p.getUUID());
        return end != null && p.level().getGameTime() <= end;
    }

    // ------------------------------------------------------------------ catching projectiles

    @SubscribeEvent
    public void onImpact(ProjectileImpactEvent event) {
        Projectile proj = event.getProjectile();
        if (proj.level().isClientSide()) return;
        HitResult hit = event.getRayTraceResult();
        if (hit.getType() != HitResult.Type.ENTITY || !(((EntityHitResult) hit).getEntity() instanceof ServerPlayer p)) return;

        // a projectile we just sent back must not hit the one who sent it
        Homer h = HOMING.get(proj.getUUID());
        if (h != null && h.parrier().equals(p.getUUID()) && p.level().getGameTime() <= h.ignoreParrierUntil()) {
            event.setCanceled(true);
            return;
        }
        if (!inWindow(p) && !immune(p)) return;

        event.setCanceled(true);
        reflect(proj, p);
        parried(p, proj.position());
    }

    /** The window and the moment after a parry are full i-frames: no damage of any kind. */
    @SubscribeEvent
    public void onAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (immune(p)) {
            event.setCanceled(true);
            return;
        }
        if (inWindow(p)) {
            event.setCanceled(true);
            if (event.getSource().is(DamageTypeTags.IS_PROJECTILE)) parried(p, p.getEyePosition());
        }
    }

    private static void reflect(Projectile proj, ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        Vec3 v = proj.getDeltaMovement();
        double speed = Math.max(v.length(), 0.5) * 2.0;

        Entity shooter = proj.getOwner();
        boolean canHome = shooter != null && shooter != p && shooter.isAlive() && shooter.level() == level
                && shooter.distanceToSqr(p) < 128 * 128;
        Vec3 from = p.getEyePosition();
        Vec3 dir = canHome ? shooter.getBoundingBox().getCenter().subtract(from).normalize() : p.getLookAngle();

        // start just outside the player so it can't clip them on the way out
        Vec3 start = from.add(dir.scale(1.1)).subtract(0, proj.getBbHeight() / 2.0, 0);
        proj.setPos(start.x, start.y, start.z);
        proj.setDeltaMovement(dir.scale(speed));
        proj.setYRot((float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG));
        proj.setXRot((float) (Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG));
        proj.yRotO = proj.getYRot();
        proj.xRotO = proj.getXRot();
        proj.setOwner(p);
        proj.hasImpulse = true;
        if (proj instanceof AbstractHurtingProjectile f) {
            f.xPower = dir.x * 0.2;
            f.yPower = dir.y * 0.2;
            f.zPower = dir.z * 0.2;
        }
        if (proj instanceof AbstractArrow arrow) {
            arrow.setCritArrow(true);
        }

        HOMING.put(proj.getUUID(), new Homer(level, proj.getUUID(), canHome ? shooter.getId() : -1,
                now + HOMING_TICKS, p.getUUID(), now + 10));
    }

    private static void parried(ServerPlayer p, Vec3 at) {
        ServerLevel level = p.serverLevel();
        IMMUNE.put(p.getUUID(), level.getGameTime() + IMMUNE_TICKS);
        // Parry III: every parry opens a fresh 0.2 s window straight away (no cooldown), so a barrage can be parried shot after shot
        if (EnchantmentHelper.getTagEnchantmentLevel(ModEnchantments.PARRY.get(), p.getMainHandItem()) >= 3
                && p.getMainHandItem().getItem() instanceof SwordItem) {
            long end = level.getGameTime() + CHAIN_TICKS + LATENCY_GRACE;
            WINDOWS.merge(p.getUUID(), end, Math::max);
        }
        p.invulnerableTime = Math.max(p.invulnerableTime, IMMUNE_TICKS);
        // the parrier hears it through their client (which also cuts every other sound); everyone else hears it here
        level.playSound(p, p.getX(), p.getY(), p.getZ(), ModSounds.PARRY_HIT.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 20, 0.2, 0.2, 0.2, 0.6);
        Net.toPlayer(p, new Net.ParryFx());
    }

    // ------------------------------------------------------------------ homing

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || HOMING.isEmpty()) return;
        double strength = UtilityConfig.parryHoming();
        Iterator<Homer> it = HOMING.values().iterator();
        while (it.hasNext()) {
            Homer h = it.next();
            Entity proj = h.level().getEntity(h.projectile());
            long now = h.level().getGameTime();
            if (proj == null || proj.isRemoved() || now > h.until()) {
                it.remove();
                continue;
            }
            if (h.targetId() < 0 || strength <= 0) continue;
            Entity target = h.level().getEntity(h.targetId());
            if (target == null || !target.isAlive()) continue;
            Vec3 v = proj.getDeltaMovement();
            if (v.lengthSqr() < 0.01) continue; // stuck in a block
            Vec3 to = target.getBoundingBox().getCenter().subtract(proj.position());
            double[] n = Homing.steer(v.x, v.y, v.z, to.x, to.y, to.z, strength);
            proj.setDeltaMovement(n[0], n[1], n[2]);
            proj.hasImpulse = true;
            if (proj instanceof AbstractHurtingProjectile f) {
                double len = Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
                f.xPower = n[0] / len * 0.2;
                f.yPower = n[1] / len * 0.2;
                f.zPower = n[2] / len * 0.2;
            }
        }
    }

    // ------------------------------------------------------------------ cleanup

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        WINDOWS.remove(event.getEntity().getUUID());
        IMMUNE.remove(event.getEntity().getUUID());
        NEXT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        WINDOWS.clear();
        IMMUNE.clear();
        NEXT.clear();
        HOMING.clear();
    }
}
