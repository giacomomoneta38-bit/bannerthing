package com.example.utilitypack.mixin;

import com.example.utilitypack.module.TimeSlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skips ticks of entities inside a Sandevistan field. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void utilitypack$slowTime(Entity entity, CallbackInfo ci) {
        if (TimeSlow.shouldSkip((ServerLevel) (Object) this, entity)) ci.cancel();
    }
}
