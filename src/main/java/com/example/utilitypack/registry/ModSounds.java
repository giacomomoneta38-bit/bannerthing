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
    /** Not used by anything: /playsound utilitypack:spiderman ... */
    public static final RegistryObject<SoundEvent> SPIDERMAN = make("spiderman");

    private ModSounds() {}

    private static RegistryObject<SoundEvent> make(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UtilityPack.MODID, name)));
    }
}
