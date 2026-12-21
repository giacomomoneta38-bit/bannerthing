package com.example.utilitypack.registry;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.recipe.MaterialRepairRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, UtilityPack.MODID);

    public static final RegistryObject<SimpleCraftingRecipeSerializer<MaterialRepairRecipe>> MATERIAL_REPAIR =
            SERIALIZERS.register("material_repair", () -> new SimpleCraftingRecipeSerializer<>(MaterialRepairRecipe::new));

    private ModRecipes() {}
}
