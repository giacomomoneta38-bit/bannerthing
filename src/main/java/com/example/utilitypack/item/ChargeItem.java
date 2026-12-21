package com.example.utilitypack.item;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/** Admin items: right-click does something; sneak + hold right-click for a while does something else. */
public abstract class ChargeItem extends Item {
    private final int chargeTicks;
    private final DustParticleOptions dust;

    protected ChargeItem(Properties props, int chargeTicks, float r, float g, float b) {
        super(props);
        this.chargeTicks = chargeTicks;
        this.dust = new DustParticleOptions(new Vector3f(r, g, b), 1.0f);
    }

    /** Plain right-click (server). Return false to do nothing. */
    protected abstract boolean tap(ServerPlayer p, ItemStack stack);

    /** Sneak-hold finished (server). */
    protected abstract void charged(ServerPlayer p);

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        if (!level.isClientSide() && player instanceof ServerPlayer sp && !tap(sp, stack)) {
            return InteractionResultHolder.fail(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer p)) return;
        if (!p.isShiftKeyDown()) {
            p.stopUsingItem();
            return;
        }
        int elapsed = getUseDuration(stack) - remaining;
        if (elapsed % 3 == 0) {
            double a = elapsed * 0.4;
            p.serverLevel().sendParticles(dust, p.getX() + Math.cos(a) * 0.7, p.getY() + 0.1 + (elapsed % 20) * 0.09,
                    p.getZ() + Math.sin(a) * 0.7, 1, 0, 0, 0, 0);
        }
        if (elapsed >= chargeTicks) {
            p.stopUsingItem();
            charged(p);
        }
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }
}
