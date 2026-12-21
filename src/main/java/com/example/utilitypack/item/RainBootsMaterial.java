package com.example.utilitypack.item;

import com.example.utilitypack.UtilityPack;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/** Rubber rain boots: about as tough as leather. Texture: textures/models/armor/rain_boots_layer_1.png */
public final class RainBootsMaterial implements ArmorMaterial {
    public static final RainBootsMaterial INSTANCE = new RainBootsMaterial();

    private RainBootsMaterial() {}

    @Override public int getDurabilityForType(ArmorItem.Type type) { return 260; }
    @Override public int getDefenseForType(ArmorItem.Type type) { return 1; }
    @Override public int getEnchantmentValue() { return 15; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(Items.SLIME_BALL); }
    @Override public String getName() { return UtilityPack.MODID + ":rain_boots"; }
    @Override public float getToughness() { return 0f; }
    @Override public float getKnockbackResistance() { return 0f; }
}
