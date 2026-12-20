package com.example.utilitypack.module;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.core.Grades;
import com.example.utilitypack.core.HeatModel;
import com.example.utilitypack.core.Silhouette;
import com.example.utilitypack.core.SlowTick;
import com.example.utilitypack.core.SneakTap;
import com.example.utilitypack.core.Trigger;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingSwapItemsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The implant module. Worn in the head slot, switched on with a per-player trigger.
 * While running: faster player, slowed surroundings, afterimages, echo hits and a heat meter.
 * A Suspicious Syringe does the same for a few seconds with no implant and no heat.
 */
public class Overclock {
    private static final UUID SPEED_ID = UUID.fromString("a7c5d1f0-3e2b-4a6c-9b1d-0c8e5f7a2b11");
    private static final UUID ATTACK_ID = UUID.fromString("a7c5d1f0-3e2b-4a6c-9b1d-0c8e5f7a2b12");
    private static final UUID SLOWED_ID = UUID.fromString("a7c5d1f0-3e2b-4a6c-9b1d-0c8e5f7a2b13");

    private static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(0.0f, 0.9f, 1.0f), 1.0f);
    private static final DustParticleOptions MAGENTA = new DustParticleOptions(new Vector3f(1.0f, 0.1f, 0.8f), 1.0f);
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.9f, 0.05f, 0.05f), 0.8f);

    private static final String TRIGGER_KEY = "utilitypack_trigger";

    private static final class State {
        final HeatModel heat = new HeatModel();
        final SneakTap tap = new SneakTap();
        boolean active;
        boolean syringe;
        int syringeLeft;
        int syringeTotal;
        Grades.Stats stats = Grades.of(3);
        ServerBossEvent bar;
        boolean barShown;
    }

    private record Slowed(long until, double slow) {}

    private record Echo(long due, ServerLevel level, UUID attacker, int targetId, float damage) {}

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<Integer, Slowed> SLOWED = new HashMap<>();
    private static final Map<UUID, Long> PLAYER_SLOW = new HashMap<>();
    private static final List<Echo> ECHOES = new ArrayList<>();
    private static boolean echoing;

    // ------------------------------------------------------------------ public API (commands)

    public static Trigger triggerOf(ServerPlayer player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        Trigger t = Trigger.parse(persisted.getString(TRIGGER_KEY));
        return t != null ? t : UtilityConfig.defaultTrigger();
    }

    public static void setTrigger(ServerPlayer player, Trigger trigger) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putString(TRIGGER_KEY, trigger.id);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** Switch on/off. Used by every trigger and by /sandy toggle. */
    public static void toggle(ServerPlayer p) {
        if (!UtilityConfig.overclockEnabled()) return;
        State s = STATES.get(p.getUUID());
        if (s != null && s.active) {
            if (s.syringe) {
                say(p, "The syringe has to run its course.", ChatFormatting.GRAY);
            } else {
                deactivate(p, s);
            }
            return;
        }
        int grade = OverclockItems.implantGrade(p.getItemBySlot(EquipmentSlot.HEAD));
        if (grade == 0) {
            say(p, "You need a Sandevistan in your head slot.", ChatFormatting.GRAY);
            return;
        }
        if (s == null) {
            s = new State();
            STATES.put(p.getUUID(), s);
        }
        if (!s.heat.canActivate()) {
            say(p, s.heat.crashed() ? "Overheated. Cooling down..." : "Too hot. Let it cool.", ChatFormatting.RED);
            return;
        }
        activate(p, s, Grades.of(grade), false, 0);
    }

    public static String status(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        int grade = OverclockItems.implantGrade(p.getItemBySlot(EquipmentSlot.HEAD));
        StringBuilder sb = new StringBuilder();
        sb.append(grade > 0 ? "Implant: " + Grades.of(grade).label() : "Implant: none worn");
        sb.append(" | Trigger: ").append(triggerOf(p).description);
        if (s != null) {
            sb.append(" | Heat: ").append(Math.round(s.heat.heat())).append('%');
            if (s.active) sb.append(s.syringe ? " | SYRINGE ACTIVE" : " | ACTIVE");
            if (s.heat.crashed()) sb.append(" | OVERHEATED");
        } else {
            sb.append(" | Heat: 0%");
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ triggers

    @SubscribeEvent
    public void onSwapHands(LivingSwapItemsEvent.Hands event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (!UtilityConfig.overclockEnabled() || triggerOf(p) != Trigger.SWAP) return;
        if (OverclockItems.implantGrade(p.getItemBySlot(EquipmentSlot.HEAD)) == 0) return;
        event.setCanceled(true);
        toggle(p);
    }

    @SubscribeEvent
    public void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = event.getItemStack();
        if (!OverclockItems.isSyringe(stack)) return;

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        if (!UtilityConfig.overclockEnabled()) return;

        State s = STATES.get(p.getUUID());
        if (s != null && s.active) {
            say(p, "Already running.", ChatFormatting.GRAY);
            return;
        }
        if (s == null) {
            s = new State();
            STATES.put(p.getUUID(), s);
        }
        if (!p.getAbilities().instabuild) stack.shrink(1);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.HONEY_DRINK, SoundSource.PLAYERS, 1.0f, 0.6f);
        activate(p, s, Grades.SYRINGE, true, UtilityConfig.syringeTicks());
    }

    /** The implant is a carved pumpkin underneath: stop it being placed as a block. */
    @SubscribeEvent
    public void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (OverclockItems.implantGrade(event.getItemStack()) > 0) {
            event.setUseItem(Event.Result.DENY);
        }
    }

    // ------------------------------------------------------------------ on / off

    private static void activate(ServerPlayer p, State s, Grades.Stats stats, boolean syringe, int syringeTicks) {
        s.active = true;
        s.syringe = syringe;
        s.syringeLeft = syringeTicks;
        s.syringeTotal = Math.max(1, syringeTicks);
        s.stats = stats;
        applyModifiers(p, stats);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 1.8f);
        say(p, syringe ? "// OVERDRIVE" : "// SANDEVISTAN ONLINE", ChatFormatting.AQUA);
    }

    private static void deactivate(ServerPlayer p, State s) {
        if (!s.active) return;
        s.active = false;
        s.syringe = false;
        removeModifiers(p);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0f, 1.6f);
        say(p, "// offline", ChatFormatting.DARK_AQUA);
    }

    private static void crash(ServerPlayer p, State s) {
        s.active = false;
        s.syringe = false;
        removeModifiers(p);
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

    private static void applyModifiers(ServerPlayer p, Grades.Stats st) {
        removeModifiers(p);
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.addTransientModifier(new AttributeModifier(SPEED_ID, "utilitypack.overclock.speed",
                    st.speedBonus(), AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        AttributeInstance atk = p.getAttribute(Attributes.ATTACK_SPEED);
        if (atk != null) {
            atk.addTransientModifier(new AttributeModifier(ATTACK_ID, "utilitypack.overclock.attack",
                    st.attackSpeedBonus(), AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    private static void removeModifiers(ServerPlayer p) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SPEED_ID);
        AttributeInstance atk = p.getAttribute(Attributes.ATTACK_SPEED);
        if (atk != null) atk.removeModifier(ATTACK_ID);
    }

    // ------------------------------------------------------------------ per-tick

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        long now = p.level().getGameTime();

        if (!PLAYER_SLOW.isEmpty()) {
            Long until = PLAYER_SLOW.get(p.getUUID());
            if (until != null && now > until) {
                PLAYER_SLOW.remove(p.getUUID());
                AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
                if (a != null) a.removeModifier(SLOWED_ID);
            }
        }
        if (!UtilityConfig.overclockEnabled()) return;

        int grade = OverclockItems.implantGrade(p.getItemBySlot(EquipmentSlot.HEAD));
        boolean wearing = grade > 0;
        State s = STATES.get(p.getUUID());
        if (s == null) {
            if (!wearing) return;
            s = new State();
            STATES.put(p.getUUID(), s);
        }

        boolean tapped = s.tap.update(p.isShiftKeyDown(), now);
        if (wearing && tapped && triggerOf(p) == Trigger.SNEAK) toggle(p);

        if (s.active) {
            if (!s.syringe && !wearing) {
                deactivate(p, s); // took the implant off
            } else {
                tickActive(p, s, now);
            }
        }
        if (!s.active) tickIdle(p, s, wearing ? grade : 3);

        if (!s.active && !wearing && s.heat.heat() <= 0 && !s.heat.crashed()) {
            hideBar(p, s);
            STATES.remove(p.getUUID());
        }
    }

    private static void tickActive(ServerPlayer p, State s, long now) {
        Grades.Stats st = s.stats;

        if (s.syringe) {
            if (--s.syringeLeft <= 0) {
                endSyringe(p, s);
                return;
            }
        } else if (s.heat.tickActive(st)) {
            crash(p, s);
            return;
        }

        if (now % 4 == 0) refreshEffects(p, st);
        if (now % 2 == 0) slowField(p, st, now);
        if (UtilityConfig.afterimages() && now % 3 == 0) afterimage(p, now);

        if (!s.syringe && s.heat.fraction() > 0.7 && now % 5 == 0) {
            p.serverLevel().sendParticles(RED, p.getX(), p.getEyeY() - 0.15, p.getZ(), 1, 0.12, 0.02, 0.12, 0.0);
        }

        if (now % 2 == 0) {
            if (s.syringe) {
                bar(p, s, "OVERDRIVE", (float) s.syringeLeft / s.syringeTotal, BossEvent.BossBarColor.PINK);
            } else {
                float f = (float) s.heat.fraction();
                bar(p, s, "SANDEVISTAN " + st.label() + "  HEAT", f,
                        f > 0.75f ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE);
            }
        }
    }

    private static void tickIdle(ServerPlayer p, State s, int grade) {
        s.heat.tickIdle(Grades.of(grade));
        long now = p.level().getGameTime();
        if (now % 4 != 0) return;
        if (s.heat.heat() > 0) {
            bar(p, s, s.heat.crashed() ? "OVERHEATED" : "COOLING", (float) s.heat.fraction(),
                    s.heat.crashed() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.WHITE);
        } else {
            hideBar(p, s);
        }
    }

    private static void refreshEffects(ServerPlayer p, Grades.Stats st) {
        if (st.jumpLevel() > 0) {
            p.addEffect(new MobEffectInstance(MobEffects.JUMP, 12, st.jumpLevel() - 1, true, false, false));
        }
        if (st.hasteLevel() > 0) {
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 12, st.hasteLevel() - 1, true, false, false));
        }
    }

    // ------------------------------------------------------------------ slow field

    private static void slowField(ServerPlayer p, Grades.Stats st, long now) {
        ServerLevel level = p.serverLevel();
        double r = st.radius();
        AABB box = p.getBoundingBox().inflate(r);

        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> x != p && x.isAlive())) {
            if (e.distanceToSqr(p) > r * r) continue;
            if (e instanceof ServerPlayer other) {
                if (UtilityConfig.slowOtherPlayers()) slowPlayer(other, st, now);
                continue;
            }
            if (e instanceof TamableAnimal pet && pet.isOwnedBy(p)) continue;
            SLOWED.put(e.getId(), new Slowed(now + 6, st.slow()));
        }

        double cap = 0.35 * (1.0 - st.slow());
        for (Projectile proj : level.getEntitiesOfClass(Projectile.class, box)) {
            if (proj.getOwner() == p || proj.distanceToSqr(p) > r * r) continue;
            Vec3 v = proj.getDeltaMovement();
            double len = v.length();
            if (len > cap && len > 1.0E-6) {
                proj.setDeltaMovement(v.scale(cap / len));
            }
        }

        if ((now & 31) == 0) SLOWED.values().removeIf(sl -> sl.until() < now);
    }

    private static void slowPlayer(ServerPlayer other, Grades.Stats st, long now) {
        AttributeInstance a = other.getAttribute(Attributes.MOVEMENT_SPEED);
        if (a == null) return;
        a.removeModifier(SLOWED_ID);
        a.addTransientModifier(new AttributeModifier(SLOWED_ID, "utilitypack.overclock.slowed",
                -st.slow() * 0.8, AttributeModifier.Operation.MULTIPLY_TOTAL));
        PLAYER_SLOW.put(other.getUUID(), now + 6);
    }

    /** Skip some ticks of slowed mobs, which is real slow motion for them. */
    @SubscribeEvent
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (SLOWED.isEmpty()) return;
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide()) return;
        Slowed s = SLOWED.get(e.getId());
        if (s == null) return;
        long now = e.level().getGameTime();
        if (now > s.until()) {
            SLOWED.remove(e.getId());
            return;
        }
        if (event.isCancelable() && SlowTick.skip(now, s.slow())) {
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ afterimages

    private static void afterimage(ServerPlayer p, long now) {
        double dx = p.getX() - p.xo;
        double dz = p.getZ() - p.zo;
        if (dx * dx + dz * dz < 0.04) return; // standing still: no trail
        ServerLevel level = p.serverLevel();
        DustParticleOptions color = (now / 3) % 2 == 0 ? CYAN : MAGENTA;
        // drawn where the player was a moment ago, so it trails behind instead of sitting on the camera
        for (double[] pt : Silhouette.points(p.getYRot())) {
            level.sendParticles(color, p.xo + pt[0], p.yo + pt[1], p.zo + pt[2], 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ echo hits

    @SubscribeEvent
    public void onHurt(LivingHurtEvent event) {
        if (echoing || !UtilityConfig.echoHits()) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || event.getSource().getDirectEntity() != p) return;
        State s = STATES.get(p.getUUID());
        if (s == null || !s.active) return;
        int n = s.stats.echoHits();
        if (n <= 0) return;
        long now = p.level().getGameTime();
        float dmg = event.getAmount() * (float) s.stats.echoDamage();
        if (dmg <= 0) return;
        for (int i = 1; i <= n; i++) {
            ECHOES.add(new Echo(now + 3L * i, p.serverLevel(), p.getUUID(), event.getEntity().getId(), dmg));
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ECHOES.isEmpty()) return;
        Iterator<Echo> it = ECHOES.iterator();
        List<Echo> due = new ArrayList<>();
        while (it.hasNext()) {
            Echo e = it.next();
            if (e.level().getGameTime() >= e.due()) {
                due.add(e);
                it.remove();
            }
        }
        for (Echo e : due) {
            Player attacker = e.level().getPlayerByUUID(e.attacker());
            Entity target = e.level().getEntity(e.targetId());
            if (!(attacker instanceof ServerPlayer p) || !p.isAlive()) continue;
            if (!(target instanceof LivingEntity victim) || !victim.isAlive()) continue;
            victim.invulnerableTime = 0;
            echoing = true;
            try {
                victim.hurt(e.level().damageSources().playerAttack(p), e.damage());
            } finally {
                echoing = false;
            }
            e.level().sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.5), victim.getZ(), 8, 0.3, 0.3, 0.3, 0.2);
            e.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.8f, 1.4f);
        }
    }

    // ------------------------------------------------------------------ cleanup

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) forget(p);
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            State s = STATES.get(p.getUUID());
            if (s != null && s.active && !s.syringe) deactivate(p, s);
        }
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) forget(p);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        STATES.clear();
        SLOWED.clear();
        PLAYER_SLOW.clear();
        ECHOES.clear();
    }

    private static void forget(ServerPlayer p) {
        State s = STATES.remove(p.getUUID());
        if (s != null) {
            if (s.active) removeModifiers(p);
            hideBar(p, s);
        }
        AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (a != null) a.removeModifier(SLOWED_ID);
        PLAYER_SLOW.remove(p.getUUID());
    }

    // ------------------------------------------------------------------ commands

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        OverclockCommands.register(event.getDispatcher());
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
