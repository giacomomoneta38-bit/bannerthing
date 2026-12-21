package com.example.utilitypack.gravity;

import com.example.utilitypack.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class GravityDisrupterBlockEntity extends BlockEntity implements MenuProvider {
    public static final int RADIUS = 12;
    /** Fuel lasts this many times less than in a furnace. */
    public static final float BURN_RATE = 3.5f;
    /** Every loaded disrupter on the client (to draw bubbles and know where walls are sticky). */
    public static final Set<GravityDisrupterBlockEntity> CLIENT = ConcurrentHashMap.newKeySet();

    public final SimpleContainer items = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return ForgeHooks.getBurnTime(stack, RecipeType.SMELTING) > 0;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            GravityDisrupterBlockEntity.this.setChanged();
        }
    };
    boolean enabled;
    int burn, burnTotal;
    /** Client: bubble size 0..1, eased. */
    public float grow, prevGrow;

    final ContainerData data = new ContainerData() {
        @Override
        public int get(int i) {
            return switch (i) {
                case 0 -> burn;
                case 1 -> burnTotal;
                default -> enabled ? 1 : 0;
            };
        }

        @Override
        public void set(int i, int v) {
            switch (i) {
                case 0 -> burn = v;
                case 1 -> burnTotal = v;
                default -> enabled = v != 0;
            }
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public GravityDisrupterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GRAVITY_DISRUPTER_ENTITY.get(), pos, state);
    }

    public boolean active() {
        return getBlockState().getValue(GravityDisrupterBlock.ACTIVE);
    }

    public void toggle() {
        enabled = !enabled;
        setChanged();
        if (level != null) level.playSound(null, worldPosition, enabled ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 1.2f);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GravityDisrupterBlockEntity be) {
        if (be.burn > 0) be.burn--;
        if (be.enabled && be.burn <= 0) {
            ItemStack fuel = be.items.getItem(0);
            int t = ForgeHooks.getBurnTime(fuel, RecipeType.SMELTING);
            if (t > 0) {
                be.burn = be.burnTotal = Math.max(1, Math.round(t / BURN_RATE));
                ItemStack rest = fuel.getCraftingRemainingItem();
                fuel.shrink(1);
                if (fuel.isEmpty() && !rest.isEmpty()) be.items.setItem(0, rest);
                be.setChanged();
            }
        }
        boolean on = be.enabled && be.burn > 0;
        if (on != state.getValue(GravityDisrupterBlock.ACTIVE)) {
            level.setBlock(pos, state.setValue(GravityDisrupterBlock.ACTIVE, on), 3);
            level.playSound(null, pos, on ? SoundEvents.RESPAWN_ANCHOR_CHARGE : SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), SoundSource.BLOCKS, 1f, 1f);
        }
        if (on && level.getGameTime() % 80 == 0) level.playSound(null, pos, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.6f, 0.6f);
    }

    /** Client tick: ease the bubble in and out. */
    public void clientTick() {
        prevGrow = grow;
        float want = active() ? 1f : 0f;
        grow += Math.max(-0.04f, Math.min(0.025f, want - grow));
    }

    public double radiusNow(float partial) {
        float g = prevGrow + (grow - prevGrow) * partial;
        float e = 1 - (1 - g) * (1 - g) * (1 - g); // ease out
        return RADIUS * e;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide()) CLIENT.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        CLIENT.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        CLIENT.remove(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("item", items.getItem(0).save(new CompoundTag()));
        tag.putBoolean("enabled", enabled);
        tag.putInt("burn", burn);
        tag.putInt("burnTotal", burnTotal);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.setItem(0, ItemStack.of(tag.getCompound("item")));
        enabled = tag.getBoolean("enabled");
        burn = tag.getInt("burn");
        burnTotal = tag.getInt("burnTotal");
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(RADIUS + 1);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.utilitypack.gravity_disrupter");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new GravityDisrupterMenu(id, inv, items, data, worldPosition);
    }
}
