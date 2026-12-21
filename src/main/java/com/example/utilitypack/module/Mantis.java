package com.example.utilitypack.module;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Mantis Blades (admin cyberware). Installed into the player (kept through death and relogs).
 * The Secondary Action key deploys/retracts them. Deployed:
 * - bare-hand hits are blade slashes: 3.5 hearts at full swing, a sweep that clips enemies beside
 *   the target, and Bleed (0.5 hearts a second for 4 s)
 * - right-click with an empty hand: Pounce, a leap where you look; landing (or crashing into
 *   someone) slams everything around you for 4 hearts. 5 s cooldown, no fall damage from it
 * - climb walls by walking into them (sneak to hang); no fall damage while on a wall
 */
public class Mantis {
    public static final ResourceKey<DamageType> BLEED =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UtilityPack.MODID, "bleed"));
    private static final int POUNCE_COOLDOWN = 100;
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6f, 0f, 0.02f), 1.0f);
    private static final DustParticleOptions EDGE = new DustParticleOptions(new Vector3f(0.27f, 0.95f, 0.86f), 0.9f);

    private static final Map<UUID, Boolean> DEPLOYED = new HashMap<>();
    private static final Map<UUID, Long> POUNCE_READY = new HashMap<>();
    private static final Map<UUID, Integer> POUNCING = new HashMap<>();   // ticks in the air
    private static final Map<UUID, int[]> BLEEDING = new HashMap<>();    // entity -> {ticks left, level id hash}
    private static final Map<UUID, UUID> BLEED_SOURCE = new HashMap<>();

    // ------------------------------------------------------------------ install / deploy

    public static boolean installed(Player p) {
        return Cyberware.installed(p, Cyberware.MANTIS);
    }

    /** Called by Cyberware when the blades are taken out. */
    public static void removed(ServerPlayer p) {
        setDeployed(p, false);
    }

    public static boolean deployed(Player p) {
        return DEPLOYED.getOrDefault(p.getUUID(), false);
    }

    /** Secondary Action key. Silent when nothing's installed. */
    public static void toggle(ServerPlayer p) {
        if (!installed(p) || TimeSlow.isFrozen(p)) return;
        setDeployed(p, !deployed(p));
    }

    private static void setDeployed(ServerPlayer p, boolean on) {
        if (deployed(p) == on) return;
        DEPLOYED.put(p.getUUID(), on);
        Net.toLevel(p, new Net.CyberState(p.getId(), Cyberware.PART_MANTIS, on));
        ServerLevel l = p.serverLevel();
        if (on) {
            l.playSound(null, p, SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1f, 1.5f);
            l.playSound(null, p, SoundEvents.ARMOR_EQUIP_CHAIN, SoundSource.PLAYERS, 1f, 0.6f);
            l.sendParticles(ParticleTypes.CRIT, p.getX(), p.getY(1.0), p.getZ(), 12, 0.4, 0.3, 0.4, 0.2);
        } else {
            l.playSound(null, p, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1f, 1.4f);
        }
    }

    // ------------------------------------------------------------------ slashes

    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !deployed(p) || !p.getMainHandItem().isEmpty()) return;
        if (!(event.getTarget() instanceof LivingEntity target) || !target.isAlive()) return;
        event.setCanceled(true);
        float s = p.getAttackStrengthScale(0.5f);
        p.resetAttackStrengthTicker();
        ServerLevel l = p.serverLevel();
        boolean full = s > 0.9f;
        boolean crit = full && p.fallDistance > 0 && !p.onGround() && !p.isInWater();
        float dmg = 7f * Math.max(0.2f, s * s) * (crit ? 1.5f : 1f);
        if (!target.hurt(l.damageSources().playerAttack(p), dmg)) return;
        target.knockback(0.45 * s, Math.sin(p.getYRot() * Math.PI / 180), -Math.cos(p.getYRot() * Math.PI / 180));
        if (full) bleed(target, p);

        Vec3 look = p.getLookAngle();
        if (full) { // sweep: clips enemies beside the target
            for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(1.2, 0.3, 1.2),
                    x -> x != target && CombatStaffs.hostileTo(x, p) && x.distanceToSqr(p) < 16)) {
                e.hurt(l.damageSources().playerAttack(p), 3f);
                e.knockback(0.4, Math.sin(p.getYRot() * Math.PI / 180), -Math.cos(p.getYRot() * Math.PI / 180));
            }
        }
        // slash arc in front of you
        Vec3 c = p.getEyePosition().add(look.scale(1.6)).add(0, -0.3, 0);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        for (int i = -4; i <= 4; i++) {
            Vec3 q = c.add(right.scale(i * 0.22)).add(0, -Math.abs(i) * 0.06 + (i * 0.05), 0);
            l.sendParticles(EDGE, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
        l.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        Vec3 at = target.getBoundingBox().getCenter();
        l.sendParticles(BLOOD, at.x, at.y, at.z, full ? 10 : 4, 0.25, 0.3, 0.25, 0.05);
        if (crit) l.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.3, 0.3, 0.3, 0.4);
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, full ? 1.35f : 1.7f);
        l.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.7f, 1.5f);
    }

    private static void bleed(LivingEntity e, ServerPlayer from) {
        BLEEDING.put(e.getUUID(), new int[]{80});
        BLEED_SOURCE.put(e.getUUID(), from.getUUID());
    }

    // ------------------------------------------------------------------ pounce

    /** Empty-hand right-click while deployed. */
    public static void pounce(ServerPlayer p) {
        if (!deployed(p) || !p.getMainHandItem().isEmpty() || p.isShiftKeyDown() || TimeSlow.isFrozen(p)) return;
        long now = p.level().getGameTime();
        Long ready = POUNCE_READY.get(p.getUUID());
        if (ready != null && now < ready) {
            p.displayClientMessage(Component.literal("Pounce: " + (ready - now + 19) / 20 + " s").withStyle(ChatFormatting.DARK_GRAY), true);
            return;
        }
        POUNCE_READY.put(p.getUUID(), now + POUNCE_COOLDOWN);
        POUNCING.put(p.getUUID(), 0);
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1e-4 ? Vec3.ZERO : flat.normalize();
        p.setDeltaMovement(flat.scale(1.45).add(0, 0.42 + Math.max(0, look.y) * 0.5, 0));
        p.hurtMarked = true;
        p.fallDistance = 0;
        ServerLevel l = p.serverLevel();
        l.playSound(null, p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1f, 0.7f);
        l.playSound(null, p, SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.6f, 1.6f);
        Net.toTrackingAndSelf(p, new Net.Trail(p.getId(), Net.Trail.SANDY, 10));
    }

    private static void tickPounce(ServerPlayer p) {
        Integer t = POUNCING.get(p.getUUID());
        if (t == null) return;
        t++;
        POUNCING.put(p.getUUID(), t);
        p.fallDistance = 0;
        ServerLevel l = p.serverLevel();
        if (t % 2 == 0) l.sendParticles(EDGE, p.getX(), p.getY(0.6), p.getZ(), 2, 0.2, 0.3, 0.2, 0);
        LivingEntity hitMid = null;
        if (t > 2) {
            for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(0.4),
                    x -> CombatStaffs.hostileTo(x, p))) {
                hitMid = e;
                break;
            }
        }
        if ((t > 3 && p.onGround()) || hitMid != null || t > 40) {
            POUNCING.remove(p.getUUID());
            if (t <= 40) slam(p);
        }
    }

    private static void slam(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        Vec3 c = p.position();
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3.0, 1.5, 3.0),
                x -> CombatStaffs.hostileTo(x, p) && x.distanceToSqr(p) <= 9.5)) {
            if (e.hurt(l.damageSources().playerAttack(p), 8f)) {
                Vec3 d = e.position().subtract(c);
                Vec3 dir = new Vec3(d.x, 0, d.z).lengthSqr() < 1e-4 ? p.getLookAngle() : new Vec3(d.x, 0, d.z).normalize();
                e.knockback(1.2, -dir.x, -dir.z);
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.35, 0));
                e.hurtMarked = true;
                bleed(e, p);
            }
        }
        BlockState below = l.getBlockState(p.blockPosition().below());
        if (!below.isAir()) {
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), c.x + Math.cos(a) * 1.6, c.y + 0.1,
                        c.z + Math.sin(a) * 1.6, 2, 0.1, 0.05, 0.1, 0.15);
            }
        }
        l.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y + 0.4, c.z, 3, 1.0, 0.1, 1.0, 0);
        l.sendParticles(EDGE, c.x, c.y + 0.3, c.z, 30, 1.4, 0.1, 1.4, 0.02);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, 0.6f);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1f, 0.7f);
    }

    // ------------------------------------------------------------------ climbing (server side: no fall damage on walls)

    private static boolean onWall(ServerPlayer p) {
        BlockPos base = p.blockPosition();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int dy = 0; dy <= 1; dy++) {
                BlockPos q = base.relative(d).above(dy);
                if (p.level().getBlockState(q).isCollisionShapeFullBlock(p.level(), q)
                        && Math.abs((q.getX() + 0.5) - p.getX()) * Math.abs(d.getStepX()) + Math.abs((q.getZ() + 0.5) - p.getZ()) * Math.abs(d.getStepZ()) < 0.85) {
                    return true;
                }
            }
        }
        return false;
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (!deployed(p)) return;
        tickPounce(p);
        if (!p.onGround() && onWall(p)) p.fallDistance = 0;
    }

    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && POUNCING.containsKey(p.getUUID())) event.setDamageMultiplier(0);
    }

    // ------------------------------------------------------------------ bleeding

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || BLEEDING.isEmpty()) return;
        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<UUID, int[]>> it = BLEEDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, int[]> en = it.next();
            Entity e = null;
            for (ServerLevel l : server.getAllLevels()) {
                e = l.getEntity(en.getKey());
                if (e != null) break;
            }
            int left = --en.getValue()[0];
            if (!(e instanceof LivingEntity le) || !le.isAlive() || left <= 0) {
                it.remove();
                BLEED_SOURCE.remove(en.getKey());
                continue;
            }
            ServerLevel l = (ServerLevel) le.level();
            if (left % 4 == 0) l.sendParticles(BLOOD, le.getX(), le.getY(0.6), le.getZ(), 2, 0.2, 0.3, 0.2, 0);
            if (left % 20 == 0) {
                ServerPlayer src = server.getPlayerList().getPlayer(BLEED_SOURCE.getOrDefault(en.getKey(), new UUID(0, 0)));
                DamageSource ds = new DamageSource(l.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BLEED), null, src);
                int inv = le.invulnerableTime;
                le.invulnerableTime = 0;
                le.hurt(ds, 1f);
                le.invulnerableTime = Math.max(inv, 0);
            }
        }
    }

    // ------------------------------------------------------------------ sync & cleanup

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        for (Map.Entry<UUID, Boolean> en : DEPLOYED.entrySet()) {
            ServerPlayer o = p.server.getPlayerList().getPlayer(en.getKey());
            if (o != null && en.getValue() && o.level() == p.level()) Net.toPlayer(p, new Net.CyberState(o.getId(), Cyberware.PART_MANTIS, true));
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        DEPLOYED.remove(id);
        POUNCING.remove(id);
        POUNCE_READY.remove(id);
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) setDeployed(p, false);
        BLEEDING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && deployed(p)) {
            DEPLOYED.put(p.getUUID(), false);
            setDeployed(p, true); // re-announce in the new dimension
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        DEPLOYED.clear();
        POUNCING.clear();
        POUNCE_READY.clear();
        BLEEDING.clear();
        BLEED_SOURCE.clear();
    }
}
