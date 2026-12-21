package com.example.utilitypack.module;

import com.example.utilitypack.UtilityPack;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Shared rules for the combat staffs: who counts as a target, the magic damage, Seeker locks. */
public class CombatStaffs {
    public static final ResourceKey<DamageType> MAGIC =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UtilityPack.MODID, "staff_magic"));

    public static final double SEEKER_SPEED = 0.55;   // blocks per tick: you can outrun it sprinting (0.28) only by juking
    public static final double SEEKER_TURN = 0.07;    // ~4 degrees a tick
    public static final int LOCK_TICKS = 60;          // hold on a target for 3 s
    public static final int LOCK_KEEP = 200;          // a lock lasts 10 s

    public static DamageSource magic(ServerLevel level, Entity direct, Entity owner) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(MAGIC), direct, owner);
    }

    /**
     * Fair game for area and chain attacks: monsters, anything currently targeting you, and other
     * players (not spectators / creative). Never your own pets, villagers, or passive animals.
     */
    public static boolean hostileTo(LivingEntity e, Player user) {
        if (e == user || !e.isAlive()) return false;
        if (e instanceof OwnableEntity pet && user.getUUID().equals(pet.getOwnerUUID())) return false;
        if (e instanceof Player p) return !p.isSpectator() && !p.isCreative();
        if (e instanceof Enemy) return true;
        return e instanceof Mob m && m.getTarget() == user;
    }

    /**
     * A controlled blast: damage falls from max at the centre to half at the edge, plus knockback
     * and optional fire. Only hostiles (see hostileTo) get hit; blocks are never broken.
     */
    public static void blast(ServerLevel level, net.minecraft.world.phys.Vec3 c, Player owner, Entity direct, double radius,
                             float maxDamage, int fireTicks) {
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(c, c).inflate(radius);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> owner == null ? x.isAlive() : hostileTo(x, owner))) {
            double d = e.getBoundingBox().getCenter().distanceTo(c);
            if (d > radius) continue;
            float dmg = (float) (maxDamage * (1.0 - 0.5 * d / radius));
            DamageSource src = owner == null ? level.damageSources().explosion(direct, null) : level.damageSources().explosion(direct, owner);
            if (e.hurt(src, dmg)) {
                net.minecraft.world.phys.Vec3 dir = e.position().subtract(c);
                dir = new net.minecraft.world.phys.Vec3(dir.x, 0, dir.z);
                if (dir.lengthSqr() > 1e-4) dir = dir.normalize();
                e.knockback(0.8 * (1.0 - d / radius) + 0.3, -dir.x, -dir.z);
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.3, 0));
                e.hurtMarked = true;
                if (fireTicks > 0) e.setSecondsOnFire(fireTicks / 20);
            }
        }
    }

    // ------------------------------------------------------------------ Seeker locks

    public record Lock(int targetId, long until) {}

    private static final Map<UUID, Lock> LOCKS = new HashMap<>();

    public static Lock lock(ServerPlayer p) {
        Lock l = LOCKS.get(p.getUUID());
        if (l == null || p.level().getGameTime() > l.until()) return null;
        return l;
    }

    public static void setLock(ServerPlayer p, Entity target) {
        LOCKS.put(p.getUUID(), new Lock(target.getId(), p.level().getGameTime() + LOCK_KEEP));
    }

    public static void clearLock(ServerPlayer p) {
        LOCKS.remove(p.getUUID());
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LOCKS.remove(event.getEntity().getUUID());
        com.example.utilitypack.item.staff.SeekerStaff.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onPlayerTick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END && event.player instanceof ServerPlayer p) {
            com.example.utilitypack.item.staff.SeekerStaff.tick(p);
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        LOCKS.clear();
    }
}
