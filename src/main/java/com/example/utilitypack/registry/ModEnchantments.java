package com.example.utilitypack.registry;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.module.AutoSmelt;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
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

    private ModEnchantments() {}

    /** Swords only. Parry I/II/III = 0.25 / 0.35 / 0.45 s window. */
    public static class ParryEnchantment extends Enchantment {
        public ParryEnchantment() {
            super(Rarity.RARE, EnchantmentCategory.WEAPON, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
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
