package com.example.utilitypack.mixin.client;

import com.example.utilitypack.client.ClientTimeSlow;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Particles slow down too while you're inside a field (rain splashes, smoke, sparks...). */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void utilitypack$slowParticles(CallbackInfo ci) {
        if (ClientTimeSlow.skipParticles()) ci.cancel();
    }

    // Forge's render overload (with the Frustum). Optional: if it ever changes, particles just move in steps.
    @ModifyVariable(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/culling/Frustum;)V",
            at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private float utilitypack$smoothParticles(float partialTick) {
        return ClientTimeSlow.particlePartial(partialTick);
    }
}
