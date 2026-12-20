package com.example.utilitypack.mixin.client;

import com.example.utilitypack.client.ClientTimeSlow;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client-simulated things (arrows, items...) inside a field skip the same share of ticks as on the server. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void utilitypack$slowTime(Entity entity, CallbackInfo ci) {
        if (ClientTimeSlow.shouldSkip(entity)) ci.cancel();
    }
}
