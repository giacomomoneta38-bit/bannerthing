package com.example.utilitypack.registry;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.core.Grades;
import com.example.utilitypack.item.SandevistanItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** One creative tab with every item in the mod (admin ones included). */
public final class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, UtilityPack.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.utilitypack"))
            .icon(() -> new ItemStack(ModItems.HEALING_STAFF.get()))
            .displayItems((params, out) -> {
                for (int g = Grades.MIN_GRADE; g <= Grades.MAX_GRADE; g++) out.accept(SandevistanItem.create(g));
                out.accept(ModItems.SUSPICIOUS_SYRINGE.get());
                out.accept(ModItems.FINAL_RIDE.get());
                out.accept(ModItems.JARONA.get());
                out.accept(ModItems.NOELLE.get());
                out.accept(ModItems.LANCER_BIKE.get());
                out.accept(ModItems.ROCKET_BOOTS.get());
                out.accept(ModItems.RIGHT_HAND.get());
                out.accept(ModItems.DUAL_HAND.get());
                out.accept(ModItems.GRAVITY_DISRUPTER.get());
                out.accept(ModItems.HEALING_STAFF.get());
                out.accept(ModItems.HEALING_STAFF_2.get());
                out.accept(ModItems.HEALING_STAFF_3.get());
                out.accept(ModItems.RAIN_BOOTS.get());
                out.accept(ModItems.RED_SCARF.get());
                out.accept(ModItems.AMETHYST_HELMET.get());
                out.accept(ModItems.AMETHYST_CHESTPLATE.get());
                out.accept(ModItems.AMETHYST_LEGGINGS.get());
                out.accept(ModItems.AMETHYST_BOOTS.get());
                out.accept(ModItems.XRAY_GOGGLES.get());
                out.accept(ModItems.VOIDCALLER_STAFF.get());
                out.accept(ModItems.SOULBINDER_STAFF.get());
                out.accept(ModItems.SEEKER_STAFF.get());
                out.accept(ModItems.TEMPEST_STAFF.get());
                out.accept(ModItems.FROSTBITE_STAFF.get());
                out.accept(ModItems.GRAVITON_STAFF.get());
                out.accept(ModItems.BLINK_STAFF.get());
                out.accept(ModItems.METEOR_STAFF.get());
                out.accept(ModItems.GRAPPLE_STAFF.get());
                out.accept(ModItems.DAWNWALKER.get());
                out.accept(ModItems.NIGHTFALL.get());
                out.accept(ModItems.CHRONOS.get());
                out.accept(ModItems.DEVILSKNIFE.get());
                out.accept(ModItems.HEROES_BLADE.get());
                out.accept(ModItems.MANE_AX.get());
                out.accept(ModItems.GREEN_HAT.get());
                out.accept(ModItems.SHADOW_CRYSTAL.get());
                out.accept(ModItems.SOVEREIGN_EMBER.get());
                out.accept(ModItems.FOUNTAIN_OF_DARKNESS.get());
                out.accept(ModItems.FOUNTAIN_SHARD.get());
                out.accept(ModItems.LIGHTBEARER_HALO.get());
                out.accept(ModItems.USURPER_HORNS.get());
                out.accept(ModItems.DAWNGUARD_HELMET.get());
                out.accept(ModItems.DAWNGUARD_CHESTPLATE.get());
                out.accept(ModItems.DAWNGUARD_LEGGINGS.get());
                out.accept(ModItems.DAWNGUARD_BOOTS.get());
                out.accept(ModItems.DUSKBORNE_HELMET.get());
                out.accept(ModItems.DUSKBORNE_CHESTPLATE.get());
                out.accept(ModItems.DUSKBORNE_LEGGINGS.get());
                out.accept(ModItems.DUSKBORNE_BOOTS.get());
                out.accept(ModItems.SOVEREIGN_ALTAR.get());
                out.accept(ModItems.AUTUMN_LEAVES.get());
                out.accept(ModItems.GOLDEN_AUTUMN_LEAVES.get());
                out.accept(ModItems.FALLEN_LEAVES.get());
                out.accept(ModItems.HOMETOWN_GRASS_BLOCK.get());
                out.accept(ModItems.AUTUMN_LOG.get());
                out.accept(ModItems.AUTUMN_WOOD.get());
                out.accept(ModItems.AUTUMN_PLANKS.get());
                out.accept(ModItems.ASPHALT.get());
                out.accept(ModItems.ASPHALT_LINE.get());
                out.accept(ModItems.SIDEWALK.get());
                out.accept(ModItems.HEART_OF_DUSK.get());
                out.accept(ModItems.HEART_OF_DAWN.get());
                out.accept(ModItems.SOLAR_CROWN.get());
                out.accept(ModItems.VOID_CROWN.get());
                out.accept(ModItems.UMBRAL_ESSENCE.get());
                out.accept(ModItems.RADIANT_ESSENCE.get());
                out.accept(ModItems.BULLY.get());
                out.accept(ModItems.GENIUS.get());
                out.accept(ModItems.SALESMAN.get());
                out.accept(ModItems.AMBIENCE_BLOCK.get());
                out.accept(ModItems.MANTIS_BLADES.get());
                out.accept(ModItems.OPTICAL_CAMO.get());
                out.accept(ModItems.KIROSHI_OPTICS.get());
                out.accept(ModItems.REINFORCED_TENDONS.get());
                out.accept(ModItems.PROJECTILE_LAUNCHER.get());
                out.accept(ModItems.MUSIC_DISC_RAISE_UP_YOUR_BAT.get());
                out.accept(ModItems.MUSIC_DISC_THRASH_MACHINE.get());
            })
            .build());

    private ModTabs() {}
}
