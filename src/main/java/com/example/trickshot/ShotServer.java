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

    private record Pick(Style style, int strength) {}

    private static final class Flight {
        final AbstractArrow arrow;
        final Style style;
        final int strength;
        final Vec3 right;
        final ServerPlayer owner;
        final Vec3 from;
        int age;
        Vec3 last;
        int still;

        Flight(AbstractArrow arrow, Style style, int strength, ServerPlayer owner) {
            this.arrow = arrow;
            this.style = style;
            this.strength = strength;
            this.right = Style.rightOf(arrow.getDeltaMovement());
            this.owner = owner;
            this.from = owner.position();
            this.last = arrow.position();
        }
    }

    private static final Map<UUID, Pick> PICKS = new HashMap<>();
    /** player -> game time of a perfect release (so the arrow spawned that tick gets the bonus) */
    private static final Map<UUID, Long> PERFECT = new HashMap<>();
    private static final List<Flight> FLYING = new ArrayList<>();
    private static final Map<AbstractArrow, ServerPlayer> REPORT = new java.util.WeakHashMap<>();

    static void setStyle(ServerPlayer p, Style s, int strength) {
        PICKS.put(p.getUUID(), new Pick(s, Math.max(Style.MIN_STRENGTH, Math.min(Style.MAX_STRENGTH, strength))));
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
        Pick pick = PICKS.get(p.getUUID());
        if (pick == null || pick.style() == Style.STRAIGHT) return;
        if (pick.style() == Style.FLAT_SHOT) {
            arrow.setDeltaMovement(arrow.getDeltaMovement().scale(Style.FLAT_SPEED));
            arrow.setBaseDamage(arrow.getBaseDamage() * Style.FLAT_DAMAGE);
        }
        FLYING.add(new Flight(arrow, pick.style(), pick.strength(), p));
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || FLYING.isEmpty()) return;
        Iterator<Flight> it = FLYING.iterator();
        while (it.hasNext()) {
            Flight f = it.next();
            AbstractArrow a = f.arrow;
            if (a.isRemoved()) {
                it.remove();
                continue;
            }
            // stuck in something: done bending
            if (a.position().distanceToSqr(f.last) < 1e-6) {
                if (++f.still >= 2) {
                    it.remove();
                    continue;
                }
            } else f.still = 0;
            f.last = a.position();
            if (a.isInWater() || f.age > 200) {
                it.remove();
                continue;
            }
            a.setDeltaMovement(a.getDeltaMovement().add(f.style.push(f.right, f.strength, f.age)));
            a.hurtMarked = true; // send the new velocity every tick so everyone sees a smooth curve
            f.age++;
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
