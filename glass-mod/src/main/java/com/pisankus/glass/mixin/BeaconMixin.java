package com.pisankus.glass.mixin;

import com.pisankus.glass.model.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.renderer.blockentity.BeaconRenderer.class)
abstract class BeaconMixin {
    //? >=1.21.9
    @Inject(method = "submitBeaconBeam(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;FFIII)V", at = @At("HEAD"), cancellable = true)
    //? or >=1.21.5
    //~ @Inject(method = "renderBeaconBeam(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;FFJIII)V", at = @At("HEAD"), cancellable = true)
    //? or >=1.21
    //~ @Inject(method = "renderBeaconBeam(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;FJIII)V", at = @At("HEAD"), cancellable = true)
    //? else
    //~ @Inject(method = "renderBeaconBeam(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;FJII[F)V", at = @At("HEAD"), cancellable = true)
    //? end
    private static void pisankusGlass$hide(CallbackInfo info) {
        if (Features.BEAMS.on()) info.cancel();
    }
}
