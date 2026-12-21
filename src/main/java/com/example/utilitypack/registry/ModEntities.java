package com.example.utilitypack.registry;

import com.example.utilitypack.entity.FirstSovereign;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.entity.StaffBolt;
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

    public static final RegistryObject<EntityType<StaffBolt>> VOID_BOLT = bolt("void_bolt", 0.35f, 3);
    public static final RegistryObject<EntityType<StaffBolt>> SEEKER_MISSILE = bolt("seeker_missile", 0.3f, 2);
    public static final RegistryObject<EntityType<StaffBolt>> FROST_SHARD = bolt("frost_shard", 0.3f, 3);
    public static final RegistryObject<EntityType<StaffBolt>> MICRO_MISSILE = bolt("micro_missile", 0.3f, 2);
    public static final RegistryObject<EntityType<StaffBolt>> METEOR = bolt("meteor", 0.9f, 2);
    public static final RegistryObject<EntityType<StaffBolt>> GRAPPLE_HOOK = bolt("grapple_hook", 0.3f, 2);
    public static final RegistryObject<EntityType<FirstSovereign>> FIRST_SOVEREIGN = ENTITIES.register("first_sovereign",
            () -> EntityType.Builder.<FirstSovereign>of(FirstSovereign::new, MobCategory.MONSTER).sized(1.6f, 5.6f).fireImmune()
                    .clientTrackingRange(10).build("first_sovereign"));
    public static final RegistryObject<EntityType<com.example.utilitypack.entity.MimicKnight>> MIMIC_KNIGHT = ENTITIES.register("mimic_knight",
            () -> EntityType.Builder.<com.example.utilitypack.entity.MimicKnight>of(com.example.utilitypack.entity.MimicKnight::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.8f).clientTrackingRange(8).build("mimic_knight"));
    public static final RegistryObject<EntityType<com.example.utilitypack.entity.ThrownScythe>> THROWN_SCYTHE = ENTITIES.register("thrown_scythe",
            () -> EntityType.Builder.<com.example.utilitypack.entity.ThrownScythe>of(com.example.utilitypack.entity.ThrownScythe::new, MobCategory.MISC)
                    .sized(1.2f, 0.4f).clientTrackingRange(6).updateInterval(1).build("thrown_scythe"));
    public static final RegistryObject<EntityType<com.example.utilitypack.roaring.RoaringMob>> DARKNER_HUSK = ENTITIES.register("darkner_husk",
            () -> EntityType.Builder.<com.example.utilitypack.roaring.RoaringMob>of(com.example.utilitypack.roaring.RoaringMob::husk, MobCategory.MONSTER)
                    .sized(0.6f, 1.95f).clientTrackingRange(8).build("darkner_husk"));
    public static final RegistryObject<EntityType<com.example.utilitypack.roaring.RoaringMob>> TITANS_HERALD = ENTITIES.register("titans_herald",
            () -> EntityType.Builder.<com.example.utilitypack.roaring.RoaringMob>of(com.example.utilitypack.roaring.RoaringMob::herald, MobCategory.MONSTER)
                    .sized(1.3f, 4.3f).fireImmune().clientTrackingRange(10).build("titans_herald"));
    public static final RegistryObject<EntityType<com.example.utilitypack.roaring.RoaringWing>> ROARING_WING = ENTITIES.register("roaring_wing",
            () -> EntityType.Builder.<com.example.utilitypack.roaring.RoaringWing>of(com.example.utilitypack.roaring.RoaringWing::new, MobCategory.MONSTER)
                    .sized(0.9f, 0.5f).clientTrackingRange(8).build("roaring_wing"));
    public static final RegistryObject<EntityType<com.example.utilitypack.entity.IceCoffin>> ICE_COFFIN = ENTITIES.register("ice_coffin",
            () -> EntityType.Builder.<com.example.utilitypack.entity.IceCoffin>of(com.example.utilitypack.entity.IceCoffin::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).noSave().clientTrackingRange(10).build("ice_coffin"));
    public static final RegistryObject<EntityType<com.example.utilitypack.entity.LancerBike>> LANCER_BIKE = ENTITIES.register("lancer_bike",
            () -> EntityType.Builder.<com.example.utilitypack.entity.LancerBike>of(com.example.utilitypack.entity.LancerBike::new, MobCategory.MISC)
                    .sized(0.9f, 1.0f).clientTrackingRange(10).build("lancer_bike"));
    public static final RegistryObject<EntityType<StaffBolt>> SUN_BOLT = bolt("sun_bolt", 0.3f, 2);
    public static final RegistryObject<EntityType<StaffBolt>> ECLIPSE_ORB = bolt("eclipse_orb", 0.5f, 2);

    private static RegistryObject<EntityType<StaffBolt>> bolt(String name, float size, int interval) {
        return ENTITIES.register(name, () -> EntityType.Builder.<StaffBolt>of(StaffBolt::new, MobCategory.MISC).sized(size, size)
                .clientTrackingRange(6).updateInterval(interval).build(name));
    }

    private ModEntities() {}
}
