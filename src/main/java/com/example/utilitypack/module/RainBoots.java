package com.example.utilitypack.module;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.registry.ModItems;
import com.example.utilitypack.registry.ModSounds;
import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Rain Boots (think Catch the Rainbow): while it's raining on you, tap jump in mid-air to hop off a
 * raindrop. No fall damage in the rain. Very rare chest loot.
 */
public class RainBoots {
    public static final int HOP_COOLDOWN = 8; // keeps the server's anti-fly check happy (you always fall a little)
    private static final Map<UUID, Long> LAST = new HashMap<>();

    public static boolean wearing(LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.FEET).is(ModItems.RAIN_BOOTS.get());
    }

    public static boolean inRain(LivingEntity e) {
        return e.level().isRainingAt(e.blockPosition()) || e.level().isRainingAt(e.blockPosition().above());
    }

    /** From the client after it hopped. */
    public static void step(ServerPlayer p) {
        if (!wearing(p) || !inRain(p) || p.onGround()) return;
        long now = p.level().getGameTime();
        Long last = LAST.get(p.getUUID());
        if (last != null && now - last < HOP_COOLDOWN - 2) return;
        LAST.put(p.getUUID(), now);
        p.fallDistance = 0;
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.WATER_STEP.get(), SoundSource.PLAYERS, 0.9f,
                0.9f + p.getRandom().nextFloat() * 0.25f);
        p.serverLevel().sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY(), p.getZ(), 12, 0.25, 0.02, 0.25, 0.1);
        p.serverLevel().sendParticles(ParticleTypes.FALLING_WATER, p.getX(), p.getY() - 0.1, p.getZ(), 4, 0.2, 0.0, 0.2, 0.0);
    }

    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player p && wearing(p) && inRain(p)) event.setDamageMultiplier(0f);
    }

    /** Adds the boots to chest loot, rarely. data/utilitypack/loot_modifiers/rain_boots.json sets the chance. */
    public static class Loot extends LootModifier {
        public static final Supplier<Codec<Loot>> CODEC = Suppliers.memoize(() -> RecordCodecBuilder.create(inst ->
                codecStart(inst).and(Codec.FLOAT.fieldOf("chance").forGetter(m -> m.chance)).apply(inst, Loot::new)));

        private final float chance;

        public Loot(LootItemCondition[] conditions, float chance) {
            super(conditions);
            this.chance = chance;
        }

        @NotNull
        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            ResourceLocation table = context.getQueriedLootTableId();
            if (table != null && table.getPath().startsWith("chests/") && context.getRandom().nextFloat() < chance) {
                loot.add(new ItemStack(ModItems.RAIN_BOOTS.get()));
            }
            return loot;
        }

        @Override
        public Codec<? extends IGlobalLootModifier> codec() {
            return CODEC.get();
        }
    }

    static {
        AutoSmelt.LOOT.register("rain_boots", Loot.CODEC);
    }

    /** Touch the class early so the loot codec is registered before the registry fires. */
    public static void init() {
        UtilityPack.LOGGER.debug("Rain Boots loot registered");
    }
}
