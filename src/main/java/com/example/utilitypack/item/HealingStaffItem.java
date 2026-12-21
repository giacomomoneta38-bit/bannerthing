package com.example.utilitypack.item;

import com.example.utilitypack.module.Scarf;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Right-click a player within 10 blocks to heal them for 25 % of their max health + 3 hearts. */
public class HealingStaffItem extends Item {
    private static final double RANGE = 10.0;

    private final float fraction;
    private final float bonus;
    private final int cooldown;

    /** Heals fraction * max health + bonus HP. The cooldown is only spent on a heal that lands. */
    public HealingStaffItem(Properties props, float fraction, float bonus, int cooldownTicks) {
        super(props);
        this.fraction = fraction;
        this.bonus = bonus;
        this.cooldown = cooldownTicks;
    }

    private float heal(float max) {
        return max * fraction + bonus;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer user)) {
            return InteractionResultHolder.success(stack);
        }
        ServerPlayer target = aim(user);
        if (target == null) return InteractionResultHolder.fail(stack);

        float give = heal(target.getMaxHealth()) * (Scarf.holding(user) ? Scarf.HEAL_BONUS : 1f);
        float amount = Math.min(give, target.getMaxHealth() - target.getHealth());
        target.heal(give);
        ServerLevel sl = user.serverLevel();
        sl.playSound(null, target, ModSounds.HEAL.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getY(1.0), target.getZ(), 14, 0.45, 0.6, 0.45, 0.1);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, target.getX(), target.getY(1.6), target.getZ(), 6, 0.3, 0.2, 0.3, 0.05);
        Net.toTrackingAndSelf(target, new Net.HealFx(target.getId(), Math.max(0.0f, amount)));
        user.getCooldowns().addCooldown(this, cooldown);
        return InteractionResultHolder.success(stack);
    }

    /** The player you're pointing at (within 10 blocks, not behind a wall). */
    @Nullable
    private static ServerPlayer aim(ServerPlayer user) {
        Vec3 eye = user.getEyePosition();
        Vec3 end = eye.add(user.getLookAngle().scale(RANGE));
        HitResult wall = user.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, user));
        double maxDist = wall.getType() == HitResult.Type.MISS ? RANGE : wall.getLocation().distanceTo(eye);
        ServerPlayer best = null;
        double bestDist = Double.MAX_VALUE;
        for (ServerPlayer p : user.serverLevel().players()) {
            if (p == user || p.isSpectator() || !p.isAlive() || p.distanceToSqr(user) > (RANGE + 2) * (RANGE + 2)) continue;
            AABB box = p.getBoundingBox().inflate(0.35);
            Optional<Vec3> hit = box.clip(eye, end);
            if (hit.isEmpty()) continue;
            double d = hit.get().distanceTo(eye);
            if (d <= maxDist && d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("Right-click a player (10 blocks) to heal them").withStyle(ChatFormatting.GREEN));
        String hearts = bonus % 2 == 0 ? String.valueOf((int) (bonus / 2)) : String.valueOf(bonus / 2);
        lines.add(Component.literal("Heals " + Math.round(fraction * 100) + "% max health + " + hearts + " hearts")
                .withStyle(ChatFormatting.DARK_GREEN));
        lines.add(Component.literal("Cooldown " + cooldown / 20 + " s").withStyle(ChatFormatting.DARK_GRAY));
    }
}
