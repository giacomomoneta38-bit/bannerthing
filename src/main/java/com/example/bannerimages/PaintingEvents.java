package com.example.bannerimages;

import com.example.bannerimages.net.BannerNetwork;
import com.example.bannerimages.net.PaintingImagePacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/** Server side of custom paintings: telling clients which paintings have images, and keeping the image when one is broken. */
@Mod.EventBusSubscriber(modid = BannerImages.MODID)
public final class PaintingEvents {
    private record Removed(Level level, Vec3 pos, long tick, String imageId, ResourceLocation variant) {}

    /** The custom painting most recently destroyed; its drop spawns a moment later in the same tick. */
    private static Removed lastRemoved;

    private PaintingEvents() {}

    /** Whenever a player starts seeing a painting (placed, or chunk loaded), tell them its image. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof Painting painting && event.getEntity() instanceof ServerPlayer player) {
            String id = painting.getPersistentData().getString(BannerData.KEY);
            if (!id.isEmpty()) {
                BannerNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new PaintingImagePacket(painting.getId(), id));
            }
        }
    }

    @SubscribeEvent
    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity entity = event.getEntity();
        if (!(entity instanceof Painting painting)) return;
        Entity.RemovalReason reason = painting.getRemovalReason();
        if (reason == null || !reason.shouldDestroy()) return; // just unloading with its chunk
        String id = painting.getPersistentData().getString(BannerData.KEY);
        if (id.isEmpty()) return;
        ResourceLocation variant = BuiltInRegistries.PAINTING_VARIANT.getKey(painting.getVariant().value());
        lastRemoved = new Removed(event.getLevel(), painting.position(), event.getLevel().getGameTime(), id, variant);
    }

    /** Vanilla drops a plain painting; swap it for one that remembers the image and size. */
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof ItemEntity drop)) return;
        Removed removed = lastRemoved;
        if (removed == null || removed.level() != event.getLevel()) return;
        if (!drop.getItem().is(Items.PAINTING) || drop.getItem().hasTag()) return;
        if (Math.abs(event.getLevel().getGameTime() - removed.tick()) > 1) return;
        if (drop.position().distanceToSqr(removed.pos()) > 16.0) return;

        drop.setItem(PaintingData.createItem(removed.imageId(), removed.variant()));
        lastRemoved = null;
    }
}
