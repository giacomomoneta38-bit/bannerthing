package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import com.example.utilitypack.registry.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Mod-bus client setup: the keybind and the spine layer. */
@Mod.EventBusSubscriber(modid = UtilityPack.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    /** Rebindable in Options > Controls > Key Binds > Utility Pack. */
    public static final KeyMapping SANDEVISTAN_KEY = new KeyMapping("key.utilitypack.sandevistan",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.utilitypack");

    public static final KeyMapping CYBER_MANTIS = new KeyMapping("key.utilitypack.cyber_mantis", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.utilitypack");
    public static final KeyMapping CYBER_CAMO = new KeyMapping("key.utilitypack.cyber_camo", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.utilitypack");
    public static final KeyMapping CYBER_SCAN = new KeyMapping("key.utilitypack.cyber_scan", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.utilitypack");
    public static final KeyMapping[] USURPER_KEYS = {
            new KeyMapping("key.utilitypack.usurper_pulse", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.utilitypack"),
            new KeyMapping("key.utilitypack.usurper_rift", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.utilitypack"),
            new KeyMapping("key.utilitypack.usurper_grasp", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, "key.categories.utilitypack"),
            new KeyMapping("key.utilitypack.usurper_corrupt", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U, "key.categories.utilitypack"),
            new KeyMapping("key.utilitypack.usurper_summon", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, "key.categories.utilitypack")};
    public static final KeyMapping SWORD_ULTIMATE = new KeyMapping("key.utilitypack.sword_ultimate", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.utilitypack");
    public static final KeyMapping CYBER_LAUNCH = new KeyMapping("key.utilitypack.cyber_launch", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.utilitypack");

    private ClientSetup() {}

    @SubscribeEvent
    public static void onClientSetup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(SwordClient::registerProperties);
        event.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.register(com.example.utilitypack.registry.ModMenus.GRAVITY_DISRUPTER.get(), GravityDisrupterScreen::new));
    }

    @SubscribeEvent
    public static void onKeys(RegisterKeyMappingsEvent event) {
        event.register(SANDEVISTAN_KEY);
        event.register(CYBER_MANTIS);
        event.register(CYBER_CAMO);
        event.register(CYBER_SCAN);
        event.register(CYBER_LAUNCH);
        event.register(SWORD_ULTIMATE);
        for (KeyMapping k : USURPER_KEYS) event.register(k);
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.YELLOW_SHOT.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.0f, true));
        event.registerEntityRenderer(ModEntities.BIG_SHOT.get(), ctx -> new ThrownItemRenderer<>(ctx, 2.6f, true));
        event.registerEntityRenderer(ModEntities.VOID_BOLT.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.3f, true));
        event.registerEntityRenderer(ModEntities.SEEKER_MISSILE.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.8f, true));
        event.registerEntityRenderer(ModEntities.FROST_SHARD.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.9f, true));
        event.registerEntityRenderer(ModEntities.MICRO_MISSILE.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.7f, true));
        event.registerEntityRenderer(ModEntities.METEOR.get(), ctx -> new ThrownItemRenderer<>(ctx, 3.0f, true));
        event.registerEntityRenderer(ModEntities.GRAPPLE_HOOK.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.8f, true));
        event.registerEntityRenderer(ModEntities.SUN_BOLT.get(), ctx -> new ThrownItemRenderer<>(ctx, 0.7f, true));
        event.registerEntityRenderer(ModEntities.FIRST_SOVEREIGN.get(), SovereignRenderer::new);
        event.registerEntityRenderer(ModEntities.MIMIC_KNIGHT.get(), MimicRenderer::new);
        event.registerEntityRenderer(ModEntities.THROWN_SCYTHE.get(), ThrownScytheRenderer::new);
        event.registerEntityRenderer(ModEntities.DARKNER_HUSK.get(), RoaringRenderers.Husk::husk);
        event.registerEntityRenderer(ModEntities.TITANS_HERALD.get(), RoaringRenderers.Husk::herald);
        event.registerEntityRenderer(ModEntities.ROARING_WING.get(), RoaringRenderers.Wing::new);
        event.registerEntityRenderer(ModEntities.ICE_COFFIN.get(), IceCoffinRenderer::new);
        event.registerBlockEntityRenderer(com.example.utilitypack.registry.ModBlocks.GRAVITY_DISRUPTER_ENTITY.get(), GravityBubbleRenderer::new);
        event.registerEntityRenderer(ModEntities.LANCER_BIKE.get(), LancerBikeRenderer::new);
        event.registerEntityRenderer(ModEntities.ECLIPSE_ORB.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.4f, true));
    }

    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer != null) {
                renderer.addLayer(new SpineLayer(renderer));
                renderer.addLayer(new ScarfLayer(renderer));
                renderer.addLayer(new MantisLayer(renderer));
                renderer.addLayer(new AmethystLayer(renderer));
                renderer.addLayer(new CrownLayer(renderer));
                renderer.addLayer(new RegaliaLayer(renderer));
                renderer.addLayer(new GreenHatLayer(renderer));
                renderer.addLayer(new UsurperLayer(renderer));
            }
        }
    }
}
