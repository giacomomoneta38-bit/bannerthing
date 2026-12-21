package com.example.utilitypack.item.staff;

import com.example.utilitypack.module.FunStaffs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Graviton: right-click a creature or player within 12 blocks to lift it and carry it in front of
 * you (up to 4 s; aim to move it). Right-click again to hurl it; slamming into a wall or the ground
 * hurts (1-4 hearts by speed). Bosses are too heavy. 15 s cooldown after a throw.
 */
public class GravitonStaff extends StaffItem {
    public GravitonStaff(Properties props) {
        super(props, 300, "Right-click a target (12 blocks): lift it and carry it",
                "Right-click again: hurl it. Wall slam 3 hearts, ground 2", "Holds for up to 4 s. Bosses are too heavy");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        if (FunStaffs.holding(p)) {
            FunStaffs.hurl(p);
            spent(p, stack, hand);
            p.swing(hand, true);
            return InteractionResultHolder.success(stack);
        }
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(12));
        HitResult wall = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        AABB box = p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, box, e -> e instanceof LivingEntity le && le.isAlive()
                && !(e instanceof EnderDragon) && !(e instanceof WitherBoss) && !(e instanceof com.example.utilitypack.entity.FirstSovereign) && !e.isSpectator()
                && !(e instanceof Player pl && pl.isCreative()), end.distanceToSqr(eye));
        if (hit == null) return InteractionResultHolder.fail(stack);
        FunStaffs.grab(p, (LivingEntity) hit.getEntity());
        p.swing(hand, true);
        return InteractionResultHolder.success(stack);
    }
}
