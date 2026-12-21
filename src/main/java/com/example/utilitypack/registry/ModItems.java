package com.example.utilitypack.registry;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.item.BullyItem;
import com.example.utilitypack.item.FinalRideItem;
import com.example.utilitypack.item.GeniusItem;
import com.example.utilitypack.item.RainBootsMaterial;
import com.example.utilitypack.item.RedScarfItem;
import com.example.utilitypack.item.SalesmanItem;
import net.minecraft.world.item.ArmorItem;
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

    public static final RegistryObject<com.example.utilitypack.item.NoelleItem> NOELLE = ITEMS.register("noelle",
            () -> new com.example.utilitypack.item.NoelleItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<com.example.utilitypack.item.LancerBikeItem> LANCER_BIKE = ITEMS.register("lancer_bike",
            () -> new com.example.utilitypack.item.LancerBikeItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<com.example.utilitypack.item.RocketBootsItem> ROCKET_BOOTS = ITEMS.register("rocket_boots",
            () -> new com.example.utilitypack.item.RocketBootsItem(new Item.Properties().rarity(Rarity.RARE)));

    public static final RegistryObject<com.example.utilitypack.item.WebShooterItem> RIGHT_HAND = ITEMS.register("right_hand",
            () -> new com.example.utilitypack.item.WebShooterItem(false, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<com.example.utilitypack.item.WebShooterItem> DUAL_HAND = ITEMS.register("dual_hand",
            () -> new com.example.utilitypack.item.WebShooterItem(true, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final RegistryObject<net.minecraft.world.item.BlockItem> GRAVITY_DISRUPTER = ITEMS.register("gravity_disrupter",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.GRAVITY_DISRUPTER.get(), new Item.Properties().rarity(Rarity.EPIC)));

    /** /give only: no recipe, no creative tab. */
    public static final RegistryObject<FinalRideItem> FINAL_RIDE = ITEMS.register("final_ride",
            () -> new FinalRideItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    /** Healing Staff tiers: crafted, then upgraded. Heal = % of max health + bonus HP; cooldown in ticks. */
    public static final RegistryObject<HealingStaffItem> HEALING_STAFF = ITEMS.register("healing_staff",
            () -> new HealingStaffItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON), 0.25f, 6f, 200));
    public static final RegistryObject<HealingStaffItem> HEALING_STAFF_2 = ITEMS.register("healing_staff_2",
            () -> new HealingStaffItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE), 0.35f, 4f, 300));
    public static final RegistryObject<HealingStaffItem> HEALING_STAFF_3 = ITEMS.register("healing_staff_3",
            () -> new HealingStaffItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant(), 0.50f, 6f, 400));

    /** Very rare chest loot. Hop on the raindrops. */
    public static final RegistryObject<ArmorItem> RAIN_BOOTS = ITEMS.register("rain_boots",
            () -> new ArmorItem(RainBootsMaterial.INSTANCE, ArmorItem.Type.BOOTS, new Item.Properties().rarity(Rarity.RARE)));

    /** Ralsei's scarf. Crafted. */
    public static final RegistryObject<RedScarfItem> RED_SCARF = ITEMS.register("red_scarf",
            () -> new RedScarfItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    /** Creative / commands only. */
    public static final RegistryObject<net.minecraft.world.item.BlockItem> AMBIENCE_BLOCK = ITEMS.register("ambience_block",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.AMBIENCE.get(), new Item.Properties().rarity(Rarity.EPIC)));

    /** Music disc: "Raise Up Your Bat!" (133.6 s). */
    public static final RegistryObject<net.minecraft.world.item.RecordItem> MUSIC_DISC_RAISE_UP_YOUR_BAT = ITEMS.register("music_disc_raise_up_your_bat",
            () -> new net.minecraft.world.item.RecordItem(7, ModSounds.RAISE_UP_YOUR_BAT,
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE), 2672));
    /** Credits themes: only handed out when someone has sat through the end of the Roaring. */
    public static final RegistryObject<net.minecraft.world.item.RecordItem> MUSIC_DISC_AGE_OF_DARKNESS = ITEMS.register("music_disc_age_of_darkness",
            () -> new net.minecraft.world.item.RecordItem(13, ModSounds.CREDITS_DARK,
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), 1068));
    public static final RegistryObject<net.minecraft.world.item.RecordItem> MUSIC_DISC_LAST_LIGHT = ITEMS.register("music_disc_last_light",
            () -> new net.minecraft.world.item.RecordItem(14, ModSounds.CREDITS_LIGHT,
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC), 1168));
    /** Music disc: "Thrash Machine" (54.9 s). */
    public static final RegistryObject<net.minecraft.world.item.RecordItem> MUSIC_DISC_THRASH_MACHINE = ITEMS.register("music_disc_thrash_machine",
            () -> new net.minecraft.world.item.RecordItem(9, ModSounds.THRASH_MACHINE,
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE), 1098));

    // combat staffs (crafted; blaze rod shafts)
    public static final RegistryObject<Item> VOIDCALLER_STAFF = ITEMS.register("voidcaller_staff",
            () -> new com.example.utilitypack.item.staff.VoidcallerStaff(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> SOULBINDER_STAFF = ITEMS.register("soulbinder_staff",
            () -> new com.example.utilitypack.item.staff.SoulbinderStaff(new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> SEEKER_STAFF = ITEMS.register("seeker_staff",
            () -> new com.example.utilitypack.item.staff.SeekerStaff(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> TEMPEST_STAFF = ITEMS.register("tempest_staff",
            () -> new com.example.utilitypack.item.staff.TempestStaff(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> FROSTBITE_STAFF = ITEMS.register("frostbite_staff",
            () -> new com.example.utilitypack.item.staff.FrostbiteStaff(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> GRAVITON_STAFF = ITEMS.register("graviton_staff",
            () -> new com.example.utilitypack.item.staff.GravitonStaff(new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> BLINK_STAFF = ITEMS.register("blink_staff",
            () -> new com.example.utilitypack.item.staff.BlinkStaff(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> METEOR_STAFF = ITEMS.register("meteor_staff",
            () -> new com.example.utilitypack.item.staff.MeteorStaff(new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> GRAPPLE_STAFF = ITEMS.register("grapple_staff",
            () -> new com.example.utilitypack.item.staff.GrappleStaff(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> METEOR = ITEMS.register("meteor", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GRAPPLE_HOOK = ITEMS.register("grapple_hook", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> DAWNWALKER = ITEMS.register("dawnwalker",
            () -> new com.example.utilitypack.item.sword.DawnwalkerItem(new Item.Properties()));
    public static final RegistryObject<Item> NIGHTFALL = ITEMS.register("nightfall",
            () -> new com.example.utilitypack.item.sword.NightfallItem(new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> SOVEREIGN_ALTAR = ITEMS.register("sovereign_altar",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.SOVEREIGN_ALTAR.get(), new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> DAWNGUARD_HELMET = ITEMS.register("dawnguard_helmet",
            () -> new com.example.utilitypack.item.sword.RegaliaArmor(com.example.utilitypack.item.ModArmorMaterial.DAWNGUARD, net.minecraft.world.item.ArmorItem.Type.HELMET));
    public static final RegistryObject<Item> DAWNGUARD_CHESTPLATE = ITEMS.register("dawnguard_chestplate",
            () -> new com.example.utilitypack.item.sword.RegaliaArmor(com.example.utilitypack.item.ModArmorMaterial.DAWNGUARD, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
    public static final RegistryObject<Item> DAWNGUARD_LEGGINGS = ITEMS.register("dawnguard_leggings",
            () -> new com.example.utilitypack.item.sword.RegaliaArmor(com.example.utilitypack.item.ModArmorMaterial.DAWNGUARD, net.minecraft.world.item.ArmorItem.Type.LEGGINGS));
    public static final RegistryObject<Item> DAWNGUARD_BOOTS = ITEMS.register("dawnguard_boots",
            () -> new com.example.utilitypack.item.sword.RegaliaArmor(com.example.utilitypack.item.ModArmorMaterial.DAWNGUARD, net.minecraft.world.item.ArmorItem.Type.BOOTS));
    public static final RegistryObject<Item> DUSKBORNE_HELMET = ITEMS.register("duskborne_helmet",
            () -> new com.example.utilitypack.item.sword.RegaliaArmor(com.example.utilitypack.item.ModArmorMaterial.DUSKBORNE, net.minecraft.world.item.ArmorItem.Type.HELMET));
    public static final RegistryObject<Item> DUSKBORNE_CHESTPLATE = ITEMS.register("duskborne_chestplate",
            () -> new com.example.utilitypack.item.sword.RegaliaArmor(com.example.utilitypack.item.ModArmorMaterial.DUSKBORNE, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
    public static final RegistryObject<Item> DUSKBORNE_LEGGINGS = ITEMS.register("duskborne_leggings",
            () -> new com.example.utilitypack.item.sword.RegaliaArmor(com.example.utilitypack.item.ModArmorMaterial.DUSKBORNE, net.minecraft.world.item.ArmorItem.Type.LEGGINGS));
    public static final RegistryObject<Item> DUSKBORNE_BOOTS = ITEMS.register("duskborne_boots",
            () -> new com.example.utilitypack.item.sword.RegaliaArmor(com.example.utilitypack.item.ModArmorMaterial.DUSKBORNE, net.minecraft.world.item.ArmorItem.Type.BOOTS));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> AUTUMN_LEAVES = ITEMS.register("autumn_leaves",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.AUTUMN_LEAVES.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> GOLDEN_AUTUMN_LEAVES = ITEMS.register("golden_autumn_leaves",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.GOLDEN_AUTUMN_LEAVES.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> FALLEN_LEAVES = ITEMS.register("fallen_leaves",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.FALLEN_LEAVES.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> HOMETOWN_GRASS_BLOCK = ITEMS.register("hometown_grass_block",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.HOMETOWN_GRASS_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> AUTUMN_LOG = ITEMS.register("autumn_log",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.AUTUMN_LOG.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> AUTUMN_WOOD = ITEMS.register("autumn_wood",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.AUTUMN_WOOD.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> AUTUMN_PLANKS = ITEMS.register("autumn_planks",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.AUTUMN_PLANKS.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> ASPHALT = ITEMS.register("asphalt",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.ASPHALT.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> ASPHALT_LINE = ITEMS.register("asphalt_line",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.ASPHALT_LINE.get(), new Item.Properties()));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> SIDEWALK = ITEMS.register("sidewalk",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.SIDEWALK.get(), new Item.Properties()));
    public static final RegistryObject<Item> DEVILSKNIFE = ITEMS.register("devilsknife",
            () -> new com.example.utilitypack.item.delta.DeltaWeapon(com.example.utilitypack.item.delta.DeltaWeapon.Kind.DEVILSKNIFE,
                    net.minecraft.world.item.Tiers.NETHERITE, 4, -2.8f));
    public static final RegistryObject<Item> HEROES_BLADE = ITEMS.register("heroes_blade",
            () -> new com.example.utilitypack.item.delta.DeltaWeapon(com.example.utilitypack.item.delta.DeltaWeapon.Kind.HEROES_BLADE,
                    net.minecraft.world.item.Tiers.DIAMOND, 4, -2.4f));
    public static final RegistryObject<Item> MANE_AX = ITEMS.register("mane_ax", com.example.utilitypack.item.delta.ManeAxItem::new);
    public static final RegistryObject<Item> GREEN_HAT = ITEMS.register("green_hat", com.example.utilitypack.item.delta.GreenHatItem::new);
    public static final RegistryObject<Item> SHADOW_CRYSTAL = ITEMS.register("shadow_crystal",
            () -> new com.example.utilitypack.roaring.RoaringBlocks.Lore(Rarity.RARE, true, "It hums when you hold it near deep places."));
    public static final RegistryObject<Item> ROARING_KEY = ITEMS.register("roaring_key",
            () -> new com.example.utilitypack.roaring.RoaringBlocks.Lore(Rarity.EPIC, true, "It doesn't open a door.", "It opens a mouth."));
    public static final RegistryObject<Item> SOVEREIGN_EMBER = ITEMS.register("sovereign_ember",
            () -> new com.example.utilitypack.roaring.RoaringBlocks.Lore(Rarity.EPIC, true, "Still warm from the Underthrone."));
    public static final RegistryObject<Item> FOUNTAIN_SHARD = ITEMS.register("fountain_shard",
            () -> new com.example.utilitypack.roaring.RoaringBlocks.Lore(Rarity.EPIC, true, "A piece of the sealed Fountain.", "Proof that the light held."));
    public static final RegistryObject<Item> LIGHTBEARER_HALO = ITEMS.register("lightbearer_halo",
            () -> new com.example.utilitypack.roaring.RoaringBlocks.Cosmetic("Worn by those who stopped the Roaring."));
    public static final RegistryObject<Item> USURPER_HORNS = ITEMS.register("usurper_horns",
            () -> new com.example.utilitypack.roaring.RoaringBlocks.Cosmetic("Worn by The One Who Started It All."));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> FOUNTAIN_OF_DARKNESS = ITEMS.register("fountain_of_darkness",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.FOUNTAIN_OF_DARKNESS.get(), new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<net.minecraft.world.item.BlockItem> SEALED_FOUNTAIN = ITEMS.register("sealed_fountain",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.SEALED_FOUNTAIN.get(), new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> CHRONOS = ITEMS.register("chronos",
            () -> new com.example.utilitypack.item.sword.ChronosItem(new Item.Properties()));
    public static final RegistryObject<Item> HEART_OF_DUSK = ITEMS.register("heart_of_dusk",
            () -> new com.example.utilitypack.item.sword.TrophyItem(com.example.utilitypack.item.sword.TrophyItem.Kind.HEART_OF_DUSK));
    public static final RegistryObject<Item> HEART_OF_DAWN = ITEMS.register("heart_of_dawn",
            () -> new com.example.utilitypack.item.sword.TrophyItem(com.example.utilitypack.item.sword.TrophyItem.Kind.HEART_OF_DAWN));
    public static final RegistryObject<Item> UMBRAL_ESSENCE = ITEMS.register("umbral_essence",
            () -> new com.example.utilitypack.item.sword.TrophyItem(com.example.utilitypack.item.sword.TrophyItem.Kind.UMBRAL_ESSENCE));
    public static final RegistryObject<Item> RADIANT_ESSENCE = ITEMS.register("radiant_essence",
            () -> new com.example.utilitypack.item.sword.TrophyItem(com.example.utilitypack.item.sword.TrophyItem.Kind.RADIANT_ESSENCE));
    public static final RegistryObject<Item> SOLAR_CROWN = ITEMS.register("solar_crown", () -> new com.example.utilitypack.item.sword.CrownItem(true));
    public static final RegistryObject<Item> VOID_CROWN = ITEMS.register("void_crown", () -> new com.example.utilitypack.item.sword.CrownItem(false));
    public static final RegistryObject<Item> SUN_BOLT = ITEMS.register("sun_bolt", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ECLIPSE_ORB = ITEMS.register("eclipse_orb", () -> new Item(new Item.Properties()));
    /** Sprites for the staff projectiles. */
    public static final RegistryObject<Item> VOID_BOLT = ITEMS.register("void_bolt", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SEEKER_MISSILE = ITEMS.register("seeker_missile", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> FROST_SHARD = ITEMS.register("frost_shard", () -> new Item(new Item.Properties()));

    // cyberware (admin): right-click to install
    public static final RegistryObject<Item> MANTIS_BLADES = cyber("mantis_blades",
            "Quick Action 2: deploy / retract", "Bare-hand slashes (bleed), empty-hand right-click to pounce,", "climb walls");
    public static final RegistryObject<Item> OPTICAL_CAMO = cyber("optical_camo",
            "Quick Action 3: go nearly invisible for 8 s", "Mobs lose you. Attacking or getting hit breaks it. 30 s cooldown");
    public static final RegistryObject<Item> KIROSHI_OPTICS = cyber("kiroshi_optics",
            "Quick Action 4: scan pulse", "See everything within 40 blocks through walls, with health, for 10 s");
    public static final RegistryObject<Item> REINFORCED_TENDONS = cyber("reinforced_tendons",
            "Jump again in mid-air (double jump)", "Crouch 1 s then jump: super jump. Softer landings");
    public static final RegistryObject<Item> PROJECTILE_LAUNCHER = cyber("projectile_launcher",
            "Quick Action 5: fire an arm micro-missile", "Explodes on impact (no block damage). 12 s cooldown");
    public static final RegistryObject<Item> MICRO_MISSILE = ITEMS.register("micro_missile", () -> new Item(new Item.Properties()));

    private static RegistryObject<Item> cyber(String id, String... info) {
        return ITEMS.register(id, () -> new com.example.utilitypack.item.CyberwareItem(new Item.Properties().rarity(Rarity.EPIC), id, info));
    }

    // Amethyst Armor (between iron and diamond; full set + sneak landing = Sonic Shockwave)
    public static final RegistryObject<ArmorItem> AMETHYST_HELMET = ITEMS.register("amethyst_helmet",
            () -> new ArmorItem(com.example.utilitypack.item.ModArmorMaterial.AMETHYST, ArmorItem.Type.HELMET, new Item.Properties()));
    public static final RegistryObject<ArmorItem> AMETHYST_CHESTPLATE = ITEMS.register("amethyst_chestplate",
            () -> new ArmorItem(com.example.utilitypack.item.ModArmorMaterial.AMETHYST, ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final RegistryObject<ArmorItem> AMETHYST_LEGGINGS = ITEMS.register("amethyst_leggings",
            () -> new ArmorItem(com.example.utilitypack.item.ModArmorMaterial.AMETHYST, ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final RegistryObject<ArmorItem> AMETHYST_BOOTS = ITEMS.register("amethyst_boots",
            () -> new ArmorItem(com.example.utilitypack.item.ModArmorMaterial.AMETHYST, ArmorItem.Type.BOOTS, new Item.Properties()));

    public static final RegistryObject<com.example.utilitypack.item.XrayGogglesItem> XRAY_GOGGLES = ITEMS.register("xray_goggles",
            () -> new com.example.utilitypack.item.XrayGogglesItem(new Item.Properties().rarity(Rarity.RARE)));

    // admin items (not obtainable in survival)
    public static final RegistryObject<BullyItem> BULLY = ITEMS.register("bully",
            () -> new BullyItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<GeniusItem> GENIUS = ITEMS.register("genius",
            () -> new GeniusItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<SalesmanItem> SALESMAN = ITEMS.register("salesman",
            () -> new SalesmanItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    /** Only exists so the Salesman's shots have a sprite. */
    public static final RegistryObject<Item> YELLOW_SHOT = ITEMS.register("yellow_shot", () -> new Item(new Item.Properties()));

    private ModItems() {}
}
