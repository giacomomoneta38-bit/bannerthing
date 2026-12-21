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
        final List<BlockPos> bellMarkers = new ArrayList<>();
        final List<CompoundTag> paint = new ArrayList<>();

        static Data load(CompoundTag tag) {
            Data d = new Data();
            for (Tag t : tag.getList("Pending", Tag.TAG_LONG)) d.pending.add(BlockPos.of(((net.minecraft.nbt.LongTag) t).getAsLong()));
            for (Tag t : tag.getList("Bells", Tag.TAG_LONG)) d.bells.add(BlockPos.of(((net.minecraft.nbt.LongTag) t).getAsLong()));
            for (Tag t : tag.getList("BellMarkers", Tag.TAG_LONG)) d.bellMarkers.add(BlockPos.of(((net.minecraft.nbt.LongTag) t).getAsLong()));
            for (Tag t : tag.getList("Paint", Tag.TAG_COMPOUND)) d.paint.add((CompoundTag) t);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag p = new ListTag(), b = new ListTag();
            for (BlockPos pos : pending) p.add(net.minecraft.nbt.LongTag.valueOf(pos.asLong()));
            for (BlockPos pos : bells) b.add(net.minecraft.nbt.LongTag.valueOf(pos.asLong()));
            net.minecraft.nbt.ListTag bm = new net.minecraft.nbt.ListTag();
            for (BlockPos pos : bellMarkers) bm.add(net.minecraft.nbt.LongTag.valueOf(pos.asLong()));
            tag.put("BellMarkers", bm);
            tag.put("Pending", p);
            tag.put("Bells", b);
            ListTag pt = new ListTag();
            pt.addAll(paint);
            tag.put("Paint", pt);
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
        } else if (a.getTags().contains("utilitypack_hometown")) {
            event.setCanceled(true);
            boolean home = a.getTags().contains("utilitypack_hometown");
            CompoundTag job = new CompoundTag();
            job.putLong("Center", a.blockPosition().asLong());
            job.putString("Biome", "hometown");
            job.putInt("Radius", home ? 92 : 38);
            job.putLongArray("Done", new long[0]);
            Data d = Data.get(l);
            d.paint.add(job);
            d.setDirty();
        } else if (a.getTags().contains("utilitypack_bell")) {
            event.setCanceled(true);
            // Don't look at blocks here: this runs while the chunk itself is loading, and touching a
            // neighbouring chunk that isn't loaded yet freezes the server. Find the bell later, in the tick.
            Data d = Data.get(l);
            d.bellMarkers.add(a.blockPosition());
            d.setDirty();
        }
    }

    public static void addPaint(ServerLevel l, BlockPos center, String biome, int radius) {
        CompoundTag job = new CompoundTag();
        job.putLong("Center", center.asLong());
        job.putString("Biome", biome);
        job.putInt("Radius", radius);
        job.putLongArray("Done", new long[0]);
        Data d = Data.get(l);
        d.paint.add(job);
        d.setDirty();
    }

    /** Like /fillbiome over a rough circle, one loaded chunk at a time. True once every chunk is done. */
    private static boolean paint(ServerLevel l, CompoundTag job) {
        BlockPos c = BlockPos.of(job.getLong("Center"));
        int r = job.getInt("Radius");
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                new ResourceLocation(UtilityPack.MODID, job.getString("Biome")));
        var biome = l.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolder(key);
        if (biome.isEmpty()) return true;
        java.util.Set<Long> done = new java.util.HashSet<>();
        for (long v : job.getLongArray("Done")) done.add(v);
        int cx0 = (c.getX() - r - 8) >> 4, cx1 = (c.getX() + r + 8) >> 4, cz0 = (c.getZ() - r - 8) >> 4, cz1 = (c.getZ() + r + 8) >> 4;
        var sampler = l.getChunkSource().randomState().sampler();
        List<net.minecraft.world.level.chunk.ChunkAccess> changed = new ArrayList<>();
        boolean all = true;
        for (int x = cx0; x <= cx1; x++) {
            for (int z = cz0; z <= cz1; z++) {
                long id = net.minecraft.world.level.ChunkPos.asLong(x, z);
                if (done.contains(id)) continue;
                if (!l.hasChunk(x, z)) {
                    all = false;
                    continue;
                }
                net.minecraft.world.level.chunk.LevelChunk chunk = l.getChunk(x, z);
                chunk.fillBiomesFromNoise((qx, qy, qz, s) -> {
                    double dx = (qx << 2) + 2 - c.getX(), dz = (qz << 2) + 2 - c.getZ();
                    double wobble = r * 0.1 * Math.sin(Math.atan2(dz, dx) * 5 + c.getX());
                    return Math.sqrt(dx * dx + dz * dz) < r + wobble ? biome.get() : chunk.getNoiseBiome(qx, qy, qz);
                }, sampler);
                chunk.setUnsaved(true);
                changed.add(chunk);
                done.add(id);
            }
        }
        if (!changed.isEmpty()) l.getChunkSource().chunkMap.resendBiomesForChunks(changed);
        job.putLongArray("Done", done.stream().mapToLong(Long::longValue).toArray());
        return all;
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
        // paint a structure's biome over its area, chunk by chunk as they load
        for (CompoundTag job : new ArrayList<>(d.paint)) {
            if (paint(l, job)) d.paint.remove(job);
            d.setDirty();
        }
        // find the bells their markers point at, once everything around them is loaded
        for (BlockPos at : new ArrayList<>(d.bellMarkers)) {
            if (!l.hasChunksAt(at.offset(-2, -2, -2), at.offset(2, 2, 2))) continue;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2))) {
                if (l.getBlockState(p).is(Blocks.BELL)) {
                    d.bells.add(p.immutable());
                    break;
                }
            }
            d.bellMarkers.remove(at);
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
