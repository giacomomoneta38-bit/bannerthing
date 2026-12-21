package com.example.utilitypack.mixin.client;

import com.example.utilitypack.client.GravityClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gravity Disrupter: on a wall or ceiling, the mouse turns your view relative to that surface. */
@Mixin(Entity.class)
public abstract class EntityTurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void utilitypack$gravityTurn(double dYaw, double dPitch, CallbackInfo ci) {
        if ((Object) this == Minecraft.getInstance().player && GravityClient.turn(dYaw, dPitch)) ci.cancel();
    }
}
