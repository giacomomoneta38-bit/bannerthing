package com.example.trickshot.client;

import com.example.trickshot.Net;
import com.example.trickshot.Shot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Works out the arrow's path the same way the game will fly it (plus your curve, if the server has Trickshot). */
public final class Aim {
    /** What the arrow is doing along each stretch of the path. */
    public static final int FLYING = 0, CURVING = 1, FALLING = 2, HOMING = 3;

    /** points.get(i) is reached with phases.get(i). */
    public record Path(List<Vec3> points, List<Integer> phases, Vec3 end, Entity target, net.minecraft.core.Direction face) {}

    private Aim() {}

    public static boolean serverHasMod() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getConnection() != null && Net.CHANNEL.isRemotePresent(mc.getConnection().getConnection());
    }

    /** The settings that will actually apply (everything but a normal shot needs the server to have the mod). */
    public static Shot activeShot() {
        return serverHasMod() ? Settings.shot : Shot.DEFAULT;
    }

    /** How charged the held bow is, 0..1 (-1 = not drawing a bow). */
    public static float bowPower(LocalPlayer p) {
        if (!p.isUsingItem() || !(p.getUseItem().getItem() instanceof BowItem)) return -1;
        return BowItem.getPowerForTime(p.getTicksUsingItem());
    }

    static ItemStack chargedCrossbow(LocalPlayer p) {
        for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()})
            if (s.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(s)) return s;
        return ItemStack.EMPTY;
    }

    /** The path of the shot you're lining up right now, or null. */
    public static Path current(float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return null;
        float xRot = p.getViewXRot(partial), yRot = p.getViewYRot(partial);
        Vec3 start = new Vec3(Mth.lerp(partial, p.xo, p.getX()), Mth.lerp(partial, p.yo, p.getY()) + p.getEyeHeight() - 0.1, Mth.lerp(partial, p.zo, p.getZ()));
        Vec3 v;
        float power = bowPower(p);
        if (power >= 0.1f) {
            float r = Mth.DEG_TO_RAD;
            Vec3 dir = new Vec3(-Mth.sin(yRot * r) * Mth.cos(xRot * r), -Mth.sin(xRot * r), Mth.cos(yRot * r) * Mth.cos(xRot * r));
            v = dir.scale(power * 3.0);
            Vec3 move = p.getDeltaMovement();
            v = v.add(move.x, p.onGround() ? 0 : move.y, move.z);
        } else {
            ItemStack cb = chargedCrossbow(p);
            if (cb.isEmpty()) return null;
            float speed = CrossbowItem.containsChargedProjectile(cb, Items.FIREWORK_ROCKET) ? 1.6f : 3.15f;
            if (speed < 3f) return null; // fireworks fly their own way
            v = p.getViewVector(partial).scale(speed);
        }
        Shot shot = activeShot();
        if (shot.power() != 100) v = v.scale(shot.power() / 100.0);
        LivingEntity target = shot.homing() ? Shot.homingTarget(p, p.getEyePosition(partial), p.getViewVector(partial)) : null;
        return simulate(p, start, v, shot, target);
    }

    private static Path simulate(LocalPlayer p, Vec3 pos, Vec3 v, Shot shot, LivingEntity target) {
        List<Vec3> pts = new ArrayList<>();
        List<Integer> ph = new ArrayList<>();
        pts.add(pos);
        ph.add(FLYING);
        Shot.Flight flight = shot.plain() ? null : new Shot.Flight(shot, v);
        int phase = target != null ? HOMING : FLYING;
        boolean noGravity = target != null;
        for (int age = 0; age < 300; age++) {
            Vec3 next = pos.add(v);
            BlockHitResult block = p.level().clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 stop = block.getType() != HitResult.Type.MISS ? block.getLocation() : next;
            EntityHitResult ent = ProjectileUtil.getEntityHitResult(p.level(), p, pos, stop, new AABB(pos, stop).inflate(1.0),
                    e -> e != p && !e.isSpectator() && e.isPickable() && e instanceof LivingEntity, 0.3f);
            if (ent != null) {
                pts.add(ent.getLocation());
                ph.add(phase);
                return new Path(pts, ph, ent.getLocation(), ent.getEntity(), null);
            }
            if (block.getType() != HitResult.Type.MISS) {
                pts.add(block.getLocation());
                ph.add(phase);
                return new Path(pts, ph, block.getLocation(), null, block.getDirection());
            }
            Vec3 moved = next.subtract(pos);
            pos = next;
            pts.add(pos);
            ph.add(phase);
            boolean water = p.level().getFluidState(net.minecraft.core.BlockPos.containing(pos)).is(net.minecraft.tags.FluidTags.WATER);
            v = v.scale(water ? 0.6 : 0.99);
            if (!noGravity) v = v.add(0, -0.05, 0);
            if (flight != null && !water) {
                Vec3 aim = target != null && target.isAlive() ? target.getBoundingBox().getCenter() : null;
                v = flight.step(v, moved, pos, aim);
                if (aim != null) phase = HOMING;
                else if (flight.dropped) phase = FALLING;
                else if (shot.curve() != Shot.Curve.NONE && shot.strength() > 0 && flight.travelled >= shot.start()) phase = CURVING;
                else phase = FLYING;
            } else if (water) flight = null;
            if (pos.y < p.level().getMinBuildHeight() - 16) break;
        }
        return new Path(pts, ph, null, null, null);
    }
}
