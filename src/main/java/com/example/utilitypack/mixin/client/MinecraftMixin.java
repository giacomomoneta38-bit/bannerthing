package com.example.utilitypack.mixin.client;

import com.example.utilitypack.client.CyberClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Kiroshi scan: outline scanned entities through walls, for this player only. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void utilitypack$scanGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (CyberClient.scanned(entity) || com.example.utilitypack.client.XrayClient.sees(entity)) cir.setReturnValue(true);
    }
}
