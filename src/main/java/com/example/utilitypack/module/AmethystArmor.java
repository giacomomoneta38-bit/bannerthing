package com.example.utilitypack.module;

import com.example.utilitypack.registry.ModItems;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

/**
 * Amethyst Armor set bonus, Sonic Shockwave: land a fall that would hurt you while sneaking, and
 * the impact bursts out as a sonic boom. It scales with the fall: from half a heart over 3 blocks
 * (a short fall) up to 8 hearts over 16 blocks (a 23+ block fall). The armor takes half of the
 * impact, so you take half the fall damage.
 */
public class AmethystArmor {
    private static final DustParticleOptions PINK = new DustParticleOptions(new Vector3f(0.9f, 0.55f, 1f), 1.3f);

    public static boolean fullSet(Player p) {
        return p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.AMETHYST_HELMET.get())
                && p.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.AMETHYST_CHESTPLATE.get())
                && p.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.AMETHYST_LEGGINGS.get())
                && p.getItemBySlot(EquipmentSlot.FEET).is(ModItems.AMETHYST_BOOTS.get());
    }

    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !fullSet(p)) return;
        float dist = event.getDistance();
        if (dist <= 3.0f) return; // wouldn't have hurt
        float t = Mth.clamp((dist - 4f) / 19f, 0f, 1f);
        float damage = Mth.lerp(t, 1f, 16f);  // half a heart .. 8 hearts
        double range = Mth.lerp(t, 3.0, 16.0);
        shockwave(p, damage, range, t);
        event.setDamageMultiplier(event.getDamageMultiplier() * 0.5f);
    }

    private static void shockwave(ServerPlayer p, float damage, double range, float power) {
        ServerLevel l = p.serverLevel();
        Vec3 c = p.position();
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range, 3, range),
                x -> CombatStaffs.hostileTo(x, p) && x.distanceToSqr(p) <= range * range)) {
            double falloff = 1.0 - 0.5 * Math.sqrt(e.distanceToSqr(p)) / range; // full at the centre, half at the edge
            if (e.hurt(l.damageSources().sonicBoom(p), (float) (damage * falloff))) {
                Vec3 d = e.position().subtract(c);
                Vec3 dir = new Vec3(d.x, 0, d.z).lengthSqr() < 1e-4 ? p.getLookAngle() : new Vec3(d.x, 0, d.z).normalize();
                e.knockback(0.6 + power * 1.4, -dir.x, -dir.z);
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.2 + power * 0.4, 0));
                e.hurtMarked = true;
            }
        }
        // rings of crystal dust and sonic booms racing outward
        for (double r = 1; r <= range; r += 1.0) {
            int n = (int) (r * 6);
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n;
                l.sendParticles(PINK, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0, 0.05, 0, 0);
            }
        }
        int booms = 1 + (int) (power * 6);
        for (int i = 0; i < booms; i++) {
            double a = i * Math.PI * 2 / booms, r = range * 0.45;
            l.sendParticles(ParticleTypes.SONIC_BOOM, c.x + (i == 0 ? 0 : Math.cos(a) * r), c.y + 0.6, c.z + (i == 0 ? 0 : Math.sin(a) * r), 1, 0, 0, 0, 0);
        }
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), c.x, c.y + 0.1, c.z,
                20 + (int) (power * 60), range * 0.3, 0.1, range * 0.3, 0.2);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.6f + power, 1.6f - power * 0.6f);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.5f, 0.7f);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 0.6f);
    }
}
