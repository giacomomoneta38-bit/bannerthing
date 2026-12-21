package com.example.utilitypack.item;

import com.example.utilitypack.UtilityPack;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.function.Supplier;

/**
 * Armor materials. Amethyst sits between iron (15 armor, 15x durability) and diamond (20 armor,
 * 2 toughness, 33x): 17 armor, 1 toughness, 25x durability.
 */
public enum ModArmorMaterial implements ArmorMaterial {
    AMETHYST("amethyst", 25, new int[]{2, 6, 7, 2}, 18, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 0f,
            () -> Ingredient.of(Items.AMETHYST_SHARD)),
    XRAY_GOGGLES("xray_goggles", 0, new int[]{1, 1, 1, 1}, 10, SoundEvents.ARMOR_EQUIP_IRON, 0f, 0f,
            () -> Ingredient.of(Items.IRON_INGOT)),
    DAWNGUARD("dawnguard", 40, new int[]{3, 6, 8, 3}, 20, SoundEvents.ARMOR_EQUIP_GOLD, 3.0f, 0.1f, () -> Ingredient.of(Items.GOLD_BLOCK)),
    DUSKBORNE("duskborne", 40, new int[]{3, 6, 8, 3}, 20, SoundEvents.ARMOR_EQUIP_NETHERITE, 3.0f, 0.1f, () -> Ingredient.of(Items.NETHERITE_INGOT)),
    GREEN_HAT("green_hat", 15, new int[]{1, 3, 4, 2}, 25, SoundEvents.ARMOR_EQUIP_LEATHER, 0f, 0f, () -> Ingredient.of(Items.LIME_WOOL)),
    ROCKET("rocket", 20, new int[]{2, 5, 6, 2}, 0, SoundEvents.ARMOR_EQUIP_IRON, 0.5f, 0f, () -> Ingredient.of(Items.IRON_INGOT)),
    CROWN("crown", 0, new int[]{0, 0, 0, 0}, 0, SoundEvents.ARMOR_EQUIP_GOLD, 0f, 0f, () -> Ingredient.EMPTY);

    // durability per piece (boots, legs, chest, helmet) like vanilla
    private static final int[] BASE = {13, 15, 16, 11};

    private final String name;
    private final int multiplier;
    private final int[] defense; // boots, leggings, chestplate, helmet
    private final int enchant;
    private final SoundEvent sound;
    private final float toughness, knockback;
    private final Supplier<Ingredient> repair;

    ModArmorMaterial(String name, int multiplier, int[] defense, int enchant, SoundEvent sound, float toughness,
                     float knockback, Supplier<Ingredient> repair) {
        this.name = name;
        this.multiplier = multiplier;
        this.defense = defense;
        this.enchant = enchant;
        this.sound = sound;
        this.toughness = toughness;
        this.knockback = knockback;
        this.repair = repair;
    }

    private static int index(ArmorItem.Type type) {
        return switch (type) {
            case BOOTS -> 0;
            case LEGGINGS -> 1;
            case CHESTPLATE -> 2;
            case HELMET -> 3;
        };
    }

    @Override public int getDurabilityForType(ArmorItem.Type type) {
        return this == XRAY_GOGGLES ? 500 : BASE[index(type)] * multiplier;
    }
    @Override public int getDefenseForType(ArmorItem.Type type) { return defense[index(type)]; }
    @Override public int getEnchantmentValue() { return enchant; }
    @Override public SoundEvent getEquipSound() { return sound; }
    @Override public Ingredient getRepairIngredient() { return repair.get(); }
    @Override public String getName() { return UtilityPack.MODID + ":" + name; }
    @Override public float getToughness() { return toughness; }
    @Override public float getKnockbackResistance() { return knockback; }
}
