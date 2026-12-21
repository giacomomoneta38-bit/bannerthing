package com.example.utilitypack.module;

import com.example.utilitypack.item.sword.ChronosItem;
import com.example.utilitypack.item.sword.LegendSword;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Chronos: slowed projectiles, faster swings, and the Stopwatch freeze (uses the Sandevistan hold). */
public class Chronos {
    public static final DustParticleOptions CLOCK = new DustParticleOptions(new Vector3f(0.75f, 0.92f, 1f), 0.9f);
    public static final DustParticleOptions BRASS = new DustParticleOptions(new Vector3f(1f, 0.8f, 0.35f), 1.0f);
    private static final double FIELD = 7, FREEZE_RADIUS = 10;
    private static final int FREEZE_TICKS = 80;

    private record Frozen(ServerLevel level, Entity entity, long until) {}

    private static final List<Frozen> FROZEN = new ArrayList<>();

    /** Every tick while held in the main hand. */
    public static void held(ServerPlayer p, ItemStack stack) {
        ServerLevel l = p.serverLevel();
        if (l.getGameTime() % 5 == 0)
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 12, 2, true, false, false)); // faster swing animation
        for (Projectile proj : l.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(FIELD),
                x -> x.getOwner() != p && !x.getPersistentData().getBoolean("ChronosSlowed"))) {
            proj.getPersistentData().putBoolean("ChronosSlowed", true);
            proj.setDeltaMovement(proj.getDeltaMovement().scale(0.3));
            if (proj instanceof AbstractHurtingProjectile h) {
                h.xPower *= 0.3;
                h.yPower *= 0.3;
                h.zPower *= 0.3;
            }
            proj.hurtMarked = true;
            l.sendParticles(CLOCK, proj.getX(), proj.getY(), proj.getZ(), 8, 0.2, 0.2, 0.2, 0);
            l.playSound(null, proj.getX(), proj.getY(), proj.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.6f, 0.6f);
            LegendSword.setEnergy(stack, LegendSword.energy(stack) + 2);
        }
        // the faint ring of the field
        if (l.getGameTime() % 10 == 0) {
            double a = l.getGameTime() * 0.05;
            for (int i = 0; i < 12; i++) {
                double b = a + i * Math.PI / 6;
                l.sendParticles(CLOCK, p.getX() + Math.cos(b) * FIELD, p.getY() + 0.1, p.getZ() + Math.sin(b) * FIELD, 1, 0, 0, 0, 0);
            }
        }
    }

    @SubscribeEvent
    public void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(p.getMainHandItem().getItem() instanceof ChronosItem)) return;
        if (!(event.getTarget() instanceof LivingEntity)) return;
        ItemStack s = p.getMainHandItem();
        LegendSword.setEnergy(s, LegendSword.energy(s) + (p.getAttackStrengthScale(0.5f) > 0.9f ? 7 : 3));
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_HAT.get(), SoundSource.PLAYERS, 0.6f, 1.8f);
    }

    /** The ultimate key with Chronos in hand. */
    public static void ultimate(ServerPlayer p) {
        ItemStack s = p.getMainHandItem();
        if (LegendSword.energy(s) < LegendSword.MAX) {
            p.displayClientMessage(Component.literal("Time " + LegendSword.energy(s) + "/" + LegendSword.MAX).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        LegendSword.setEnergy(s, 0);
        ServerLevel l = p.serverLevel();
        long until = l.getGameTime() + FREEZE_TICKS;
        int n = 0;
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(FREEZE_RADIUS), x -> Swords.canHit(x, p) && !(x instanceof com.example.utilitypack.entity.FirstSovereign))) {
            if (e.distanceTo(p) > FREEZE_RADIUS || n++ >= 40) continue;
            freeze(l, e, until);
        }
        Vec3 c = p.position();
        for (int r = 2; r <= 10; r += 2) {
            for (int i = 0; i < r * 6; i++) {
                double a = i * Math.PI * 2 / (r * 6);
                l.sendParticles(r % 4 == 0 ? BRASS : CLOCK, c.x + Math.cos(a) * r, c.y + 0.2, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
        }
        // clock hands sweeping out from you
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6;
            for (double d = 1; d < 10; d += 0.7) l.sendParticles(BRASS, c.x + Math.cos(a) * d, c.y + 0.25, c.z + Math.sin(a) * d, 1, 0, 0, 0, 0);
        }
        l.playSound(null, c.x, c.y, c.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2f, 0.5f);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.5f, 0.5f);
        p.displayClientMessage(Component.literal("\u231B STOPWATCH").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), true);
    }

    private static void freeze(ServerLevel l, LivingEntity e, long until) {
        FROZEN.add(new Frozen(l, e, until));
        if (e instanceof Player pl) {
            // players move themselves, so pin them with effects instead
            pl.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FREEZE_TICKS, 9, false, false, true));
            pl.addEffect(new MobEffectInstance(MobEffects.JUMP, FREEZE_TICKS, 250, false, false, false));
            pl.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, FREEZE_TICKS, 4, false, false, true));
            pl.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, FREEZE_TICKS, 3, false, false, true));
            pl.setDeltaMovement(Vec3.ZERO);
            pl.hurtMarked = true;
        } else {
            TimeSlow.hold(e);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || FROZEN.isEmpty()) return;
        FROZEN.removeIf(f -> {
            Entity e = f.entity();
            long now = f.level().getGameTime();
            if (now >= f.until() || !e.isAlive()) {
                TimeSlow.release(e);
                if (e.isAlive()) {
                    f.level().sendParticles(CLOCK, e.getX(), e.getY(0.5), e.getZ(), 15, 0.3, 0.5, 0.3, 0.05);
                    f.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.6f);
                }
                return true;
            }
            // frozen mobs skip their ticks, so run their hurt timer here or they'd only take one hit
            if (e instanceof LivingEntity le && !(e instanceof Player) && le.invulnerableTime > 0) le.invulnerableTime--;
            if (now % 10 == 0) {
                double a = now * 0.3;
                for (int i = 0; i < 6; i++) {
                    double b = a + i * Math.PI / 3;
                    f.level().sendParticles(CLOCK, e.getX() + Math.cos(b) * e.getBbWidth(), e.getY(0.5), e.getZ() + Math.sin(b) * e.getBbWidth(), 1, 0, 0, 0, 0);
                }
                f.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.NOTE_BLOCK_HAT.get(), SoundSource.PLAYERS, 0.4f, 0.6f);
            }
            return false;
        });
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        for (Frozen f : FROZEN) TimeSlow.release(f.entity());
        FROZEN.clear();
    }
}
