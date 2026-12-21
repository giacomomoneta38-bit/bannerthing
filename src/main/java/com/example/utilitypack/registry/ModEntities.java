package com.example.utilitypack.registry;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.entity.YellowShot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, UtilityPack.MODID);

    public static final RegistryObject<EntityType<YellowShot>> YELLOW_SHOT = ENTITIES.register("yellow_shot",
            () -> EntityType.Builder.<YellowShot>of(YellowShot::new, MobCategory.MISC).sized(0.3f, 0.3f)
                    .clientTrackingRange(6).updateInterval(5).build("yellow_shot"));
    public static final RegistryObject<EntityType<YellowShot>> BIG_SHOT = ENTITIES.register("big_shot",
            () -> EntityType.Builder.<YellowShot>of(YellowShot::new, MobCategory.MISC).sized(0.8f, 0.8f)
                    .clientTrackingRange(6).updateInterval(5).build("big_shot"));

    private ModEntities() {}
}
