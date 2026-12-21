package com.example.utilitypack.registry;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.module.AutoSmelt;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEnchantments {
    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, UtilityPack.MODID);

    public static final RegistryObject<Enchantment> AUTO_SMELT =
            ENCHANTMENTS.register("auto_smelt", AutoSmelt.AutoSmeltEnchantment::new);

    public static final RegistryObject<Enchantment> PARRY =
            ENCHANTMENTS.register("parry", ParryEnchantment::new);

    /** Own category so no creative tab lists Parry books (tabs only list categories they know). */
    public static final EnchantmentCategory PARRY_SWORDS = EnchantmentCategory.create("UTILITYPACK_PARRY_SWORDS", i -> i instanceof SwordItem);

    /** Boots: jump again in mid-air. */
    public static final RegistryObject<Enchantment> DOUBLE_JUMP =
            ENCHANTMENTS.register("double_jump", DoubleJumpEnchantment::new);

    private ModEnchantments() {}

    public static class DoubleJumpEnchantment extends Enchantment {
        public DoubleJumpEnchantment() {
            super(Rarity.RARE, EnchantmentCategory.ARMOR_FEET, new EquipmentSlot[]{EquipmentSlot.FEET});
        }

        @Override
        public int getMinCost(int level) {
            return 20;
        }

        @Override
        public int getMaxCost(int level) {
            return 50;
        }
    }

    /**
     * Swords only. Parry I/II/III = 0.25 / 0.35 / 0.45 s window.
     * Can't be found anywhere: not from enchanting tables, loot, villagers or the creative menu. /enchant only.
     */
    public static class ParryEnchantment extends Enchantment {
        public ParryEnchantment() {
            super(Rarity.VERY_RARE, PARRY_SWORDS, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
        }

        @Override
        public boolean isTreasureOnly() {
            return true;
        }

        @Override
        public boolean isDiscoverable() {
            return false;
        }

        @Override
        public boolean isTradeable() {
            return false;
        }

        @Override
        public boolean isAllowedOnBooks() {
            return false;
        }

        @Override
        public int getMinCost(int level) {
            return 10 + (level - 1) * 10;
        }

        @Override
        public int getMaxCost(int level) {
            return getMinCost(level) + 30;
        }

        @Override
        public int getMaxLevel() {
            return 3;
        }

        /** Window length in ticks: 5 / 7 / 9 = 0.25 / 0.35 / 0.45 s. */
        public static int windowTicks(int level) {
            return level <= 0 ? 0 : 3 + 2 * Math.min(level, 3);
        }
    }
}
