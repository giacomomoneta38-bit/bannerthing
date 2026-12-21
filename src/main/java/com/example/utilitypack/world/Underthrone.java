package com.example.utilitypack.world;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.entity.FirstSovereign;
import com.example.utilitypack.registry.ModBlocks;
import com.example.utilitypack.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/** The Underthrone: the First Sovereign's hall, reached from the altar in the Deepworks. */
public final class Underthrone {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(UtilityPack.MODID, "underthrone"));
    private static final ResourceLocation ARENA = new ResourceLocation(UtilityPack.MODID, "underthrone_arena");
    /** Where the arena template's corner goes. */
    public static final BlockPos ORIGIN = new BlockPos(-35, 60, -50);
    public static final BlockPos SEAT = ORIGIN.offset(35, 12, 6);
    public static final Vec3 ARRIVAL = Vec3.atBottomCenterOf(ORIGIN.offset(35, 4, 96));
    public static final BlockPos HOME_ALTAR = ORIGIN.offset(35, 4, 98);

    private Underthrone() {}

    static final class Data extends SavedData {
        boolean built;

        static Data load(CompoundTag t) {
            Data d = new Data();
            d.built = t.getBoolean("Built");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            t.putBoolean("Built", built);
            return t;
        }
    }

    public static boolean is(Level l) {
        return l.dimension() == LEVEL;
    }

    public static void descend(ServerPlayer p, BlockPos altar) {
        ServerLevel under = p.server.getLevel(LEVEL);
        if (under == null) {
            p.displayClientMessage(Component.literal("The way down is closed (dimension missing).").withStyle(ChatFormatting.RED), true);
            return;
        }
        Data d = under.getDataStorage().computeIfAbsent(Data::load, Data::new, "utilitypack_underthrone");
        if (!d.built) {
            Optional<StructureTemplate> tpl = under.getStructureManager().get(ARENA);
            if (tpl.isEmpty()) return;
            tpl.get().placeInWorld(under, ORIGIN, ORIGIN, new StructurePlaceSettings(), under.random, 2);
            under.setBlock(HOME_ALTAR, ModBlocks.SOVEREIGN_ALTAR.get().defaultBlockState(), 3);
            d.built = true;
            d.setDirty();
        }
        // the Sovereign waits on his throne whenever nobody has beaten him... or whenever he has returned
        List<FirstSovereign> bosses = under.getEntitiesOfClass(FirstSovereign.class, new net.minecraft.world.phys.AABB(ORIGIN).inflate(150));
        if (bosses.isEmpty()) {
            FirstSovereign boss = ModEntities.FIRST_SOVEREIGN.get().create(under);
            if (boss != null) {
                boss.moveTo(SEAT.getX() + 0.5, SEAT.getY(), SEAT.getZ() + 0.5, 0f, 0f);
                boss.setHome(SEAT);
                under.addFreshEntity(boss);
            }
        }
        ServerLevel from = p.serverLevel();
        from.playSound(null, altar, SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), SoundSource.BLOCKS, 1.5f, 0.5f);
        // everyone close by goes down together
        for (ServerPlayer o : from.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(6))) send(o, under);
    }

    private static void send(ServerPlayer p, ServerLevel under) {
        CompoundTag pd = p.getPersistentData();
        if (!is(p.level())) {
            CompoundTag back = new CompoundTag();
            back.putString("Dim", p.level().dimension().location().toString());
            back.putDouble("X", p.getX());
            back.putDouble("Y", p.getY());
            back.putDouble("Z", p.getZ());
            pd.put("utilitypack_return", back);
        }
        p.teleportTo(under, ARRIVAL.x, ARRIVAL.y, ARRIVAL.z, 180f, 0f);
        p.displayClientMessage(Component.literal("The Underthrone").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
        under.playSound(null, ARRIVAL.x, ARRIVAL.y, ARRIVAL.z, SoundEvents.AMBIENT_BASALT_DELTAS_MOOD.get(), SoundSource.AMBIENT, 2f, 0.6f);
    }

    public static void leave(ServerPlayer p) {
        CompoundTag back = p.getPersistentData().getCompound("utilitypack_return");
        ServerLevel to = null;
        if (back.contains("Dim")) {
            to = p.server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(back.getString("Dim"))));
        }
        if (to == null) {
            to = p.server.overworld();
            BlockPos s = to.getSharedSpawnPos();
            p.teleportTo(to, s.getX() + 0.5, s.getY(), s.getZ() + 0.5, p.getYRot(), 0);
            return;
        }
        // step back from the altar so you don't land on it
        p.teleportTo(to, back.getDouble("X"), back.getDouble("Y") + 0.5, back.getDouble("Z") + 1.5, p.getYRot(), 0);
    }

    public static boolean inside(Player p) {
        return is(p.level());
    }
}
