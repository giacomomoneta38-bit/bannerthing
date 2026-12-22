package com.example.trickshot;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The server side: bends the arrows of players who picked a curve, rewards perfect releases,
 * and tells the shooter when their arrow lands. Players without the mod are never touched.
 */
public class ShotServer {
    /** A perfect release: let go within this many ticks after the bow is fully drawn (full = 20). */
    public static final int PERFECT_FROM = 20, PERFECT_TO = 25;
    public static final double PERFECT_DAMAGE = 1.3;

    private static final class Tracked {
        AbstractArrow arrow;
        final Shot.Flight flight;
        net.minecraft.world.entity.LivingEntity target;
        Vec3 last;
        int still;

        Tracked(AbstractArrow arrow, Shot shot) {
            this.arrow = arrow;
            this.flight = new Shot.Flight(shot, arrow.getDeltaMovement());
            this.last = arrow.position();
        }
    }

    private static final Map<UUID, Shot> PICKS = new HashMap<>();
    /** player -> game time of a perfect release (so the arrow spawned that tick gets the bonus) */
    private static final Map<UUID, Long> PERFECT = new HashMap<>();
    private static final List<Tracked> FLYING = new ArrayList<>();
    private static final java.util.Set<AbstractArrow> RESPAWNING = new java.util.HashSet<>();
    private static final Map<AbstractArrow, ServerPlayer> REPORT = new java.util.WeakHashMap<>();

    static void setShot(ServerPlayer p, Shot shot) {
        PICKS.put(p.getUUID(), shot);
    }

    @SubscribeEvent
    public void onLoose(ArrowLooseEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !Net.has(p)) return;
        int ticks = event.getCharge();
        if (ticks >= PERFECT_FROM && ticks <= PERFECT_TO) PERFECT.put(p.getUUID(), p.level().getGameTime());
    }

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()) return;
        if (!(event.getEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident) return;
        if (RESPAWNING.contains(arrow)) return; // a bounced arrow's fresh copy, already tracked
        if (!(arrow.getOwner() instanceof ServerPlayer p) || !Net.has(p)) return;
        REPORT.put(arrow, p);
        Long perfect = PERFECT.get(p.getUUID());
        if (perfect != null && perfect == p.level().getGameTime()) {
            arrow.setBaseDamage(arrow.getBaseDamage() * PERFECT_DAMAGE);
            arrow.setCritArrow(true);
        }
        Shot shot = PICKS.get(p.getUUID());
        if (shot == null || shot.plain()) return;
        if (shot.power() != 100) arrow.setDeltaMovement(arrow.getDeltaMovement().scale(shot.power() / 100.0));
        Tracked t = new Tracked(arrow, shot);
        if (shot.seeks()) {
            t.target = Shot.homingTarget(p, p.getEyePosition(), p.getLookAngle(), shot.bounces() > 0);
            if (t.target != null || shot.bounces() > 0) arrow.setNoGravity(true);
        }
        FLYING.add(t);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || FLYING.isEmpty()) return;
        Iterator<Tracked> it = FLYING.iterator();
        while (it.hasNext()) {
            Tracked f = it.next();
            AbstractArrow a = f.arrow;
            int life = f.flight.shot.bounces() > 0 ? 1200 : 400; // ricochets keep hunting for up to a minute
            if (a.isRemoved() || a.isInWater() || f.flight.age > life) {
                if (!a.isRemoved()) a.setNoGravity(false);
                it.remove();
                continue;
            }
            Vec3 moved = a.position().subtract(f.last);
            f.last = a.position();
            // stuck in something: done
            if (moved.lengthSqr() < 1e-6) {
                if (++f.still >= 2) it.remove();
                continue;
            }
            f.still = 0;
            Vec3 aim = f.target != null && f.target.isAlive() && !f.target.isRemoved() ? f.target.getBoundingBox().getCenter() : null;
            if (aim == null && f.target != null) {
                f.target = null;
                if (!f.flight.ricocheting()) a.setNoGravity(false); // its target's gone: back to a normal arrow
            }
            if (f.target == null && f.flight.shot.bounces() > 0 && !f.flight.ricocheting()) a.setNoGravity(false);
            a.setDeltaMovement(f.flight.step(a.getDeltaMovement(), moved, a.position(), aim));
            a.hurtMarked = true; // send the new velocity every tick so everyone sees the curve smoothly
        }
    }

    @SubscribeEvent
    public void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || arrow.level().isClientSide()) return;
        // ricochet: bounce off the wall instead of sticking in it
        if (event.getRayTraceResult() instanceof net.minecraft.world.phys.BlockHitResult bh) {
            for (Tracked f : FLYING) {
                if (f.arrow != arrow) continue;
                boolean hasTarget = f.target != null && f.target.isAlive();
                if (!f.flight.bounceOffBlocks(hasTarget)) break;
                event.setCanceled(true);
                Vec3 v = f.flight.bounce(arrow.getDeltaMovement(), bh.getDirection());
                Vec3 at = bh.getLocation().add(bh.getDirection().getStepX() * 0.06, bh.getDirection().getStepY() * 0.06, bh.getDirection().getStepZ() * 0.06);
                // swap in a fresh copy of the arrow leaving the wall: players without the mod would otherwise
                // see the old one stuck where it hit
                net.minecraft.nbt.CompoundTag tag = arrow.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                tag.remove("UUID");
                tag.putBoolean("inGround", false);
                net.minecraft.world.entity.Entity made = arrow.getType().create(arrow.level());
                if (made instanceof AbstractArrow copy) {
                    copy.load(tag);
                    copy.setUUID(java.util.UUID.randomUUID());
                    copy.setPos(at);
                    copy.setDeltaMovement(v);
                    copy.setNoGravity(true);
                    copy.setOwner(arrow.getOwner());
                    RESPAWNING.add(copy);
                    arrow.level().addFreshEntity(copy);
                    RESPAWNING.remove(copy);
                    ServerPlayer reportTo = REPORT.remove(arrow);
                    if (reportTo != null) REPORT.put(copy, reportTo);
                    arrow.discard();
                    f.arrow = copy;
                } else {
                    arrow.setPos(at);
                    arrow.setDeltaMovement(v);
                    arrow.hurtMarked = true;
                }
                f.last = at;
                if (arrow.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                    sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.2);
                    sl.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.ARROW_HIT, net.minecraft.sounds.SoundSource.PLAYERS,
                            0.8f, 1.6f + Math.min(0.4f, f.flight.bounced * 0.05f));
                }
                return;
            }
        }
        ServerPlayer p = REPORT.remove(arrow);
        if (p == null || p.isRemoved()) return;
        HitResult r = event.getRayTraceResult();
        boolean hit = r instanceof EntityHitResult e && e.getEntity() != p;
        Net.to(p, new Net.Landed(hit, (float) p.position().distanceTo(r.getLocation())));
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PICKS.remove(event.getEntity().getUUID());
        PERFECT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onStopping(ServerStoppingEvent event) {
        FLYING.clear();
        PICKS.clear();
        PERFECT.clear();
    }
}
