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
        final AbstractArrow arrow;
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
        if (shot.homing()) {
            t.target = Shot.homingTarget(p, p.getEyePosition(), p.getLookAngle());
            if (t.target != null) arrow.setNoGravity(true);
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
            if (a.isRemoved() || a.isInWater() || f.flight.age > 400) {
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
                a.setNoGravity(false); // its target's gone: back to a normal arrow
            }
            a.setDeltaMovement(f.flight.step(a.getDeltaMovement(), moved, a.position(), aim));
            a.hurtMarked = true; // send the new velocity every tick so everyone sees the curve smoothly
        }
    }

    @SubscribeEvent
    public void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || arrow.level().isClientSide()) return;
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
