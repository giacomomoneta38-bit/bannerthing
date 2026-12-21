package com.example.utilitypack.world;

import com.example.utilitypack.UtilityPack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Small bits of living lore inside generated structures. Structures carry invisible marker
 * armor stands; when one loads it is turned into data here and removed:
 *  - utilitypack_witness: the Witness's statue. Its facing picks a spot 700-1100 blocks away,
 *    and when that spot is loaded the Witness's Rest is built there.
 *  - utilitypack_bell: a bell that rings by itself now and then while someone is near.
 */
public class Lore {
    private static final ResourceLocation REST = new ResourceLocation(UtilityPack.MODID, "witness_rest");

    public static final class Data extends SavedData {
        final List<BlockPos> pending = new ArrayList<>();
        final List<BlockPos> bells = new ArrayList<>();

        static Data load(CompoundTag tag) {
            Data d = new Data();
            for (Tag t : tag.getList("Pending", Tag.TAG_LONG)) d.pending.add(BlockPos.of(((net.minecraft.nbt.LongTag) t).getAsLong()));
            for (Tag t : tag.getList("Bells", Tag.TAG_LONG)) d.bells.add(BlockPos.of(((net.minecraft.nbt.LongTag) t).getAsLong()));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag p = new ListTag(), b = new ListTag();
            for (BlockPos pos : pending) p.add(net.minecraft.nbt.LongTag.valueOf(pos.asLong()));
            for (BlockPos pos : bells) b.add(net.minecraft.nbt.LongTag.valueOf(pos.asLong()));
            tag.put("Pending", p);
            tag.put("Bells", b);
            return tag;
        }

        static Data get(ServerLevel l) {
            return l.getDataStorage().computeIfAbsent(Data::load, Data::new, "utilitypack_lore");
        }
    }

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel l) || !(event.getEntity() instanceof ArmorStand a)) return;
        if (a.getTags().contains("utilitypack_witness")) {
            event.setCanceled(true);
            float yaw = a.getYRot();
            double rad = Math.toRadians(yaw);
            double dx = -Math.sin(rad), dz = Math.cos(rad); // Minecraft yaw: 0 = south (+z)
            long seed = a.blockPosition().asLong();
            int dist = 700 + (int) Math.floorMod(seed * 31L, 400L);
            BlockPos target = BlockPos.containing(a.getX() + dx * dist, 0, a.getZ() + dz * dist);
            Data d = Data.get(l);
            d.pending.add(target);
            d.setDirty();
        } else if (a.getTags().contains("utilitypack_bell")) {
            event.setCanceled(true);
            BlockPos at = a.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2))) {
                if (l.getBlockState(p).is(Blocks.BELL)) {
                    Data d = Data.get(l);
                    d.bells.add(p.immutable());
                    d.setDirty();
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel l) || l.getGameTime() % 40 != 0) return;
        Data d = l.getDataStorage().get(Data::load, "utilitypack_lore");
        if (d == null) return;
        // build the Witness's Rest once its spot is loaded
        for (BlockPos t : new ArrayList<>(d.pending)) {
            if (!l.hasChunk(t.getX() >> 4, t.getZ() >> 4)) continue;
            int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, t.getX(), t.getZ());
            Optional<StructureTemplate> tpl = l.getStructureManager().get(REST);
            if (tpl.isPresent()) {
                // keep it inside the one chunk so it never spills into unloaded ones
                BlockPos origin = new BlockPos((t.getX() & ~15) + 4, y - 1, (t.getZ() & ~15) + 4);
                tpl.get().placeInWorld(l, origin, origin, new StructurePlaceSettings(), l.random, 2);
            }
            d.pending.remove(t);
            d.setDirty();
        }
        // bells that ring by themselves
        for (BlockPos b : d.bells) {
            if (!l.hasChunk(b.getX() >> 4, b.getZ() >> 4)) continue;
            if (!l.getBlockState(b).is(Blocks.BELL)) continue;
            boolean near = false;
            for (ServerPlayer p : l.players()) if (p.blockPosition().closerThan(b, 48)) near = true;
            if (near && l.random.nextInt(150) == 0) { // about once every 5 minutes while you're around
                if (l.getBlockState(b).getBlock() instanceof BellBlock bell) bell.attemptToRing(null, l, b, Direction.NORTH);
                l.playSound(null, b, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 1f, 0.8f);
            }
        }
    }
}
