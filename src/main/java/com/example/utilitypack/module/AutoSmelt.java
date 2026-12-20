package com.example.utilitypack.module;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.UtilityPack;
import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Auto Smelt: a normal enchantment (enchanting table, books, loot, villagers, anvil) for pickaxes,
 * axes, shovels and hoes. Ore drops come out already smelted, with furnace XP.
 *
 * Only the enchantment id is stored on items, so vanilla clients are fine; the name shows
 * properly when they use the resource pack.
 */
public final class AutoSmelt {
    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, UtilityPack.MODID);

    public static final RegistryObject<Enchantment> AUTO_SMELT =
            ENCHANTMENTS.register("auto_smelt", AutoSmeltEnchantment::new);

    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, UtilityPack.MODID);

    static {
        LOOT.register("auto_smelt", SmeltModifier.CODEC);
    }

    private AutoSmelt() {}

    public static class AutoSmeltEnchantment extends Enchantment {
        public AutoSmeltEnchantment() {
            super(Rarity.RARE, EnchantmentCategory.DIGGER, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
        }

        @Override
        public int getMinCost(int level) {
            return 15 + (level - 1) * 9;
        }

        @Override
        public int getMaxCost(int level) {
            return getMinCost(level) + 50;
        }

        @Override
        public int getMaxLevel() {
            return 1;
        }

        /** Silk Touch keeps the ore block itself, so the two don't mix (like Fortune and Silk Touch). */
        @Override
        protected boolean checkCompatibility(Enchantment other) {
            return super.checkCompatibility(other) && other != Enchantments.SILK_TOUCH;
        }
    }

    public static class SmeltModifier extends LootModifier {
        public static final Supplier<Codec<SmeltModifier>> CODEC = Suppliers.memoize(() ->
                RecordCodecBuilder.create(inst -> codecStart(inst).apply(inst, SmeltModifier::new)));

        public SmeltModifier(LootItemCondition[] conditions) {
            super(conditions);
        }

        @NotNull
        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            if (!UtilityConfig.autoSmeltEnabled()) return loot;
            ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
            BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
            if (tool == null || state == null) return loot;
            if (EnchantmentHelper.getTagEnchantmentLevel(AUTO_SMELT.get(), tool) <= 0) return loot;

            ServerLevel level = context.getLevel();
            RecipeManager recipes = level.getRecipeManager();
            boolean everything = UtilityConfig.smeltEverything();
            boolean fromOre = state.is(Tags.Blocks.ORES);

            ObjectArrayList<ItemStack> out = new ObjectArrayList<>();
            double xp = 0;
            boolean smeltedAny = false;
            for (ItemStack stack : loot) {
                if (stack.isEmpty()) continue;
                boolean eligible = everything || fromOre || stack.is(Tags.Items.RAW_MATERIALS);
                Optional<SmeltingRecipe> recipe = eligible
                        ? recipes.getRecipeFor(RecipeType.SMELTING, new SimpleContainer(stack), level)
                        : Optional.empty();
                if (recipe.isEmpty()) {
                    out.add(stack);
                    continue;
                }
                ItemStack result = recipe.get().getResultItem(level.registryAccess());
                if (result.isEmpty()) {
                    out.add(stack);
                    continue;
                }
                int total = result.getCount() * stack.getCount();
                int max = result.getMaxStackSize();
                while (total > 0) {
                    ItemStack part = result.copy();
                    part.setCount(Math.min(max, total));
                    total -= part.getCount();
                    out.add(part);
                }
                xp += recipe.get().getExperience() * stack.getCount();
                smeltedAny = true;
            }

            Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
            if (smeltedAny && origin != null) {
                level.sendParticles(ParticleTypes.FLAME, origin.x, origin.y, origin.z, 4, 0.25, 0.25, 0.25, 0.01);
                int whole = (int) xp;
                if (level.random.nextDouble() < xp - whole) whole++;
                if (whole > 0) ExperienceOrb.award(level, origin, whole);
            }
            return out;
        }

        @Override
        public Codec<? extends IGlobalLootModifier> codec() {
            return CODEC.get();
        }
    }
}
