package com.example.utilitypack.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LevelRenderer.class)
public interface LevelRendererInvoker {
    @Invoker("renderEntity")
    void utilitypack$renderEntity(Entity entity, double camX, double camY, double camZ, float partialTick,
                                  PoseStack poseStack, MultiBufferSource buffers);
}
