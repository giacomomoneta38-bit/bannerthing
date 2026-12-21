package com.example.utilitypack.module;

import com.example.utilitypack.entity.MimicKnight;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One Mimic Knight every 7 Minecraft days, for a random player, never more than one at a time. */
public class MimicKnights {
    public static final long PERIOD = 7L * 24000L;

    static final class Data extends SavedData {
        long lastDay = -1;
        UUID active;

        static Data load(CompoundTag t) {
            Data d = new Data();
            d.lastDay = t.getLong("LastDay");
            if (t.hasUUID("Active")) d.active = t.getUUID("Active");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag t) {
            t.putLong("LastDay", lastDay);
            if (active != null) t.putUUID("Active", active);
            return t;
        }
    }

    private static Data data(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, "utilitypack_mimic");
    }

    private static boolean alive(MinecraftServer s, UUID id) {
        if (id == null) return false;
        for (ServerLevel l : s.getAllLevels()) {
            Entity e = l.getEntity(id);
            if (e != null && e.isAlive()) return true;
        }
        return false;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer s = event.getServer();
        if (s.overworld().getGameTime() % 200 != 0) return;
        Data d = data(s);
        long day = s.overworld().getDayTime() / 24000L;
        if (d.lastDay < 0) {
            d.lastDay = day; // the clock starts the first time the mod sees this world
            d.setDirty();
            return;
        }
        if (day - d.lastDay < 7) return;
        if (alive(s, d.active)) return; // only one at a time; the next waits for this one to die
        List<ServerPlayer> pool = new ArrayList<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL || p.gameMode.getGameModeForPlayer() == GameType.ADVENTURE) pool.add(p);
        }
        if (pool.isEmpty()) return;
        ServerPlayer target = pool.get(s.overworld().random.nextInt(pool.size()));
        MimicKnight m = summon(target);
        if (m != null) {
            d.active = m.getUUID();
            d.lastDay = day;
            d.setDirty();
        }
    }

    /** Puts a Mimic Knight 12-20 blocks from the player. */
    public static MimicKnight summon(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        Vec3 at = null;
        for (int tries = 0; tries < 20 && at == null; tries++) {
            double a = l.random.nextDouble() * Math.PI * 2, r = 12 + l.random.nextDouble() * 8;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * r), z = (int) Math.floor(p.getZ() + Math.sin(a) * r);
            int y;
            if (l.dimensionType().hasCeiling()) {
                y = (int) p.getY();
                BlockPos bp = new BlockPos(x, y, z);
                if (!l.getBlockState(bp).isAir() || !l.getBlockState(bp.above()).isAir()) continue;
            } else {
                y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(y - p.getY()) > 12) continue;
            }
            at = new Vec3(x + 0.5, y, z + 0.5);
        }
        if (at == null) at = p.position().add(p.getLookAngle().multiply(-6, 0, -6));
        MimicKnight m = MimicKnight.spawnFor(p, at);
        if (m == null) return null;
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, at.x, at.y + 1, at.z, 40, 0.4, 0.9, 0.4, 0.02);
        l.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 2f, 0.6f);
        p.displayClientMessage(Component.literal("Something wearing your face has found you.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), false);
        p.playNotifySound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.HOSTILE, 1f, 0.6f);
        Data d = data(p.server);
        d.active = m.getUUID();
        d.setDirty();
        return m;
    }

    /** +25% from a Mimic Knight against anyone who isn't its original (projectiles included). */
    @SubscribeEvent
    public void onHurt(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof MimicKnight m && !m.isOwner(event.getEntity())) {
            event.setAmount(event.getAmount() * 1.25f);
        }
    }

    public static void clearActive(MinecraftServer s) {
        Data d = data(s);
        d.active = null;
        d.setDirty();
    }
}
