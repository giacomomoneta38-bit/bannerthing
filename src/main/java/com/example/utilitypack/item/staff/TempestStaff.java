package com.example.utilitypack.item.staff;

import com.example.utilitypack.module.CombatStaffs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Tempest: chain lightning. Hits the first target in your line of fire (16 blocks), then jumps to up
 * to 2 more hostiles within 6 blocks of the last: 2.5, 2 and 1.5 hearts. Misses cost nothing. 14 s cooldown.
 */
public class TempestStaff extends StaffItem {
    private static final double RANGE = 16, JUMP = 6;
    private static final float[] DAMAGE = {5f, 4f, 3f};

    public TempestStaff(Properties props) {
        super(props, 280, "Chain lightning: 16 blocks, jumps twice (6 blocks)", "2.5 / 2 / 1.5 hearts. A miss costs nothing.");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        ServerLevel sl = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(RANGE));
        HitResult wall = sl.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        AABB box = p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, box,
                e -> e instanceof LivingEntity le && le.isAlive() && !e.isSpectator() && e != p, end.distanceToSqr(eye));

        Vec3 from = eye.add(p.getLookAngle().scale(0.6)).add(0, -0.25, 0);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity first)) {
            arc(sl, from, end, p.getRandom()); // a fizzle: shows where it went, no cooldown
            sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 1.8f);
            return InteractionResultHolder.fail(stack);
        }

        List<LivingEntity> chain = new ArrayList<>();
        chain.add(first);
        while (chain.size() < DAMAGE.length) {
            LivingEntity last = chain.get(chain.size() - 1);
            LivingEntity next = null;
            double best = JUMP * JUMP;
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, last.getBoundingBox().inflate(JUMP),
                    x -> CombatStaffs.hostileTo(x, p) && !chain.contains(x))) {
                double d = e.distanceToSqr(last);
                if (d < best && last.hasLineOfSight(e)) {
                    best = d;
                    next = e;
                }
            }
            if (next == null) break;
            chain.add(next);
        }

        Vec3 a = from;
        for (int i = 0; i < chain.size(); i++) {
            LivingEntity e = chain.get(i);
            Vec3 b = e.getBoundingBox().getCenter();
            arc(sl, a, b, p.getRandom());
            e.hurt(CombatStaffs.magic(sl, p, p), DAMAGE[i]);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, b.x, b.y, b.z, 14, 0.3, 0.4, 0.3, 0.3);
            sl.sendParticles(ParticleTypes.FLASH, b.x, b.y, b.z, 1, 0, 0, 0, 0);
            a = b;
        }
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.9f, 1.6f);
        sl.playSound(null, first.getX(), first.getY(), first.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.7f, 1.5f);
        spent(p, stack, hand);
        p.swing(hand, true);
        return InteractionResultHolder.success(stack);
    }

    /** A jagged bolt from a to b. */
    private static void arc(ServerLevel sl, Vec3 a, Vec3 b, RandomSource r) {
        Vec3 d = b.subtract(a);
        int steps = Math.max(4, (int) (d.length() * 4));
        Vec3 prev = a;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double jitter = i == steps ? 0 : 0.35 * Math.sin(t * Math.PI);
            Vec3 p = a.add(d.scale(t)).add((r.nextDouble() - 0.5) * jitter, (r.nextDouble() - 0.5) * jitter, (r.nextDouble() - 0.5) * jitter);
            for (int k = 0; k < 3; k++) {
                Vec3 q = prev.add(p.subtract(prev).scale(k / 3.0));
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
            prev = p;
        }
    }
}
