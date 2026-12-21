package com.example.utilitypack.registry;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.gravity.GravityDisrupterMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, UtilityPack.MODID);

    public static final RegistryObject<MenuType<GravityDisrupterMenu>> GRAVITY_DISRUPTER =
            MENUS.register("gravity_disrupter", () -> IForgeMenuType.create(GravityDisrupterMenu::new));

    private ModMenus() {}
}
