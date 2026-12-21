package com.example.bannerimages;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BannerImages.MODID)
public final class BedEvents {
    private BedEvents() {}

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getPlacedBlock().getBlock() instanceof BedBlock) {
            BedData.placed(level, event.getPos());
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getState().getBlock() instanceof BedBlock) {
            BedData.send(level, event.getPos(), "");
            var other = event.getPos().relative(BedBlock.getConnectedDirection(event.getState()));
            BedData.send(level, other, "");
        }
    }

    @SubscribeEvent
    public static void onWatch(ChunkWatchEvent.Watch event) {
        BedData.sendChunk(event.getPlayer(), event.getChunk());
    }
}
