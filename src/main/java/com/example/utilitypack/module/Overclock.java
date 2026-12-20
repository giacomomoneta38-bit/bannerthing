package com.example.utilitypack.module;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.core.Grades;
import com.example.utilitypack.core.HeatModel;
import com.example.utilitypack.item.SandevistanItem;
import com.example.utilitypack.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Sandevistan. While it runs, the world around the user really runs slower (see TimeSlow and
 * the mixins) and the user moves at their normal speed. The client draws the green screen grade,
 * the rainbow echoes and the spine. Heat builds up while it runs; overheating locks it out.
 */
public class Overclock {
    private static final UUID SLOWED_ID = UUID.fromString("a7c5d1f0-3e2b-4a6c-9b1d-0c8e5f7a2b13");
    private static final UUID SLOWED_ATK_ID = UUID.fromString("a7c5d1f0-3e2b-4a6c-9b1d-0c8e5f7a2b14");
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.9f, 0.05f, 0.05f), 0.8f);

    private static final class State {
        final HeatModel heat = new HeatModel();
        boolean active;
        boolean syringe;
        int syringeLeft;
        int syringeTotal;
        Grades.Stats stats = Grades.of(3);
        ServerBossEvent bar;
        boolean barShown;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Other players currently slowed by someone's field -> game time the slow runs out. */
    private static final Map<UUID, Long> PLAYER_SLOW = new HashMap<>();

    // ------------------------------------------------------------------ public API

    /** Key press or /sandy toggle. */
    public static void toggle(ServerPlayer p) {
        if (!UtilityConfig.overclockEnabled()) return;
        State s = STATES.get(p.getUUID());
        if (s != null && s.active) {
            if (s.syringe) say(p, "The syringe has to run its course.", ChatFormatting.GRAY);
            else deactivate(p, s);
            return;
        }
        int grade = SandevistanItem.grade(p.getItemBySlot(EquipmentSlot.HEAD));
        if (grade == 0) {
            say(p, "You need a Sandevistan in your head slot.", ChatFormatting.GRAY);
            return;
        }
        s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        if (!s.heat.canActivate()) {
            say(p, s.heat.crashed() ? "Overheated. Cooling down..." : "Too hot. Let it cool.", ChatFormatting.RED);
            return;
        }
        activate(p, s, Grades.of(grade), false, 0);
    }

    /** Suspicious Syringe. Returns false if nothing happened. */
    public static boolean injectSyringe(ServerPlayer p) {
        if (!UtilityConfig.overclockEnabled()) return false;
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        if (s.active) {
            say(p, "Already running.", ChatFormatting.GRAY);
            return false;
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.HONEY_DRINK, SoundSource.PLAYERS, 1.0f, 0.6f);
        activate(p, s, Grades.SYRINGE, true, UtilityConfig.syringeTicks());
        return true;
    }

    public static String status(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        int grade = SandevistanItem.grade(p.getItemBySlot(EquipmentSlot.HEAD));
        StringBuilder sb = new StringBuilder(grade > 0 ? "Implant: " + Grades.of(grade).label() : "Implant: none worn");
        sb.append(" | Heat: ").append(s == null ? 0 : Math.round(s.heat.heat())).append('%');
        if (s != null && s.active) sb.append(s.syringe ? " | SYRINGE ACTIVE" : " | ACTIVE");
        if (s != null && s.heat.crashed()) sb.append(" | OVERHEATED");
        return sb.toString();
    }

    // ------------------------------------------------------------------ on / off

    private static void activate(ServerPlayer p, State s, Grades.Stats stats, boolean syringe, int syringeTicks) {
        s.active = true;
        s.syringe = syringe;
        s.syringeLeft = syringeTicks;
        s.syringeTotal = Math.max(1, syringeTicks);
        s.stats = stats;
        TimeSlow.set(p, stats.radius(), stats.slow());
        Net.toLevel(p, new Net.Zone(p.getId(), true, (float) stats.radius(), (float) stats.slow()));
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.7f);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.8f, 0.6f);
    }

    private static void deactivate(ServerPlayer p, State s) {
        if (!s.active) return;
        s.active = false;
        s.syringe = false;
        stopField(p);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0f, 1.5f);
    }

    private static void stopField(ServerPlayer p) {
        TimeSlow.remove(p);
        Net.toLevel(p, new Net.Zone(p.getId(), false, 0, 0));
    }

    private static void crash(ServerPlayer p, State s) {
        s.active = false;
        s.syringe = false;
        stopField(p);
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, 1));
        p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0, false, false, false));
        ServerLevel level = p.serverLevel();
        level.sendParticles(RED, p.getX(), p.getEyeY() - 0.1, p.getZ(), 20, 0.25, 0.2, 0.25, 0.02);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.PLAYERS, 1.0f, 0.7f);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0f, 0.5f);
        say(p, "// SYSTEM OVERHEAT", ChatFormatting.RED);
    }

    private static void endSyringe(ServerPlayer p, State s) {
        deactivate(p, s);
        int ticks = UtilityConfig.comedownTicks();
        if (ticks > 0) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 0));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0));
        }
    }

    // ------------------------------------------------------------------ per tick

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        long now = p.level().getGameTime();

        Long until = PLAYER_SLOW.get(p.getUUID());
        if (until != null && now > until) {
            PLAYER_SLOW.remove(p.getUUID());
            unslowPlayer(p);
        }
        if (!UtilityConfig.overclockEnabled()) return;

        int grade = SandevistanItem.grade(p.getItemBySlot(EquipmentSlot.HEAD));
        boolean wearing = grade > 0;
        State s = STATES.get(p.getUUID());
        if (s == null) {
            if (!wearing) return;
            s = new State();
            STATES.put(p.getUUID(), s);
        }

        if (s.active) {
            if (!s.syringe && !wearing) deactivate(p, s); // took it off
            else tickActive(p, s, now);
        }
        if (!s.active) tickIdle(p, s, wearing ? grade : 3, now);

        if (!s.active && !wearing && s.heat.heat() <= 0 && !s.heat.crashed()) {
            hideBar(p, s);
            STATES.remove(p.getUUID());
        }
    }

    private static void tickActive(ServerPlayer p, State s, long now) {
        if (s.syringe) {
            if (--s.syringeLeft <= 0) {
                endSyringe(p, s);
                return;
            }
        } else if (s.heat.tickActive(s.stats)) {
            crash(p, s);
            return;
        }

        if (now % 2 == 0 && UtilityConfig.slowOtherPlayers()) slowOtherPlayers(p, s.stats, now);
        if (!s.syringe && s.heat.fraction() > 0.7 && now % 5 == 0) {
            p.serverLevel().sendParticles(RED, p.getX(), p.getEyeY() - 0.15, p.getZ(), 1, 0.12, 0.02, 0.12, 0.0);
        }
        if (now % 2 == 0) {
            if (s.syringe) {
                bar(p, s, "OVERDRIVE", (float) s.syringeLeft / s.syringeTotal, BossEvent.BossBarColor.PINK);
            } else {
                float f = (float) s.heat.fraction();
                bar(p, s, "SANDEVISTAN " + s.stats.label() + "  HEAT", f,
                        f > 0.75f ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.GREEN);
            }
        }
    }

    private static void tickIdle(ServerPlayer p, State s, int grade, long now) {
        s.heat.tickIdle(Grades.of(grade));
        if (now % 4 != 0) return;
        if (s.heat.heat() > 0) {
            bar(p, s, s.heat.crashed() ? "OVERHEATED" : "COOLING", (float) s.heat.fraction(),
                    s.heat.crashed() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.WHITE);
        } else {
            hideBar(p, s);
        }
    }

    /** Players can't be tick-skipped (their client moves them), so they get very slow instead. */
    private static void slowOtherPlayers(ServerPlayer owner, Grades.Stats st, long now) {
        double r2 = st.radius() * st.radius();
        for (ServerPlayer other : owner.serverLevel().players()) {
            if (other == owner || TimeSlow.isOwner(other) || other.isSpectator() || other.distanceToSqr(owner) > r2) continue;
            AttributeInstance speed = other.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null && speed.getModifier(SLOWED_ID) == null) {
                speed.addTransientModifier(new AttributeModifier(SLOWED_ID, "utilitypack.slowed",
                        -st.slow(), AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
            AttributeInstance atk = other.getAttribute(Attributes.ATTACK_SPEED);
            if (atk != null && atk.getModifier(SLOWED_ATK_ID) == null) {
                atk.addTransientModifier(new AttributeModifier(SLOWED_ATK_ID, "utilitypack.slowed_attack",
                        -st.slow(), AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
            PLAYER_SLOW.put(other.getUUID(), now + 6);
        }
    }

    private static void unslowPlayer(ServerPlayer p) {
        AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (a != null) a.removeModifier(SLOWED_ID);
        AttributeInstance b = p.getAttribute(Attributes.ATTACK_SPEED);
        if (b != null) b.removeModifier(SLOWED_ATK_ID);
    }

    // ------------------------------------------------------------------ joining, leaving, dying

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) sendZones(p);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) sendZones(p);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) forget(p);
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s != null && s.active) {
            s.active = false;
            s.syringe = false;
            TimeSlow.remove(p);
        }
        sendZones(p);
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) forget(p);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        STATES.clear();
        PLAYER_SLOW.clear();
        TimeSlow.clear();
    }

    /** Tell one player about every field in their current dimension. */
    private static void sendZones(ServerPlayer p) {
        Net.toPlayer(p, new Net.Zone(-1, false, 0, 0));
        for (TimeSlow.Zone z : TimeSlow.zones()) {
            if (z.owner().level() == p.level()) {
                Net.toPlayer(p, new Net.Zone(z.owner().getId(), true, (float) z.radius(), (float) z.slow()));
            }
        }
    }

    private static void forget(ServerPlayer p) {
        State s = STATES.remove(p.getUUID());
        if (s != null) {
            if (s.active) stopField(p);
            hideBar(p, s);
        }
        TimeSlow.remove(p);
        unslowPlayer(p);
        PLAYER_SLOW.remove(p.getUUID());
    }

    // ------------------------------------------------------------------ helpers

    private static void say(ServerPlayer p, String text, ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    private static void bar(ServerPlayer p, State s, String title, float progress, BossEvent.BossBarColor color) {
        if (s.bar == null) {
            s.bar = new ServerBossEvent(Component.literal(title), color, BossEvent.BossBarOverlay.PROGRESS);
        }
        s.bar.setName(Component.literal(title));
        s.bar.setColor(color);
        s.bar.setProgress(Mth.clamp(progress, 0.0f, 1.0f));
        if (!s.barShown) {
            s.bar.addPlayer(p);
            s.barShown = true;
        }
    }

    private static void hideBar(ServerPlayer p, State s) {
        if (s.bar != null && s.barShown) {
            s.bar.removePlayer(p);
            s.barShown = false;
        }
    }
}
