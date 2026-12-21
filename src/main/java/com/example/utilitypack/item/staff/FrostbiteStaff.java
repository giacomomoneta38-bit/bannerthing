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

/** Frostbite: three ice shards in a fan, 1.5 hearts + Slowness II (3 s) each. 8 s cooldown. */
public class FrostbiteStaff extends StaffItem {
    public FrostbiteStaff(Properties props) {
        super(props, 160, "Fires 3 ice shards in a fan (about 20 blocks)", "1.5 hearts + Slowness II (3 s) each");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer p) {
            Vec3 eye = p.getEyePosition();
            for (int i = -1; i <= 1; i++) {
                StaffBolt s = new StaffBolt(ModEntities.FROST_SHARD.get(), p, level);
                s.setPos(eye.x, eye.y - 0.15, eye.z);
                s.shootFromRotation(p, p.getXRot(), p.getYRot() + i * 9f, 0f, 1.6f, 0.5f);
                level.addFreshEntity(s);
            }
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.8f, 1.5f);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8f, 1.3f);
            spent(p, stack, hand);
        }
        player.swing(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
