package com.example.utilitypack.module;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModItems;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Red Scarf: +33 % healing (what you receive, and what your Healing Staff gives) while worn,
 * and the Scarf Whip: the scarf stretches out up to 8 blocks and snaps back, hitting what it touches.
 */
public class Scarf {
    public static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UtilityPack.MODID, "scarf_whip"));
    public static final float HEAL_BONUS = 1.33f;
    public static final int COOLDOWN = 20;
    public static final int OUT = 5, BACK = 5;   // ticks out, ticks back
    public static final double RANGE = 8.0;
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.85f, 0.15f, 0.3f), 1.0f);

    private static final class Lash {
        int age;
        final Set<UUID> hit = new HashSet<>();
    }

    private static final Map<UUID, Lash> LASHES = new HashMap<>();

    /** Worn in the head slot. */
    public static boolean holding(Player p) {
        return p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(ModItems.RED_SCARF.get());
    }

    /** From the client: sneak + right-click with an empty main hand. */
    public static void tryWhip(ServerPlayer p) {
        if (!holding(p) || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || p.isSpectator()) return;
        if (TimeSlow.isFrozen(p) || p.getCooldowns().isOnCooldown(ModItems.RED_SCARF.get())) return;
        whip(p);
        p.getCooldowns().addCooldown(ModItems.RED_SCARF.get(), COOLDOWN);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
    }

    /** The scarf's neck knot, where the whip comes out. */
    public static Vec3 neck(Player p) {
        return p.position().add(0, p.getBbHeight() * 0.78, 0);
    }

    public static void whip(ServerPlayer p) {
        LASHES.put(p.getUUID(), new Lash());
        Net.toTrackingAndSelf(p, new Net.Whip(p.getId(), OUT + BACK));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 1.5f);
    }

    /** How far the tip is out, 0..1, at this age. */
    public static double reach(float age) {
        if (age <= OUT) return Math.sin(age / OUT * Math.PI / 2);
        return Math.max(0, 1 - (age - OUT) / BACK);
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        Lash l = LASHES.get(p.getUUID());
        if (l == null) return;
        l.age++;
        if (l.age > OUT + BACK) {
            LASHES.remove(p.getUUID());
            return;
        }
        if (l.age > OUT + 1) return; // only the outward lash hits

        ServerLevel level = p.serverLevel();
        Vec3 from = neck(p);
        Vec3 look = p.getLookAngle();
        double len = RANGE * reach(l.age);
        Vec3 to = from.add(look.scale(len));
        HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) to = wall.getLocation();

        AABB sweep = new AABB(from, to).inflate(0.6);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, sweep, x -> x != p && x.isAlive() && !x.isSpectator())) {
            if (!e.getBoundingBox().inflate(0.45).clip(from, to).isPresent() || !l.hit.add(e.getUUID())) continue;
            DamageSource src = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE), p);
            e.hurt(src, 6f);
            e.knockback(0.8, -look.x, -look.z);
            Vec3 at = e.getBoundingBox().getCenter();
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0f, 1.3f);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.3);
            level.sendParticles(RED, at.x, at.y, at.z, 10, 0.25, 0.25, 0.25, 0.05);
        }
    }

    /** +33 % to all healing you receive while holding the scarf. */
    @SubscribeEvent
    public void onHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof Player p && holding(p)) event.setAmount(event.getAmount() * HEAL_BONUS);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LASHES.remove(event.getEntity().getUUID());
    }
}
