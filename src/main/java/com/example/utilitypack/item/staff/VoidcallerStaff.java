package com.example.utilitypack.item.staff;

import com.example.utilitypack.entity.StaffBolt;
import com.example.utilitypack.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Voidcaller: instant Void Bolt, 12 blocks, 3 hearts (magic, so armor doesn't change it), 12 s cooldown. */
public class VoidcallerStaff extends StaffItem {
    public VoidcallerStaff(Properties props) {
        super(props, 240, "Fires a fast Void Bolt (12 blocks)", "3 hearts on hit. Walls stop it; it can be dodged.");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer p) {
            StaffBolt bolt = new StaffBolt(ModEntities.VOID_BOLT.get(), p, level);
            Vec3 eye = p.getEyePosition();
            bolt.setPos(eye.x, eye.y - 0.15, eye.z);
            bolt.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, 1.5f, 0f);
            level.addFreshEntity(bolt);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.PLAYERS, 1.0f, 0.6f);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.5f, 1.8f);
            p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, eye.x, eye.y, eye.z, 12, 0.2, 0.2, 0.2, 0.05);
            spent(p, stack, hand);
        }
        player.swing(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
