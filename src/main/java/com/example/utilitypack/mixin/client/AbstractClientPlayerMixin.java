package com.example.utilitypack.mixin.client;

import com.example.utilitypack.client.GreySkins;
import com.example.utilitypack.item.delta.GreenHatItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever wears the Green Hat is drawn in greyscale. */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkinTextureLocation", at = @At("RETURN"), cancellable = true)
    private void utilitypack$greySkin(CallbackInfoReturnable<ResourceLocation> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        if (self.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof GreenHatItem) {
            cir.setReturnValue(GreySkins.get(cir.getReturnValue()));
        }
    }
}
