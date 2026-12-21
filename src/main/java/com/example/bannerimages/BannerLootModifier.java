package com.example.bannerimages;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;

/**
 * Vanilla's banner loot table only copies patterns and the name, so a broken banner would
 * lose its image. This copies the image id onto the dropped banner (works for explosions,
 * pistons, water etc. too, since all of them go through loot tables).
 */
public class BannerLootModifier extends LootModifier {
    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> REGISTER =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, BannerImages.MODID);

    public static final Supplier<Codec<BannerLootModifier>> CODEC = Suppliers.memoize(() ->
            RecordCodecBuilder.create(inst -> codecStart(inst).apply(inst, BannerLootModifier::new)));

    static {
        REGISTER.register("banner_images", CODEC);
    }

    public BannerLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @NotNull
    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        BlockEntity be = context.getParamOrNull(LootContextParams.BLOCK_ENTITY);
        if (be instanceof net.minecraft.world.level.block.entity.BedBlockEntity) {
            String id = BedData.idAt(context.getLevel(), be.getBlockPos());
            if (!id.isEmpty()) {
                for (ItemStack stack : loot) {
                    if (stack.getItem() instanceof net.minecraft.world.item.BedItem) BedData.apply(stack, id);
                }
            }
            return loot;
        }
        if (be instanceof BannerBlockEntity) {
            String id = be.getPersistentData().getString(BannerData.KEY);
            if (!id.isEmpty()) {
                for (ItemStack stack : loot) {
                    if (stack.getItem() instanceof BannerItem) {
                        BannerData.apply(stack, id);
                    }
                }
            }
        }
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
