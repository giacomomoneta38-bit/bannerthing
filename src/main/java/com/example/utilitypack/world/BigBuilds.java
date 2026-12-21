package com.example.utilitypack.world;

import com.example.utilitypack.UtilityPack;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Structures too big for normal world generation (Hometown is ~300 x 330 blocks). Worldgen only drops
 * a marker; this then builds the real thing tile by tile (48 x 48) as the chunks under each tile load:
 * it clears the space above the tile's ground, fills under it so nothing floats, then places it.
 */
public class BigBuilds {
    private static final ResourceLocation MANIFEST = new ResourceLocation(UtilityPack.MODID, "hometown_manifest.json");

    private record Tile(String name, int x, int z, int w, int d, int[] ground) {}

    private static List<Tile> tiles;
    private static int sizeY, centerX, centerY, centerZ;

    static final class Data extends SavedData {
        final List<CompoundTag> jobs = new ArrayList<>();

        static Data load(CompoundTag t) {
            Data d = new Data();
            for (Tag e : t.getList("Jobs", Tag.TAG_COMPOUND)) d.jobs.add((CompoundTag) e);
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            ListTag l = new ListTag();
            l.addAll(jobs);
            t.put("Jobs", l);
            return t;
        }

        static Data get(ServerLevel l) {
            return l.getDataStorage().computeIfAbsent(Data::load, Data::new, "utilitypack_bigbuilds");
        }
    }

    private static boolean loadManifest(ServerLevel l) {
        if (tiles != null) return true;
        try {
            var res = l.getServer().getResourceManager().getResource(MANIFEST);
            if (res.isEmpty()) return false;
            try (Reader r = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                sizeY = o.getAsJsonArray("size").get(1).getAsInt();
                JsonArray c = o.getAsJsonArray("center");
                centerX = c.get(0).getAsInt();
                centerY = c.get(1).getAsInt();
                centerZ = c.get(2).getAsInt();
                List<Tile> list = new ArrayList<>();
                for (var e : o.getAsJsonArray("tiles")) {
                    JsonObject t = e.getAsJsonObject();
                    JsonArray g = t.getAsJsonArray("ground");
                    int[] ground = new int[g.size()];
                    for (int i = 0; i < ground.length; i++) ground[i] = g.get(i).getAsInt();
                    list.add(new Tile(t.get("name").getAsString(), t.get("x").getAsInt(), t.get("z").getAsInt(),
                            t.get("w").getAsInt(), t.get("d").getAsInt(), ground));
                }
                tiles = list;
            }
            return true;
        } catch (Exception ex) {
            UtilityPack.LOGGER.error("Couldn't read the Hometown manifest", ex);
            return false;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel l) || !(event.getEntity() instanceof ArmorStand a)) return;
        if (!a.getTags().contains("utilitypack_hometown_big")) return;
        event.setCanceled(true);
        BlockPos m = a.blockPosition();
        CompoundTag job = new CompoundTag();
        job.putLong("Marker", m.asLong());
        job.putIntArray("Done", new int[0]);
        Data d = Data.get(l);
        d.jobs.add(job);
        d.setDirty();
        // and the biome to go with it
        Lore.addPaint(l, m, "hometown", 175);
    }

    @SubscribeEvent
    public void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel l) || l.getGameTime() % 10 != 0) return;
        Data d = l.getDataStorage().get(Data::load, "utilitypack_bigbuilds");
        if (d == null || d.jobs.isEmpty() || !loadManifest(l)) return;
        for (CompoundTag job : new ArrayList<>(d.jobs)) {
            BlockPos m = BlockPos.of(job.getLong("Marker"));
            // the marker sits one above the ground at the town's centre
            BlockPos origin = m.offset(-centerX, -1 - centerY, -centerZ);
            Set<Integer> done = new HashSet<>();
            for (int i : job.getIntArray("Done")) done.add(i);
            for (int i = 0; i < tiles.size(); i++) {
                if (done.contains(i)) continue;
                Tile t = tiles.get(i);
                if (!loaded(l, origin, t)) continue;
                place(l, origin, t);
                done.add(i);
                job.putIntArray("Done", done.stream().mapToInt(Integer::intValue).toArray());
                d.setDirty();
                break; // one tile per pass keeps it smooth
            }
            if (done.size() >= tiles.size()) {
                d.jobs.remove(job);
                d.setDirty();
            }
        }
    }

    private static boolean loaded(ServerLevel l, BlockPos origin, Tile t) {
        int x0 = (origin.getX() + t.x() - 1) >> 4, x1 = (origin.getX() + t.x() + t.w()) >> 4;
        int z0 = (origin.getZ() + t.z() - 1) >> 4, z1 = (origin.getZ() + t.z() + t.d()) >> 4;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (!l.hasChunk(x, z)) return false;
        return true;
    }

    private static void place(ServerLevel l, BlockPos origin, Tile t) {
        Optional<StructureTemplate> tpl = l.getStructureManager().get(new ResourceLocation(UtilityPack.MODID, "hometown/" + t.name()));
        if (tpl.isEmpty()) return;
        BlockState air = Blocks.AIR.defaultBlockState(), dirt = Blocks.DIRT.defaultBlockState(), stone = Blocks.STONE.defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = origin.getY() + sizeY + 6;
        for (int z = 0; z < t.d(); z++) {
            for (int x = 0; x < t.w(); x++) {
                int wx = origin.getX() + t.x() + x, wz = origin.getZ() + t.z() + z;
                int g = origin.getY() + t.ground()[z * t.w() + x];
                // clear whatever the world had above this column's ground
                for (int y = g + 1; y <= top; y++) {
                    p.set(wx, y, wz);
                    if (!l.getBlockState(p).isAir()) l.setBlock(p, air, 2);
                }
                // and hold it up from below: the tile carries 5 blocks of ground, fill under that
                for (int y = g - 6, n = 0; n < 40 && y > l.getMinBuildHeight(); y--, n++) {
                    p.set(wx, y, wz);
                    BlockState s = l.getBlockState(p);
                    if (!s.isAir() && !s.canBeReplaced() && s.getFluidState().isEmpty()) break;
                    l.setBlock(p, n < 3 ? dirt : stone, 2);
                }
            }
        }
        BlockPos at = origin.offset(t.x(), 0, t.z());
        tpl.get().placeInWorld(l, at, at, new StructurePlaceSettings(), l.random, 2);
    }
}
