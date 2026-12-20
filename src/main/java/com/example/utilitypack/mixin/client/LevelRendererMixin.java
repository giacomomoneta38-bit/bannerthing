package com.example.utilitypack.mixin.client;

import com.example.utilitypack.client.ClientTimeSlow;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A slowed entity only moves every few ticks; draw it with a stretched partial tick so it glides
 * across the whole gap instead of jumping and then waiting.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Unique
    private static boolean utilitypack$inside;

    @Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true)
    private void utilitypack$stretch(Entity entity, double camX, double camY, double camZ, float partialTick,
                                     PoseStack poseStack, MultiBufferSource buffers, CallbackInfo ci) {
        if (utilitypack$inside) return;
        float stretched = ClientTimeSlow.partial(entity, partialTick);
        if (stretched == partialTick) return;
        utilitypack$inside = true;
        try {
            ((LevelRendererInvoker) (Object) this).utilitypack$renderEntity(entity, camX, camY, camZ, stretched, poseStack, buffers);
        } finally {
            utilitypack$inside = false;
        }
        ci.cancel();
    }
}
