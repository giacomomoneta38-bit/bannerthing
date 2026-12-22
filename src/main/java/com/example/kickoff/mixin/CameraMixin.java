package com.example.kickoff.mixin;

import com.example.kickoff.client.KickoffClient;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shoulder view: the third-person camera sits over your right shoulder, closer in. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Inject(method = "setup", at = @At("TAIL"))
    private void kickoff$shoulder(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partial, CallbackInfo ci) {
        Vec3 cut = com.example.kickoff.client.Cutscene.cameraPos();
        if (cut != null) {
            setPosition(cut);
            return;
        }
        if (!detached || mirrored) return;
        Vec3 p = KickoffClient.shoulderCamera((Camera) (Object) this, entity, partial);
        if (p != null) setPosition(p);
    }
}
