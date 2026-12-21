package com.example.utilitypack.recipe;

import com.example.utilitypack.item.ModArmorMaterial;
import com.example.utilitypack.registry.ModRecipes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Put a damaged vanilla tool or armor piece (or amethyst armor) in a crafting grid with some of what
 * it's made of: each piece of material repairs 1/N of it, where N is how many it takes to craft
 * (so a full crafting's worth is a full repair). Netherite gear takes netherite ingots: 1 = full.
 */
public class MaterialRepairRecipe extends CustomRecipe {
    public MaterialRepairRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    /** How many of the material it takes to make one, or 0 if this isn't something we repair. */
    static int cost(Item item) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        boolean ok = id != null && id.getNamespace().equals("minecraft")
                || item instanceof ArmorItem a && a.getMaterial() == ModArmorMaterial.AMETHYST;
        if (!ok) return 0;
        if (item instanceof ArmorItem a) {
            if (a.getMaterial() == ArmorMaterials.NETHERITE) return 1;
            return switch (a.getType()) {
                case HELMET -> 5;
                case CHESTPLATE -> 8;
                case LEGGINGS -> 7;
                case BOOTS -> 4;
            };
        }
        if (item instanceof TieredItem t) {
            if (t.getTier() == Tiers.NETHERITE) return 1;
            if (item instanceof SwordItem) return 2;
            if (item instanceof PickaxeItem || item instanceof AxeItem) return 3;
            if (item instanceof HoeItem) return 2;
            if (item instanceof ShovelItem) return 1;
        }
        return 0;
    }

    static Ingredient material(Item item) {
        if (item instanceof ArmorItem a) return a.getMaterial().getRepairIngredient();
        if (item instanceof TieredItem t) return t.getTier().getRepairIngredient();
        return Ingredient.EMPTY;
    }

    private record Found(ItemStack gear, int materials) {}

    private static Found find(CraftingContainer grid) {
        ItemStack gear = ItemStack.EMPTY;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack s = grid.getItem(i);
            if (s.isEmpty() || !s.isDamageableItem() || cost(s.getItem()) == 0) continue;
            if (!gear.isEmpty()) return null; // only one piece at a time
            gear = s;
        }
        if (gear.isEmpty() || !gear.isDamaged()) return null;
        Ingredient mat = material(gear.getItem());
        if (mat.isEmpty()) return null;
        int n = 0;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack s = grid.getItem(i);
            if (s.isEmpty() || s == gear) continue;
            if (!mat.test(s)) return null; // anything else in the grid: no recipe
            n++;
        }
        return n == 0 ? null : new Found(gear, n);
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        return find(grid) != null;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        Found f = find(grid);
        if (f == null) return ItemStack.EMPTY;
        ItemStack out = f.gear().copy();
        out.setCount(1);
        int per = (int) Math.ceil(out.getMaxDamage() / (double) cost(out.getItem()));
        out.setDamageValue(Math.max(0, out.getDamageValue() - per * f.materials()));
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int w, int h) {
        return w * h >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.MATERIAL_REPAIR.get();
    }
}
