package com.example.utilitypack.item.staff;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Blink: teleport up to 10 blocks where you look (never through walls). 3 charges, one back every 4 s. */
public class BlinkStaff extends StaffItem {
    private static final int CHARGES = 3, RECHARGE = 80;

    public BlinkStaff(Properties props) {
        super(props, 6, "Blink up to 10 blocks where you look", "3 charges, 1 recharges every 4 s");
    }

    private static int charges(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null || !t.contains("Charges") ? CHARGES : t.getInt("Charges");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        int c = charges(stack);
        if (c <= 0) {
            p.displayClientMessage(Component.literal("Blink: recharging").withStyle(ChatFormatting.DARK_GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        HitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(10)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 aim = hit.getType() == HitResult.Type.MISS ? hit.getLocation() : hit.getLocation().subtract(look.scale(0.6));
        Vec3 feet = aim.subtract(0, p.getEyeHeight(), 0);
        Vec3 dest = null;
        for (double dy : new double[]{0, 1, -1, 2}) {
            Vec3 tryPos = feet.add(0, dy, 0);
            if (level.noCollision(p, p.getBoundingBox().move(tryPos.subtract(p.position())))) {
                dest = tryPos;
                break;
            }
        }
        if (dest == null) return InteractionResultHolder.fail(stack);
        ServerLevel sl = p.serverLevel();
        Vec3 from = p.position();
        trail(sl, from.add(0, 1, 0), dest.add(0, 1, 0));
        sl.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.7f);
        p.teleportTo(dest.x, dest.y, dest.z);
        p.fallDistance = 0;
        sl.playSound(null, dest.x, dest.y, dest.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.8f);
        sl.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y + 1, dest.z, 12, 0.3, 0.5, 0.3, 0.04);
        c--;
        CompoundTag t = stack.getOrCreateTag();
        t.putInt("Charges", c);
        p.displayClientMessage(Component.literal("Blink " + "\u25C6".repeat(c) + "\u25C7".repeat(CHARGES - c)).withStyle(ChatFormatting.AQUA), true);
        spent(p, stack, hand);
        return InteractionResultHolder.success(stack);
    }

    private static void trail(ServerLevel sl, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        int n = (int) (d.length() * 3);
        for (int i = 0; i <= n; i++) {
            Vec3 q = a.add(d.scale((double) i / Math.max(1, n)));
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, q.x, q.y, q.z, 1, 0.05, 0.2, 0.05, 0);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide()) return;
        int c = charges(stack);
        if (c >= CHARGES) return;
        CompoundTag t = stack.getOrCreateTag();
        int r = t.getInt("Recharge") + 1;
        if (r >= RECHARGE) {
            r = 0;
            t.putInt("Charges", c + 1);
        }
        t.putInt("Recharge", r);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        lines.add(Component.literal("Charges: " + charges(stack) + "/" + CHARGES).withStyle(ChatFormatting.AQUA));
    }
}
