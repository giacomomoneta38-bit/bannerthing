package com.example.utilitypack.item.staff;

import com.example.utilitypack.entity.StaffBolt;
import com.example.utilitypack.module.CombatStaffs;
import com.example.utilitypack.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Seeker: hold right-click with your crosshair on someone for 3 s to lock on (look away and it
 * resets). Then right-click to fire 5 homing missiles, 1.5 hearts each. They turn slowly, die on
 * walls and after 15 s, so they can be juked or outlived. 20 s cooldown after a burst.
 */
public class SeekerStaff extends StaffItem {
    private static final double RANGE = 40;
    private static final int MISSILES = 5;

    private record Aim(int targetId, int ticks) {}

    private static final Map<UUID, Aim> AIMING = new HashMap<>();
    private static final Map<UUID, int[]> BURSTS = new HashMap<>(); // {target id, missiles left, ticks to next}

    public SeekerStaff(Properties props) {
        super(props, 400, "Hold on a target for 3 s to lock on", "Then right-click: 5 homing missiles (1.5 hearts each)",
                "Missiles turn slowly, die on walls and after 15 s");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer p) {
            CombatStaffs.Lock lock = CombatStaffs.lock(p);
            Entity target = lock == null ? null : p.serverLevel().getEntity(lock.targetId());
            if (target instanceof LivingEntity le && le.isAlive() && !BURSTS.containsKey(p.getUUID())) {
                BURSTS.put(p.getUUID(), new int[]{le.getId(), MISSILES, 0});
                CombatStaffs.clearLock(p);
                spent(p, stack, hand);
                player.swing(hand, true);
                return InteractionResultHolder.success(stack);
            }
        }
        player.startUsingItem(hand); // hold to lock on
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel sl) || !(entity instanceof ServerPlayer p)) return;
        LivingEntity looked = lookedAt(p);
        Aim aim = AIMING.get(p.getUUID());
        if (looked == null) {
            AIMING.remove(p.getUUID());
            p.displayClientMessage(Component.literal("Seeker: no target").withStyle(ChatFormatting.DARK_GRAY), true);
            return;
        }
        int ticks = aim != null && aim.targetId() == looked.getId() ? aim.ticks() + 1 : 1;
        AIMING.put(p.getUUID(), new Aim(looked.getId(), ticks));
        int pct = Math.min(100, ticks * 100 / CombatStaffs.LOCK_TICKS);
        p.displayClientMessage(Component.literal("Locking " + looked.getName().getString() + ": " + pct + "%").withStyle(ChatFormatting.GOLD), true);
        if (ticks % 10 == 0) p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.get(), SoundSource.PLAYERS, 0.8f, 0.8f + ticks / 60f);
        // a shrinking reticle only you can see
        double r = 1.4 - ticks / (double) CombatStaffs.LOCK_TICKS;
        Vec3 c = looked.getBoundingBox().getCenter();
        for (int i = 0; i < 4; i++) {
            double a = ticks * 0.2 + i * Math.PI / 2;
            sl.sendParticles(p, ParticleTypes.ELECTRIC_SPARK, true, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
        if (ticks >= CombatStaffs.LOCK_TICKS) {
            CombatStaffs.setLock(p, looked);
            AIMING.remove(p.getUUID());
            p.stopUsingItem();
            p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.get(), SoundSource.PLAYERS, 1.0f, 1.6f);
            p.displayClientMessage(Component.literal("LOCKED: " + looked.getName().getString() + "  (right-click to fire)")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (entity instanceof ServerPlayer p) AIMING.remove(p.getUUID());
    }

    /** The living thing under your crosshair, within range and not behind a wall. */
    private static LivingEntity lookedAt(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(RANGE));
        HitResult wall = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        AABB box = p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, box,
                e -> e instanceof LivingEntity le && le.isAlive() && !e.isSpectator() && e != p, end.distanceToSqr(eye));
        return hit != null && hit.getEntity() instanceof LivingEntity le ? le : null;
    }

    /** Fires the burst over a few ticks, and keeps showing you who you're locked on. Called every tick. */
    public static void tick(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        CombatStaffs.Lock lock = CombatStaffs.lock(p);
        if (lock != null && sl.getGameTime() % 5 == 0 && sl.getEntity(lock.targetId()) instanceof LivingEntity t) {
            Vec3 c = t.getBoundingBox().getCenter();
            sl.sendParticles(p, ParticleTypes.CRIT, true, c.x, t.getY() + t.getBbHeight() + 0.5, c.z, 3, 0.1, 0.05, 0.1, 0);
        }
        int[] b = BURSTS.get(p.getUUID());
        if (b == null) return;
        if (--b[2] > 0) return;
        Entity target = sl.getEntity(b[0]);
        StaffBolt m = new StaffBolt(ModEntities.SEEKER_MISSILE.get(), p, sl);
        Vec3 eye = p.getEyePosition();
        m.setPos(eye.x, eye.y - 0.2, eye.z);
        // fan them out a little so they arrive from different angles
        float spread = (b[1] - 3) * 12f;
        m.shootFromRotation(p, p.getXRot() - 10f, p.getYRot() + spread, 0f, (float) CombatStaffs.SEEKER_SPEED, 0f);
        m.setTarget(target);
        sl.addFreshEntity(m);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.7f, 1.4f);
        b[1]--;
        b[2] = 4;
        if (b[1] <= 0) BURSTS.remove(p.getUUID());
    }

    public static void forget(UUID id) {
        AIMING.remove(id);
        BURSTS.remove(id);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPYGLASS;
    }
}
