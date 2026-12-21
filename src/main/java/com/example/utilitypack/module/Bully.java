package com.example.utilitypack.module;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModItems;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bully (admin). While held:
 * - punches do 3 hearts through armor (armor isn't worn down), with light Jarona-style knockback and VFX
 * - you take 75 % less damage
 * - left-click a door (iron too) to kick it open; nobody can use it for 5 s
 * - right-click: toggle the ambience; below 2 hearts: ENRAGED instead (heal to full, 60 s of
 *   10-heart punches, no damage taken, red eyes)
 * - sneak + hold right-click 5 s: RAGE (the rage theme plays; same buffs until it ends)
 */
public class Bully {
    public static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(UtilityPack.MODID, "bully"));
    public static final int RAGE_CHARGE = 100;
    private static final int ENRAGED_TICKS = 1200;
    private static final int DOOR_LOCK = 100;
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1f, 0.05f, 0.05f), 0.9f);
    private static final DustParticleOptions DARK_RED = new DustParticleOptions(new Vector3f(0.55f, 0f, 0f), 1.4f);

    private static final Map<UUID, Long> ENRAGED = new HashMap<>();
    private static final Map<UUID, Long> PREVIEW = new HashMap<>();
    private static final Map<String, Long> LOCKED_DOORS = new HashMap<>();

    // ------------------------------------------------------------------ state

    public static boolean holding(Player p) {
        return p.getMainHandItem().is(ModItems.BULLY.get()) || p.getOffhandItem().is(ModItems.BULLY.get());
    }

    public static boolean enraged(ServerPlayer p) {
        Long until = ENRAGED.get(p.getUUID());
        return until != null && p.level().getGameTime() < until;
    }

    public static boolean rage(ServerPlayer p) {
        return Themes.current(p) == Themes.Track.BULLY_RAGE;
    }

    public static boolean powered(ServerPlayer p) {
        return enraged(p) || rage(p);
    }

    /** Right-click without sneaking. */
    public static void rightClick(ServerPlayer p) {
        if (p.getHealth() <= 4f && !powered(p)) {
            enrage(p);
            return;
        }
        if (rage(p)) return;
        if (Themes.current(p) == Themes.Track.BULLY_AMBIENCE) Themes.stop(p);
        else Themes.play(p, Themes.Track.BULLY_AMBIENCE);
    }

    public static void startRage(ServerPlayer p) {
        Themes.play(p, Themes.Track.BULLY_RAGE);
        burst(p);
    }

    private static void enrage(ServerPlayer p) {
        ENRAGED.put(p.getUUID(), p.level().getGameTime() + ENRAGED_TICKS);
        p.setHealth(p.getMaxHealth());
        p.level().playSound(null, p, ModSounds.BULLY_ENRAGED.get(), SoundSource.PLAYERS, 1.6f, 1.0f);
        burst(p);
    }

    private static void burst(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        l.sendParticles(ParticleTypes.FLASH, p.getX(), p.getY(1.0), p.getZ(), 1, 0, 0, 0, 0);
        l.sendParticles(DARK_RED, p.getX(), p.getY(0.5), p.getZ(), 60, 0.6, 0.9, 0.6, 0.05);
        l.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY(0.2), p.getZ(), 20, 0.5, 0.1, 0.5, 0.05);
    }

    // ------------------------------------------------------------------ punches

    @SubscribeEvent
    public void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.getMainHandItem().is(ModItems.BULLY.get())) return;
        if (!(event.getTarget() instanceof LivingEntity target) || !target.isAlive()) return;
        event.setCanceled(true);
        float strength = p.getAttackStrengthScale(0.5f);
        p.resetAttackStrengthTicker();
        boolean heavy = powered(p);
        float dmg = (heavy ? 20f : 6f) * Math.max(0.2f, strength * strength);
        ServerLevel level = p.serverLevel();
        DamageSource src = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE), p);

        target.invulnerableTime = 0;
        if (!target.hurt(src, dmg)) return;
        Vec3 d = target.position().subtract(p.position());
        Vec3 dir = new Vec3(d.x, 0, d.z).lengthSqr() < 1e-4 ? p.getLookAngle() : new Vec3(d.x, 0, d.z).normalize();
        double kb = (heavy ? 2.6 : 1.1) * Math.max(0.3, strength);
        target.knockback(kb, -dir.x, -dir.z);
        target.setDeltaMovement(target.getDeltaMovement().add(0, heavy ? 0.5 : 0.25, 0));
        target.hurtMarked = true;

        Vec3 at = target.getBoundingBox().getCenter();
        level.playSound(null, at.x, at.y, at.z, ModSounds.JARONA_HIT.get(), SoundSource.PLAYERS, heavy ? 1.6f : 1.1f, heavy ? 0.55f : 0.72f);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, heavy ? 30 : 12, 0.25, 0.25, 0.25, 0.45);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        if (heavy) {
            level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            level.sendParticles(DARK_RED, at.x, at.y, at.z, 25, 0.3, 0.3, 0.3, 0.1);
        }
    }

    // ------------------------------------------------------------------ toughness

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onAttacked(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !holding(p) || !powered(p)) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true); // 100 % resistance while enraged / raging
    }

    @SubscribeEvent
    public void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !holding(p)) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setAmount(event.getAmount() * 0.25f); // 75 % resistance
    }

    // ------------------------------------------------------------------ doors

    private static String key(Level level, BlockPos pos) {
        return level.dimension().location() + "|" + pos.asLong();
    }

    private static BlockPos lower(BlockState state, BlockPos pos) {
        return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    @SubscribeEvent
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ServerPlayer p)) return;
        if (!p.getMainHandItem().is(ModItems.BULLY.get())) return;
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!(state.getBlock() instanceof DoorBlock door)) return;
        event.setCanceled(true);
        ServerLevel level = p.serverLevel();
        BlockPos base = lower(state, event.getPos());
        String k = key(level, base);
        Long until = LOCKED_DOORS.get(k);
        if (until != null && level.getGameTime() < until) return;
        door.setOpen(p, level, level.getBlockState(base), base, true);
        LOCKED_DOORS.put(k, level.getGameTime() + DOOR_LOCK);
        level.playSound(null, base, ModSounds.BULLY_DOOR_KICK.get(), SoundSource.BLOCKS, 1.5f, 1.0f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), base.getX() + 0.5, base.getY() + 1.0,
                base.getZ() + 0.5, 30, 0.3, 0.6, 0.3, 0.15);
        level.sendParticles(ParticleTypes.CLOUD, base.getX() + 0.5, base.getY() + 0.6, base.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.05);
    }

    @SubscribeEvent
    public void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!(state.getBlock() instanceof DoorBlock)) return;
        if (event.getLevel().isClientSide()) return;
        Long until = LOCKED_DOORS.get(key(event.getLevel(), lower(state, event.getPos())));
        if (until != null && event.getLevel().getGameTime() < until) {
            event.setUseBlock(Event.Result.DENY);
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ red eyes

    private static final String EYES = "utilitypack_bully_eyes";
    public static final float DEF_SPACING = 0.25f, DEF_HEIGHT = 0.0f, DEF_DEPTH = 0.27f;

    public static float[] eyes(ServerPlayer p) {
        CompoundTag t = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(EYES);
        if (t.isEmpty()) return new float[]{DEF_SPACING, DEF_HEIGHT, DEF_DEPTH};
        return new float[]{t.getFloat("Spacing"), t.getFloat("Height"), t.getFloat("Depth")};
    }

    public static void setEyes(ServerPlayer p, float spacing, float height, float depth) {
        CompoundTag root = p.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag t = new CompoundTag();
        t.putFloat("Spacing", Mth.clamp(spacing, 0f, 0.6f));
        t.putFloat("Height", Mth.clamp(height, -0.4f, 0.4f));
        t.putFloat("Depth", Mth.clamp(depth, -0.2f, 0.6f));
        persisted.put(EYES, t);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
        PREVIEW.put(p.getUUID(), p.level().getGameTime() + 60);
    }

    public static void openEditor(ServerPlayer p) {
        float[] e = eyes(p);
        Net.toPlayer(p, new Net.OpenEyeEditor(e[0], e[1], e[2]));
        PREVIEW.put(p.getUUID(), p.level().getGameTime() + 60);
    }

    private static void eyeParticles(ServerPlayer p, boolean strong) {
        float[] e = eyes(p);
        float yaw = p.getYHeadRot() * Mth.DEG_TO_RAD;
        float pitch = p.getXRot() * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        Vec3 up = right.cross(forward).scale(-1);
        Vec3 center = p.getEyePosition().add(forward.scale(e[2])).add(up.scale(e[1]));
        ServerLevel level = p.serverLevel();
        for (int side = -1; side <= 1; side += 2) {
            Vec3 at = center.add(right.scale(side * e[0] / 2));
            level.sendParticles(RED, at.x, at.y, at.z, strong ? 2 : 1, 0.01, 0.01, 0.01, 0);
            // a short streak trailing back from each eye
            if (strong) {
                Vec3 tail = at.subtract(forward.scale(0.15)).add(right.scale(side * 0.05));
                level.sendParticles(RED, tail.x, tail.y, tail.z, 1, 0.02, 0.01, 0.02, 0);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        long now = p.level().getGameTime();
        Long until = ENRAGED.get(p.getUUID());
        if (until != null && now >= until) ENRAGED.remove(p.getUUID());
        boolean powered = powered(p);
        Long preview = PREVIEW.get(p.getUUID());
        if (powered || (preview != null && now < preview)) eyeParticles(p, powered);
        if (powered && now % 4 == 0) {
            p.serverLevel().sendParticles(DARK_RED, p.getX(), p.getY(0.4), p.getZ(), 2, 0.35, 0.5, 0.35, 0.01);
        }
        if ((now & 255) == 0) LOCKED_DOORS.values().removeIf(t -> t < now);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ENRAGED.remove(event.getEntity().getUUID());
        PREVIEW.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        ENRAGED.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        ENRAGED.clear();
        PREVIEW.clear();
        LOCKED_DOORS.clear();
    }
}
