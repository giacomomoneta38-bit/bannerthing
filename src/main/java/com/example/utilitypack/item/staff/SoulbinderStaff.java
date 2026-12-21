package com.example.utilitypack.item.staff;

import com.example.utilitypack.module.CombatStaffs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Soulbinder: hold right-click for 1.25 s, then a soul shockwave hits hostile targets within 12
 * blocks: 4 hearts, Slowness I for 2 s, knockback. Let go early to cancel (no cooldown). 40 s cooldown.
 */
public class SoulbinderStaff extends StaffItem {
    private static final int CHARGE = 25;
    private static final double RADIUS = 12;

    public SoulbinderStaff(Properties props) {
        super(props, 800, "Hold 1.25 s: soul shockwave (12 blocks)", "4 hearts + Slowness I + knockback to hostiles");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        if (!level.isClientSide()) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.2f, 0.7f);
        }
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel sl) || !(entity instanceof ServerPlayer p)) return;
        int t = getUseDuration(stack) - remaining;
        // souls gather in a tightening ring while charging
        double r = 2.2 - 1.6 * t / CHARGE;
        for (int i = 0; i < 3; i++) {
            double a = t * 0.5 + i * Math.PI * 2 / 3;
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX() + Math.cos(a) * r, p.getY() + 0.2 + t * 0.05, p.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
        if (t % 6 == 0) sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 0.6f, 0.8f + t * 0.03f);
        if (t >= CHARGE) {
            p.stopUsingItem();
            release(sl, p, stack);
        }
    }

    private void release(ServerLevel sl, ServerPlayer p, ItemStack stack) {
        Vec3 c = p.position();
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(RADIUS),
                x -> CombatStaffs.hostileTo(x, p) && x.distanceToSqr(p) <= RADIUS * RADIUS)) {
            if (e.hurt(CombatStaffs.magic(sl, p, p), 8f)) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
                Vec3 d = e.position().subtract(c);
                Vec3 dir = new Vec3(d.x, 0, d.z).lengthSqr() < 1e-4 ? p.getLookAngle() : new Vec3(d.x, 0, d.z).normalize();
                e.knockback(1.1, -dir.x, -dir.z);
                e.hurtMarked = true;
                sl.sendParticles(ParticleTypes.SCULK_SOUL, e.getX(), e.getY(1.0), e.getZ(), 4, 0.3, 0.3, 0.3, 0.02);
            }
        }
        // the visible wave: rings racing outward
        for (double r = 1; r <= RADIUS; r += 1.0) {
            int n = (int) (r * 7);
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n;
                sl.sendParticles(r % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SOUL,
                        c.x + Math.cos(a) * r, c.y + 0.25, c.z + Math.sin(a) * r, 1, 0, 0.05, 0, 0.01);
            }
        }
        sl.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y + 1, c.z, 1, 0, 0, 0, 0);
        sl.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.0f, 1.4f);
        sl.playSound(null, c.x, c.y, c.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), SoundSource.PLAYERS, 1.0f, 0.8f);
        spent(p, stack, p.getUsedItemHand());
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }
}
