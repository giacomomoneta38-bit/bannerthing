package com.example.utilitypack.module;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.core.ChopProgress;
import com.example.utilitypack.core.Saplings;
import com.example.utilitypack.core.TreeScan;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Hold sneak and mine a log: the whole tree comes down after the time it would take to
 * mine every log one by one, and a sapling is planted where it stood.
 *
 * How it works without a client mod: the client is given a hidden, very strong Mining
 * Fatigue while the chop runs, so it can never finish breaking the log by itself. The
 * server keeps its own timer, shows the crack animation, and fells the tree when the
 * timer ends.
 */
public class TreeChopper {
    /** Mining Fatigue amplifier >= 3 multiplies the client's mining speed by 0.00081. */
    private static final int FATIGUE_AMPLIFIER = 3;
    private static final int FAKE_ID_BASE = -1_000_000;
    private static final int LOOK_GRACE_TICKS = 10;

    private static final Map<UUID, Chop> ACTIVE = new HashMap<>();

    private static final class Chop {
        final ServerLevel level;
        final BlockPos start;
        final Block logBlock;
        final ChopProgress progress;
        final int logCount;
        int lastStage = -1;
        int missTicks = 0;

        Chop(ServerLevel level, BlockPos start, Block logBlock, ChopProgress progress, int logCount) {
            this.level = level;
            this.start = start;
            this.logBlock = logBlock;
            this.progress = progress;
            this.logCount = logCount;
        }
    }

    // ---------------------------------------------------------------- events

    @SubscribeEvent
    public void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        switch (event.getAction()) {
            case START -> {
                if (tryStart(player, event.getPos())) {
                    // stop vanilla's own (fatigued, never-finishing) mining on the server
                    event.setCanceled(true);
                }
            }
            case ABORT -> cancel(player);
            default -> { }
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide()) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        Chop c = ACTIVE.get(player.getUUID());
        if (c == null) return;

        if (!player.isAlive() || !player.isShiftKeyDown() || player.serverLevel() != c.level
                || !c.level.getBlockState(c.start).is(c.logBlock)
                || player.distanceToSqr(c.start.getX() + 0.5, c.start.getY() + 0.5, c.start.getZ() + 0.5) > 100.0) {
            cancel(player);
            return;
        }

        // Still looking at the log? (ABORT normally tells us, this is the safety net.)
        HitResult hit = player.pick(8.0, 1.0F, false);
        if (hit instanceof BlockHitResult bhr && bhr.getBlockPos().equals(c.start)) {
            c.missTicks = 0;
        } else if (++c.missTicks > LOOK_GRACE_TICKS) {
            cancel(player);
            return;
        }

        keepFatigue(player);
        c.progress.tick();

        int stage = c.progress.stage();
        if (stage != c.lastStage) {
            c.lastStage = stage;
            c.level.destroyBlockProgress(fakeId(player), c.start, stage);
        }
        if (UtilityConfig.showProgress() && c.progress.elapsed() % 4 == 0) {
            player.displayClientMessage(Component.literal("Chopping tree: " + c.progress.percent() + "%  ("
                    + c.logCount + " logs)"), true);
        }

        if (c.progress.done()) {
            ACTIVE.remove(player.getUUID());
            c.level.destroyBlockProgress(fakeId(player), c.start, -1);
            removeFatigue(player);
            fell(player, c);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) cancel(player);
    }

    @SubscribeEvent
    public void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) cancel(player);
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) cancel(player);
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        ACTIVE.clear();
    }

    // ---------------------------------------------------------------- start / cancel

    private boolean tryStart(ServerPlayer player, BlockPos pos) {
        if (!UtilityConfig.chopperEnabled()) return false;
        if (!player.isShiftKeyDown()) return false;
        if (player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) return false;

        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.LOGS)) return false;
        if (UtilityConfig.requireAxe() && !(player.getMainHandItem().getItem() instanceof AxeItem)) return false;

        // drop any older chop first so its fatigue doesn't skew the timing below
        cancel(player);

        Block logBlock = state.getBlock();
        TreeScan.Result tree = scan(level, pos, logBlock);
        if (tree.logs().size() < 2 || tree.naturalLeaves() < UtilityConfig.minNaturalLeaves()) return false;

        // Time = what vanilla would take to mine each log with this player's tool, right now.
        float[] perLog = new float[tree.logs().size()];
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 0; i < perLog.length; i++) {
            TreeScan.Pos p = tree.logs().get(i);
            m.set(p.x(), p.y(), p.z());
            perLog[i] = level.getBlockState(m).getDestroyProgress(player, level, m);
        }
        int total = ChopProgress.totalTicks(perLog, UtilityConfig.maxTicks());

        Chop chop = new Chop(level, pos.immutable(), logBlock, new ChopProgress(total), tree.logs().size());
        ACTIVE.put(player.getUUID(), chop);
        keepFatigue(player);
        return true;
    }

    private static void cancel(ServerPlayer player) {
        Chop c = ACTIVE.remove(player.getUUID());
        if (c == null) return;
        c.level.destroyBlockProgress(fakeId(player), c.start, -1);
        removeFatigue(player);
    }

    private static int fakeId(ServerPlayer player) {
        // vanilla never sends a crack overlay to the player who owns the id, so use a made-up one
        return FAKE_ID_BASE - player.getId();
    }

    // ---------------------------------------------------------------- hidden fatigue

    private static void keepFatigue(ServerPlayer player) {
        MobEffectInstance cur = player.getEffect(MobEffects.DIG_SLOWDOWN);
        if (cur == null || cur.getAmplifier() < FATIGUE_AMPLIFIER || cur.getDuration() < 20) {
            player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, FATIGUE_AMPLIFIER, true, false, false));
        }
    }

    private static void removeFatigue(ServerPlayer player) {
        MobEffectInstance cur = player.getEffect(MobEffects.DIG_SLOWDOWN);
        if (cur != null && cur.getAmplifier() == FATIGUE_AMPLIFIER && cur.isAmbient()
                && !cur.isVisible() && !cur.showIcon()) {
            player.removeEffect(MobEffects.DIG_SLOWDOWN);
        }
    }

    // ---------------------------------------------------------------- scanning

    private static TreeScan.Result scan(ServerLevel level, BlockPos start, Block logBlock) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        TreeScan.Probe probe = new TreeScan.Probe() {
            @Override
            public boolean isLog(int x, int y, int z) {
                m.set(x, y, z);
                return level.hasChunkAt(m) && level.getBlockState(m).is(logBlock);
            }

            @Override
            public boolean isNaturalLeaf(int x, int y, int z) {
                m.set(x, y, z);
                if (!level.hasChunkAt(m)) return false;
                BlockState s = level.getBlockState(m);
                return s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT);
            }
        };
        return TreeScan.scan(start.getX(), start.getY(), start.getZ(), probe,
                UtilityConfig.maxLogs(), UtilityConfig.maxRadius());
    }

    // ---------------------------------------------------------------- felling

    private static void fell(ServerPlayer player, Chop c) {
        ServerLevel level = c.level;
        if (!level.getBlockState(c.start).is(c.logBlock)) return;

        TreeScan.Result tree = scan(level, c.start, c.logBlock);
        List<BlockPos> order = new ArrayList<>();
        for (TreeScan.Pos p : tree.logs()) order.add(new BlockPos(p.x(), p.y(), p.z()));
        order.sort((a, b) -> Integer.compare(b.getY(), a.getY()));

        boolean hadTool = !player.getMainHandItem().isEmpty();
        List<BlockPos> felled = new ArrayList<>();
        for (BlockPos p : order) {
            if (!level.getBlockState(p).is(c.logBlock)) continue;
            if (player.gameMode.destroyBlock(p)) felled.add(p);
            // stop when the tool breaks, just like mining by hand would
            if (hadTool && player.getMainHandItem().isEmpty()) break;
        }

        if (UtilityConfig.replant() && !felled.isEmpty()) replant(level, player, felled, c.logBlock);
        if (UtilityConfig.showProgress()) {
            player.displayClientMessage(Component.literal("Chopped " + felled.size() + " logs"), true);
        }
    }

    private static void replant(ServerLevel level, ServerPlayer player, List<BlockPos> felled, Block logBlock) {
        Block sapling = saplingFor(logBlock);
        if (sapling == null) return;

        int minY = Integer.MAX_VALUE;
        for (BlockPos p : felled) minY = Math.min(minY, p.getY());

        for (BlockPos p : felled) {
            if (p.getY() > minY + 1) continue;
            if (!level.getBlockState(p).isAir()) continue;
            if (!level.getBlockState(p.below()).is(BlockTags.DIRT)) continue;
            BlockState plant = sapling.defaultBlockState();
            if (!plant.canSurvive(level, p)) continue;
            if (UtilityConfig.replantNeedsSapling() && !takeFromInventory(player, sapling.asItem())) continue;
            level.setBlock(p, plant, 3);
        }
    }

    private static Block saplingFor(Block logBlock) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(logBlock);
        String path = Saplings.saplingPathFor(key.getPath());
        if (path == null) return null;
        return BuiltInRegistries.BLOCK.getOptional(new ResourceLocation(key.getNamespace(), path))
                .filter(b -> b instanceof BushBlock)
                .orElse(null);
    }

    private static boolean takeFromInventory(ServerPlayer player, Item item) {
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(item)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }
}
