package com.example.utilitypack.registry;

import com.example.utilitypack.UtilityPack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, UtilityPack.MODID);

    public static final RegistryObject<SoundEvent> PARRY_ACTIVATE = make("parry_activate");
    public static final RegistryObject<SoundEvent> SCARLET_FOREST = make("scarlet_forest");
    public static final RegistryObject<SoundEvent> HOMETOWN = make("hometown");
    public static final RegistryObject<SoundEvent> THE_ROARING = make("the_roaring");
    public static final RegistryObject<SoundEvent> USURPER_FIGHT = make("usurper_fight");
    public static final RegistryObject<SoundEvent> TITAN_ARRIVAL = make("titan_arrival");
    public static final RegistryObject<SoundEvent> HUSK_DEATH = make("husk_death");
    public static final RegistryObject<SoundEvent> HUSK_HURT = make("husk_hurt");
    public static final RegistryObject<SoundEvent> HUSK_IDLE = make("husk_idle");
    public static final RegistryObject<SoundEvent> RIFT_STEP = make("rift_step");
    public static final RegistryObject<SoundEvent> DARK_PULSE = make("dark_pulse");
    public static final RegistryObject<SoundEvent> USURPER_REVEAL = make("usurper_reveal");
    public static final RegistryObject<SoundEvent> CREDITS_DARK = make("credits_dark");
    public static final RegistryObject<SoundEvent> CREDITS_LIGHT = make("credits_light");
    public static final RegistryObject<SoundEvent> SNOWGRAVE = make("snowgrave");
    public static final RegistryObject<SoundEvent> ICE_SHOCK = make("ice_shock");
    public static final RegistryObject<SoundEvent> BIKE_HONK = make("bike_honk");
    public static final RegistryObject<SoundEvent> JAKIDDING = make("jakidding");
    public static final RegistryObject<SoundEvent> MEWJOIN = make("mewjoin");
    public static final RegistryObject<SoundEvent> PARTYJOIN = make("partyjoin");
    public static final RegistryObject<SoundEvent> DAWN_SWING = make("dawn_swing");
    public static final RegistryObject<SoundEvent> DAWN_HIT = make("dawn_hit");
    public static final RegistryObject<SoundEvent> DAWN_SUNRISE = make("dawn_sunrise");
    public static final RegistryObject<SoundEvent> DAWN_DAYBREAK = make("dawn_daybreak");
    public static final RegistryObject<SoundEvent> DAWN_SOLSTICE = make("dawn_solstice");
    public static final RegistryObject<SoundEvent> DAWN_EQUIP = make("dawn_equip");
    public static final RegistryObject<SoundEvent> NIGHT_SWING = make("night_swing");
    public static final RegistryObject<SoundEvent> NIGHT_ECLIPSE = make("night_eclipse");
    public static final RegistryObject<SoundEvent> NIGHT_EVENTIDE = make("night_eventide");
    public static final RegistryObject<SoundEvent> NIGHT_ULTIMATE = make("night_ultimate");
    public static final RegistryObject<SoundEvent> NIGHT_WAVE = make("night_wave");
    public static final RegistryObject<SoundEvent> NIGHT_EQUIP = make("night_equip");
    public static final RegistryObject<SoundEvent> SWORD_RESONANCE = make("sword_resonance");
    public static final RegistryObject<SoundEvent> DUEL_CLASH = make("duel_clash");
    public static final RegistryObject<SoundEvent> DUEL_WIN = make("duel_win");
    public static final RegistryObject<SoundEvent> PARRY_HIT = make("parry_hit");
    public static final RegistryObject<SoundEvent> JARONA = make("jarona");
    public static final RegistryObject<SoundEvent> JARONA_HIT = make("jarona_hit");
    public static final RegistryObject<SoundEvent> SANDEVISTAN_ACTIVATE = make("sandevistan_activate");
    public static final RegistryObject<SoundEvent> SANDEVISTAN_LOOP = make("sandevistan_loop");
    public static final RegistryObject<SoundEvent> SANDEVISTAN_END = make("sandevistan_end");
    public static final RegistryObject<SoundEvent> FINAL_RIDE = make("final_ride");
    public static final RegistryObject<SoundEvent> DONUT = make("donut");
    public static final RegistryObject<SoundEvent> HEAVY_PUNCH = make("heavy_punch");
    public static final RegistryObject<SoundEvent> HOLOMESSAGE = make("holomessage");
    public static final RegistryObject<SoundEvent> JARONA_FINISHER = make("jarona_finisher");
    public static final RegistryObject<SoundEvent> HEAL = make("heal");
    public static final RegistryObject<SoundEvent> LAST_JARONA = make("last_jarona");
    public static final RegistryObject<SoundEvent> LAST_JARONA_PARRY = make("last_jarona_parry");
    public static final RegistryObject<SoundEvent> LEND_ME_YOUR_POWER = make("lend_me_your_power");
    public static final RegistryObject<SoundEvent> WITH_YOUR_POWERS_COMBINED = make("with_your_powers_combined");
    public static final RegistryObject<SoundEvent> OMEGA_FLOWERY = make("omega_flowery");
    public static final RegistryObject<SoundEvent> OMEGA_THEME = make("omega_theme");
    public static final RegistryObject<SoundEvent> WATER_STEP = make("water_step");
    public static final RegistryObject<SoundEvent> BULLY_DOOR_KICK = make("bully_door_kick");
    public static final RegistryObject<SoundEvent> BULLY_AMBIENCE = make("bully_ambience");
    public static final RegistryObject<SoundEvent> BULLY_ENRAGED = make("bully_enraged");
    public static final RegistryObject<SoundEvent> BULLY_RAGE_THEME = make("bully_rage_theme");
    public static final RegistryObject<SoundEvent> GENIUS_THEME = make("genius_theme");
    public static final RegistryObject<SoundEvent> GENIUS_THEME_2 = make("genius_theme_2");
    public static final RegistryObject<SoundEvent> SALESMAN_THEME = make("salesman_theme");
    public static final RegistryObject<SoundEvent> SALESMAN_BIG_THEME = make("salesman_big_theme");
    public static final RegistryObject<SoundEvent> YELLOW_SHOT = make("yellow_shot");
    public static final RegistryObject<SoundEvent> LAST_JARONA_CLASH_LOOP = make("last_jarona_clash_loop");
    public static final RegistryObject<SoundEvent> OMEGA_POWERING_UP = make("omega_powering_up");
    public static final RegistryObject<SoundEvent> EVIL_MESSAGE = make("evil_message");
    public static final RegistryObject<SoundEvent> HOW_CUTE = make("how_cute");
    public static final RegistryObject<SoundEvent> RAISE_UP_YOUR_BAT = make("raise_up_your_bat");
    public static final RegistryObject<SoundEvent> THRASH_MACHINE = make("thrash_machine");
    /** Not used by anything: /playsound utilitypack:spiderman ... */
    public static final RegistryObject<SoundEvent> SPIDERMAN = make("spiderman");

    private ModSounds() {}

    private static RegistryObject<SoundEvent> make(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UtilityPack.MODID, name)));
    }
}
