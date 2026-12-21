package com.example.bannerimages.client;

import com.example.bannerimages.BannerImages;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class ClientSetup {
    private ClientSetup() {}

    @Mod.EventBusSubscriber(modid = BannerImages.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            // Registering for the vanilla banner type replaces the vanilla renderer.
            event.registerBlockEntityRenderer(BlockEntityType.BANNER, ImageBannerRenderer::new);
            // Same for paintings: vanilla rendering plus our image on the front when there is one.
            event.registerEntityRenderer(EntityType.PAINTING, ImagePaintingRenderer::new);
            // And beds: vanilla bed, plus the image laid over the blanket.
            event.registerBlockEntityRenderer(BlockEntityType.BED, ImageBedRenderer::new);
        }
    }

    @Mod.EventBusSubscriber(modid = BannerImages.MODID, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientImageCache.clear();
            ClientHooks.BED_IMAGES.clear();
        }

        @SubscribeEvent
        public static void onDimensionChange(ClientPlayerNetworkEvent.Clone event) {
            ClientHooks.BED_IMAGES.clear(); // the server resends what's around you
        }
    }
}
