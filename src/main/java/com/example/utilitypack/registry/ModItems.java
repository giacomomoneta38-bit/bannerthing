package com.example.utilitypack.registry;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.item.FinalRideItem;
import com.example.utilitypack.item.HealingStaffItem;
import com.example.utilitypack.item.JaronaItem;
import com.example.utilitypack.item.SandevistanItem;
import com.example.utilitypack.item.SyringeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Deliberately not added to any creative tab: the implant and Jarona only come from commands. */
public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, UtilityPack.MODID);

    public static final RegistryObject<SandevistanItem> SANDEVISTAN = ITEMS.register("sandevistan",
            () -> new SandevistanItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<SyringeItem> SUSPICIOUS_SYRINGE = ITEMS.register("suspicious_syringe",
            () -> new SyringeItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
    public static final RegistryObject<JaronaItem> JARONA = ITEMS.register("jarona",
            () -> new JaronaItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    /** /give only: no recipe, no creative tab. */
    public static final RegistryObject<FinalRideItem> FINAL_RIDE = ITEMS.register("final_ride",
            () -> new FinalRideItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    /** /give only. */
    public static final RegistryObject<HealingStaffItem> HEALING_STAFF = ITEMS.register("healing_staff",
            () -> new HealingStaffItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    private ModItems() {}
}
