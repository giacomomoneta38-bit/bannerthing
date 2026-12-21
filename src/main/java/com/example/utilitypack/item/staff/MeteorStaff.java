package com.example.utilitypack.item.staff;

import com.example.utilitypack.entity.StaffBolt;
import com.example.utilitypack.module.FunStaffs;
import com.example.utilitypack.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Meteor: right-click a spot up to 40 blocks away. A ring of fire marks it, and 1.5 s later a
 * meteor crashes down: up to 4 hearts in a 4.5-block radius and sets things alight. Plenty of time
 * to get out of the circle. 25 s cooldown.
 */
public class MeteorStaff extends StaffItem {
    private static final int FALL = 30;

    public MeteorStaff(Properties props) {
        super(props, 500, "Call a meteor onto a spot (40 blocks)", "1.5 s warning circle, then up to 4 hearts", "in 4.5 blocks, sets things on fire");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        Vec3 eye = p.getEyePosition();
        HitResult hit = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(40)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) {
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Aim at the ground within 40 blocks")
                    .withStyle(net.minecraft.ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
        ServerLevel sl = p.serverLevel();
        Vec3 target = hit.getLocation();
        Vec3 flat = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z);
        flat = flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : flat.normalize();
        Vec3 start = target.add(flat.scale(-8)).add(0, 26, 0); // comes in at an angle, from behind you
        StaffBolt m = new StaffBolt(ModEntities.METEOR.get(), p, sl);
        m.setPos(start.x, start.y, start.z);
        m.setDeltaMovement(target.subtract(start).scale(1.0 / FALL));
        sl.addFreshEntity(m);
        FunStaffs.warn(sl, target, FALL);
        sl.playSound(null, target.x, target.y, target.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.5f, 0.5f);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1f, 0.6f);
        spent(p, stack, hand);
        p.swing(hand, true);
        return InteractionResultHolder.success(stack);
    }
}
