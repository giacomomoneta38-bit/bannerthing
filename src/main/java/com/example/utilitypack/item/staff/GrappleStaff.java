package com.example.utilitypack.item.staff;

import com.example.utilitypack.entity.StaffBolt;
import com.example.utilitypack.registry.ModEntities;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Grapple: fire a hook (30 blocks). Hit a block: get reeled in (sneak to let go). Hit a creature: yank it to you. 3 s cooldown. */
public class GrappleStaff extends StaffItem {
    public GrappleStaff(Properties props) {
        super(props, 60, "Fire a hook (30 blocks)", "Blocks: reel yourself in (sneak to let go)", "Creatures: yank them toward you");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer p) {
            StaffBolt hook = new StaffBolt(ModEntities.GRAPPLE_HOOK.get(), p, level);
            Vec3 eye = p.getEyePosition();
            hook.setPos(eye.x, eye.y - 0.2, eye.z);
            hook.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, 2.5f, 0f);
            level.addFreshEntity(hook);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1f, 1.3f);
            spent(p, stack, hand);
        }
        player.swing(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
