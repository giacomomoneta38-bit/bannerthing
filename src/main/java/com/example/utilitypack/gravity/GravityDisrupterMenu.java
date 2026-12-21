package com.example.utilitypack.gravity;

import com.example.utilitypack.registry.ModBlocks;
import com.example.utilitypack.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.ForgeHooks;

public class GravityDisrupterMenu extends AbstractContainerMenu {
    private final Container fuel;
    private final ContainerData data;
    private final BlockPos pos;

    /** Client side. */
    public GravityDisrupterMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, new SimpleContainer(1), new SimpleContainerData(3), buf.readBlockPos());
    }

    public GravityDisrupterMenu(int id, Inventory inv, Container fuel, ContainerData data, BlockPos pos) {
        super(ModMenus.GRAVITY_DISRUPTER.get(), id);
        this.fuel = fuel;
        this.data = data;
        this.pos = pos;
        addSlot(new Slot(fuel, 0, 80, 47) {
            @Override
            public boolean mayPlace(ItemStack s) {
                return ForgeHooks.getBurnTime(s, RecipeType.SMELTING) > 0;
            }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 142));
        addDataSlots(data);
    }

    public int burn() {
        return data.get(0);
    }

    public int burnTotal() {
        return data.get(1);
    }

    public boolean enabled() {
        return data.get(2) != 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == 0 && player.level().getBlockEntity(pos) instanceof GravityDisrupterBlockEntity be) {
            be.toggle();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem(), copy = s.copy();
        if (index == 0) {
            if (!moveItemStackTo(s, 1, 37, true)) return ItemStack.EMPTY;
        } else if (ForgeHooks.getBurnTime(s, RecipeType.SMELTING) > 0) {
            if (!moveItemStackTo(s, 0, 1, false)) return ItemStack.EMPTY;
        } else return ItemStack.EMPTY;
        if (s.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(pos).is(ModBlocks.GRAVITY_DISRUPTER.get()) && player.distanceToSqr(pos.getCenter()) < 64;
    }
}
