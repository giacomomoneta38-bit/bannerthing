package com.example.utilitypack.module;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.core.Cine;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModItems;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Flowery's Jarona (Deltarune Chapter 5).
 *
 * Jarona: a random "JARONA!" voice, a white flash, then a rush through everything in the way
 * (each target hit once) leaving pastel-rainbow echoes. You have i-frames from the wind-up until
 * 0.25 s after the rush. A hit that would kill (or lands on someone at half health or less) becomes
 * a finisher: black screen and the finisher sfx for the user and that victim only, then they die.
 *
 * Omega Flowery: sneak + hold use for 5 s. You rise ("lend me your power"), get the rainbow aura
 * ("with your powers combined..."), shout "Omega [you]!!!", and the theme plays. Jaronas deal
 * 33 % + 3 hearts. Hold use for 2 s to throw the Last Jarona: the victim gets a counter QTE, then
 * the screen fades to white and the Deltarune-style dialogue plays, and the victim dies.
 */
public class Jarona {
    public static final ResourceKey<DamageType> DAMAGE = key("jarona");
    public static final ResourceKey<DamageType> FINISHER = key("jarona_finisher");
    public static final ResourceKey<DamageType> LAST = key("last_jarona");

    private static final int WINDUP = 6;          // 0.3 s
    private static final int LAST_WINDUP = 30;    // the Last Jarona shout is longer
    private static final int DASH = 9;
    private static final int LAST_DASH = 100;     // Last Jarona flies (and can hit) for 5 s, steering with your view
    private static final float SPEED = 1.35f;
    private static final int IFRAMES_AFTER = 5;   // 0.25 s

    public static final int OMEGA_CHARGE = 100;   // 5 s of sneak + hold
    public static final int LAST_HOLD = 40;       // 2 s of hold while Omega
    private static final int RISE = 101;          // lend_me_your_power.ogg
    private static final int TRANSFORM = 90;      // with_your_powers_combined.ogg
    private static final int SHOUT = 87;          // omega_flowery.ogg
    private static final int THEME = 3841;        // omega_theme.ogg, 192 s: Omega lasts as long as the theme

    private static final DustParticleOptions WHITE = new DustParticleOptions(new Vector3f(1f, 1f, 1f), 1.2f);

    /** Entity ids of players in Omega, as seen by this client (filled from packets; used by JaronaItem on the client). */
    public static final Set<Integer> OMEGA_CLIENT = ConcurrentHashMap.newKeySet();

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UtilityPack.MODID, name));
    }

    // ------------------------------------------------------------------ state

    private static final class Run {
        final Vec3 dir;
        final boolean last;
        final int windup;
        final Set<UUID> hit = new HashSet<>();
        int age;
        Vec3 lastPos;

        Run(Vec3 dir, boolean last) {
            this.dir = dir;
            this.last = last;
            this.windup = last ? LAST_WINDUP : WINDUP;
        }
    }

    private enum Phase { RISE, TRANSFORM, SHOUT, ACTIVE }

    private static final class Omega {
        Phase phase = Phase.RISE;
        int t;
    }

    private record Finish(ServerPlayer user, LivingEntity victim, long end) {}

    private static final class Last {
        final ServerPlayer user;
        final LivingEntity victim;
        final long started;
        boolean decided;
        long end;

        Last(ServerPlayer user, LivingEntity victim, long started) {
            this.user = user;
            this.victim = victim;
            this.started = started;
        }
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();
    private static final Map<UUID, Long> IMMUNE = new HashMap<>();
    private static final Map<UUID, Omega> OMEGAS = new HashMap<>();
    private static final List<Finish> FINISHES = new ArrayList<>();
    private static final Map<UUID, Last> LASTS = new HashMap<>();

    // ------------------------------------------------------------------ queries

    public static boolean isOmega(ServerPlayer p) {
        Omega o = OMEGAS.get(p.getUUID());
        return o != null && o.phase == Phase.ACTIVE;
    }

    /** Busy = dashing, transforming, or inside a cinematic (as user or victim). */
    public static boolean busy(ServerPlayer p) {
        if (RUNS.containsKey(p.getUUID()) || LASTS.containsKey(p.getUUID()) || TimeSlow.isFrozen(p)) return true;
        Omega o = OMEGAS.get(p.getUUID());
        if (o != null && o.phase != Phase.ACTIVE) return true;
        for (Finish f : FINISHES) if (f.victim() == p) return true;
        for (Last l : LASTS.values()) if (l.victim == p) return true;
        return false;
    }

    // ------------------------------------------------------------------ Jarona

    public static boolean start(ServerPlayer p, boolean last) {
        if (busy(p)) return false;
        long now = p.level().getGameTime();
        Run r = new Run(direction(p), last);
        RUNS.put(p.getUUID(), r);
        IMMUNE.put(p.getUUID(), now + r.windup + (last ? LAST_DASH : DASH) + IFRAMES_AFTER);
        p.level().playSound(null, p, last ? ModSounds.LAST_JARONA.get() : ModSounds.JARONA.get(), SoundSource.PLAYERS, 1.5f, 1.0f);
        Net.toTrackingAndSelf(p, new Net.Trail(p.getId(), Net.Trail.FLASH, r.windup));
        p.getCooldowns().addCooldown(ModItems.JARONA.get(), Math.max(UtilityConfig.jaronaCooldownTicks(), r.windup + (last ? LAST_DASH : DASH) + 4));
        return true;
    }

    /** Left-click during the windup of a normal Jarona: called off. True if there was one to cancel. */
    public static boolean cancelWindup(ServerPlayer p) {
        Run r = RUNS.get(p.getUUID());
        if (r == null || r.last || r.age >= r.windup) return false;
        RUNS.remove(p.getUUID());
        IMMUNE.remove(p.getUUID());
        p.getCooldowns().removeCooldown(ModItems.JARONA.get());
        // cut the "JARONA!" short for everyone who heard it, and stop the glow
        net.minecraft.network.protocol.game.ClientboundStopSoundPacket stop =
                new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(ModSounds.JARONA.getId(), SoundSource.PLAYERS);
        for (ServerPlayer o : p.serverLevel().players()) if (o.distanceToSqr(p) < 96 * 96) o.connection.send(stop);
        Net.toTrackingAndSelf(p, new Net.Trail(p.getId(), Net.Trail.FLASH, 0));
        return true;
    }

    /** Where you look, kept fairly flat so you don't drill into the floor. */
    private static Vec3 direction(ServerPlayer p) {
        Vec3 look = p.getLookAngle();
        double y = Math.max(-0.35, Math.min(0.35, look.y));
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-4) flat = Vec3.directionFromRotation(0, p.getYRot());
        flat = flat.normalize().scale(Math.sqrt(1 - y * y));
        return new Vec3(flat.x, y, flat.z);
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        tickOmega(p);

        Run r = RUNS.get(p.getUUID());
        if (r == null) return;
        r.age++;
        ServerLevel level = p.serverLevel();

        int dash = r.last ? LAST_DASH : DASH;
        if (r.age < r.windup) {
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY(1.0), p.getZ(), r.last ? 4 : 2, 0.3, 0.5, 0.3, 0.02);
            return;
        }
        if (r.age == r.windup) {
            Net.toPlayer(p, new Net.Dash((float) r.dir.x, (float) r.dir.y, (float) r.dir.z, r.last ? 1.05f : SPEED, dash, r.last));
            Net.toTrackingAndSelf(p, new Net.Trail(p.getId(), Net.Trail.JARONA, dash + 2));
            r.lastPos = p.position();
            level.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY(1.0), p.getZ(), 1, 0, 0, 0, 0);
        }
        p.fallDistance = 0;

        // the hitbox follows where you're actually going (the Last Jarona can curve)
        Vec3 moved = r.lastPos == null ? r.dir.scale(SPEED) : p.position().subtract(r.lastPos);
        r.lastPos = p.position();
        if (moved.lengthSqr() < 0.01) moved = r.dir.scale(SPEED);
        AABB box = p.getBoundingBox().inflate(0.9).expandTowards(moved);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                x -> x != p && x.isAlive() && !x.isSpectator() && !p.isPassengerOfSameVehicle(x))) {
            if (!r.hit.add(e.getUUID()) || held(e)) continue;
            if (r.last) {
                lastHit(p, e);
                Net.toPlayer(p, new Net.Dash(0, 0, 0, 0, 0));
                RUNS.remove(p.getUUID());
                return;
            }
            hit(p, e, moved.normalize());
        }
        if (r.age > r.windup + dash + 1) RUNS.remove(p.getUUID());
    }

    private static boolean held(LivingEntity e) {
        for (Finish f : FINISHES) if (f.victim() == e) return true;
        for (Last l : LASTS.values()) if (l.victim == e) return true;
        return false;
    }

    private static void hit(ServerPlayer p, LivingEntity target, Vec3 dir) {
        ServerLevel level = p.serverLevel();
        float dmg = isOmega(p) ? Cine.jaronaDamage(target.getMaxHealth(), 0, true)
                : (UtilityConfig.jaronaFromUser()
                    ? (float) (p.getMaxHealth() * UtilityConfig.jaronaFraction())
                    : Cine.jaronaDamage(target.getMaxHealth(), UtilityConfig.jaronaFraction(), false));
        Vec3 at = target.getBoundingBox().getCenter();

        if (Cine.finishes(target.getHealth(), target.getMaxHealth(), dmg)) {
            startFinisher(p, target);
            level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            return;
        }
        target.invulnerableTime = 0;
        target.hurt(source(level, DAMAGE, p), dmg);
        target.knockback(3.0, -dir.x, -dir.z);
        target.setDeltaMovement(target.getDeltaMovement().add(0, 0.55, 0));
        target.hurtMarked = true;
        level.playSound(null, at.x, at.y, at.z, ModSounds.JARONA_HIT.get(), SoundSource.PLAYERS, 1.5f, 1.0f);
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 30, 0.2, 0.2, 0.2, 0.45);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
    }

    private static DamageSource source(ServerLevel level, ResourceKey<DamageType> type, Entity attacker) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), attacker);
    }

    // ------------------------------------------------------------------ finisher

    private static void startFinisher(ServerPlayer user, LivingEntity victim) {
        long now = user.level().getGameTime();
        boolean userAlreadyBlack = false;
        for (Finish f : FINISHES) if (f.user() == user) userAlreadyBlack = true;
        FINISHES.add(new Finish(user, victim, now + Cine.FINISHER_TICKS));
        TimeSlow.hold(victim);
        if (!userAlreadyBlack) Net.toPlayer(user, new Net.CineFx(Net.CineFx.FINISHER, Cine.FINISHER_TICKS, ""));
        if (victim instanceof ServerPlayer vp) Net.toPlayer(vp, new Net.CineFx(Net.CineFx.FINISHER, Cine.FINISHER_TICKS, ""));
    }

    private static void tickFinishers(long now) {
        if (FINISHES.isEmpty()) return;
        List<Finish> done = new ArrayList<>();
        for (Finish f : FINISHES) if (now >= f.end()) done.add(f);
        if (done.isEmpty()) return;
        FINISHES.removeAll(done);
        for (Finish f : done) {
            TimeSlow.release(f.victim());
            Vec3 at = f.victim().getBoundingBox().getCenter();
            // lift the black screen first: while it's up the client mutes every other sound,
            // which is what swallowed the hit before
            if (f.victim() instanceof ServerPlayer vp) Net.toPlayer(vp, new Net.CineFx(Net.CineFx.END, 0, ""));
            boolean more = false;
            for (Finish g : FINISHES) if (g.user() == f.user()) more = true;
            if (!more) Net.toPlayer(f.user(), new Net.CineFx(Net.CineFx.END, 0, ""));
            kill(f.victim(), FINISHER, f.user());
            // and land the hit a couple of ticks later, once the screen is back
            LATE_HITS.add(new LateHit((ServerLevel) f.victim().level(), at, now + 2));
        }
    }

    private record LateHit(ServerLevel level, Vec3 at, long when) {}

    private static final List<LateHit> LATE_HITS = new ArrayList<>();

    private static void tickLateHits(long now) {
        if (LATE_HITS.isEmpty()) return;
        LATE_HITS.removeIf(h -> {
            if (now < h.when()) return false;
            h.level().playSound(null, h.at().x, h.at().y, h.at().z, ModSounds.JARONA_HIT.get(), SoundSource.PLAYERS, 1.6f, 1.0f);
            h.level().sendParticles(ParticleTypes.FLASH, h.at().x, h.at().y, h.at().z, 1, 0, 0, 0, 0);
            return true;
        });
    }

    private static void kill(LivingEntity victim, ResourceKey<DamageType> type, ServerPlayer user) {
        if (!victim.isAlive() || victim.level().isClientSide()) return;
        ServerLevel level = (ServerLevel) victim.level();
        victim.invulnerableTime = 0;
        victim.hurt(source(level, type, user), Float.MAX_VALUE);
        if (victim.isAlive()) victim.kill();
        Vec3 at = victim.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
    }

    // ------------------------------------------------------------------ Last Jarona

    private static void lastHit(ServerPlayer user, LivingEntity victim) {
        long now = user.level().getGameTime();
        LASTS.put(user.getUUID(), new Last(user, victim, now));
        TimeSlow.hold(victim);
        IMMUNE.put(user.getUUID(), Long.MAX_VALUE);
        Vec3 at = victim.getBoundingBox().getCenter();
        user.serverLevel().sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        // everything goes quiet for the clash
        Net.toPlayer(user, new Net.CineFx(Net.CineFx.HUSH, 0, ""));
        if (victim instanceof ServerPlayer vp) Net.toPlayer(vp, new Net.CineFx(Net.CineFx.QTE, Cine.QTE_TICKS, ""));
    }

    /** From the victim's client. You win no matter what; this only picks the sound and the lines. */
    public static void qteAnswer(ServerPlayer victim, boolean success) {
        for (Last l : LASTS.values()) {
            if (l.victim == victim && !l.decided) {
                decide(l, success);
                return;
            }
        }
    }

    private static void decide(Last l, boolean success) {
        l.decided = true;
        ServerLevel level = l.user.serverLevel();
        Vec3 at = l.victim.getBoundingBox().getCenter();
        level.playSound(null, at.x, at.y, at.z, success ? ModSounds.LAST_JARONA_PARRY.get() : ModSounds.JARONA_HIT.get(),
                SoundSource.PLAYERS, 1.6f, 1.0f);
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0);

        List<String> lines = success ? Cine.successLines() : Cine.failedLines(l.victim.getName().getString());
        String text = String.join("\n", lines);
        l.end = level.getGameTime() + Cine.dialogueTicks(lines);
        Net.CineFx msg = new Net.CineFx(Net.CineFx.DIALOGUE, success ? 1 : 0, text);
        Net.toPlayer(l.user, msg);
        if (l.victim instanceof ServerPlayer vp) Net.toPlayer(vp, msg);
    }

    private static void tickLasts(long now) {
        if (LASTS.isEmpty()) return;
        Iterator<Last> it = LASTS.values().iterator();
        List<Last> finished = new ArrayList<>();
        List<Last> undecided = new ArrayList<>();
        while (it.hasNext()) {
            Last l = it.next();
            if (!l.decided) {
                int wait = l.victim instanceof ServerPlayer ? Cine.QTE_TIMEOUT : 25;
                if (now - l.started > wait) undecided.add(l);
                continue;
            }
            if (now >= l.end) {
                it.remove();
                finished.add(l);
            }
        }
        for (Last l : undecided) decide(l, false);
        for (Last l : finished) {
            TimeSlow.release(l.victim);
            kill(l.victim, LAST, l.user);
            IMMUNE.remove(l.user.getUUID());
            Net.toPlayer(l.user, new Net.CineFx(Net.CineFx.END, 0, ""));
            if (l.victim instanceof ServerPlayer vp) Net.toPlayer(vp, new Net.CineFx(Net.CineFx.END, 0, ""));
            endOmega(l.user);
        }
    }

    // ------------------------------------------------------------------ Omega Flowery

    /** Called every tick while sneak-holding Jarona (not in Omega). Returns true when the charge completes. */
    public static boolean chargeTick(ServerPlayer p, int elapsed) {
        if (OMEGAS.containsKey(p.getUUID()) || busy(p)) return false;
        ServerLevel level = p.serverLevel();
        if (elapsed % 3 == 0) {
            double a = elapsed * 0.35;
            level.sendParticles(WHITE, p.getX() + Math.cos(a) * 0.8, p.getY() + 0.1 + (elapsed % 20) * 0.09,
                    p.getZ() + Math.sin(a) * 0.8, 1, 0, 0, 0, 0);
        }
        if (elapsed >= OMEGA_CHARGE) {
            beginOmega(p);
            return true;
        }
        return false;
    }

    private static void beginOmega(ServerPlayer p) {
        OMEGAS.put(p.getUUID(), new Omega());
        p.level().playSound(null, p, ModSounds.LEND_ME_YOUR_POWER.get(), SoundSource.PLAYERS, 1.6f, 1.0f);
        p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 0, false, false, false));
        IMMUNE.put(p.getUUID(), Long.MAX_VALUE);
    }

    private static void tickOmega(ServerPlayer p) {
        Omega o = OMEGAS.get(p.getUUID());
        if (o == null) return;
        o.t++;
        ServerLevel level = p.serverLevel();
        switch (o.phase) {
            case RISE -> {
                if (o.t % 2 == 0) level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY(0.5), p.getZ(), 2, 0.4, 0.6, 0.4, 0.03);
                if (o.t >= RISE) {
                    o.phase = Phase.TRANSFORM;
                    o.t = 0;
                    p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, TRANSFORM + SHOUT + 40, 0, false, false, false));
                    level.playSound(null, p, ModSounds.WITH_YOUR_POWERS_COMBINED.get(), SoundSource.PLAYERS, 1.6f, 1.0f);
                    Net.toLevel(p, new Net.OmegaState(p.getId(), (byte) 1));
                    level.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY(1.0), p.getZ(), 1, 0, 0, 0, 0);
                }
            }
            case TRANSFORM -> {
                if (o.t >= TRANSFORM) {
                    o.phase = Phase.SHOUT;
                    o.t = 0;
                    level.playSound(null, p, ModSounds.OMEGA_FLOWERY.get(), SoundSource.PLAYERS, 1.8f, 1.0f);
                    Net.toTrackingAndSelf(p, new Net.CineFx(Net.CineFx.OMEGA_SUB, SHOUT, p.getGameProfile().getName()));
                }
            }
            case SHOUT -> {
                if (o.t >= SHOUT) {
                    o.phase = Phase.ACTIVE;
                    o.t = 0;
                    IMMUNE.remove(p.getUUID());
                    Net.toLevel(p, new Net.OmegaState(p.getId(), (byte) 2));
                }
            }
            case ACTIVE -> {
                if (o.t >= THEME && !LASTS.containsKey(p.getUUID())) endOmega(p);
            }
        }
    }

    private static void endOmega(ServerPlayer p) {
        if (OMEGAS.remove(p.getUUID()) == null) return;
        IMMUNE.remove(p.getUUID());
        Net.toLevel(p, new Net.OmegaState(p.getId(), (byte) 0));
    }

    // ------------------------------------------------------------------ i-frames

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onAttack(LivingAttackEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide()) return;
        DamageSource src = event.getSource();
        if (src.is(FINISHER) || src.is(LAST)) return;
        Long until = IMMUNE.get(e.getUUID());
        if (until != null && e.level().getGameTime() <= until) {
            event.setCanceled(true);
            return;
        }
        if (held(e)) event.setCanceled(true);
    }

    // ------------------------------------------------------------------ housekeeping

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        long now = event.getServer().overworld().getGameTime();
        tickFinishers(now);
        tickLateHits(now);
        tickLasts(now);
        if ((now & 63) == 0) IMMUNE.values().removeIf(t -> t < now);
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        for (Map.Entry<UUID, Omega> en : OMEGAS.entrySet()) {
            ServerPlayer o = p.server.getPlayerList().getPlayer(en.getKey());
            if (o == null || o.level() != p.level()) continue;
            Phase ph = en.getValue().phase;
            byte phase = ph == Phase.ACTIVE ? (byte) 2 : ph == Phase.RISE ? (byte) 0 : (byte) 1;
            if (phase > 0) Net.toPlayer(p, new Net.OmegaState(o.getId(), phase));
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) forget(p);
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) forget(p);
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) endOmega(p);
    }

    private static void forget(ServerPlayer p) {
        RUNS.remove(p.getUUID());
        IMMUNE.remove(p.getUUID());
        endOmega(p);
        // a user who leaves mid-cinematic: let their Last Jarona victim go
        Last l = LASTS.remove(p.getUUID());
        if (l != null) {
            TimeSlow.release(l.victim);
            if (l.victim instanceof ServerPlayer vp) Net.toPlayer(vp, new Net.CineFx(Net.CineFx.END, 0, ""));
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        RUNS.clear();
        IMMUNE.clear();
        OMEGAS.clear();
        FINISHES.clear();
        LASTS.clear();
    }
}
