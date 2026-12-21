package com.example.utilitypack.item;

import com.example.utilitypack.entity.LancerBike;
import com.example.utilitypack.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Puts Lancer's bike down where you click. */
public class LancerBikeItem extends Item {
    public LancerBikeItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel l)) return InteractionResult.SUCCESS;
        BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
        LancerBike b = ModEntities.LANCER_BIKE.get().create(l);
        if (b == null) return InteractionResult.FAIL;
        float yaw = ctx.getPlayer() == null ? 0 : ctx.getPlayer().getYRot();
        b.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        if (!l.noCollision(b, b.getBoundingBox())) return InteractionResult.FAIL;
        l.addFreshEntity(b);
        if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
