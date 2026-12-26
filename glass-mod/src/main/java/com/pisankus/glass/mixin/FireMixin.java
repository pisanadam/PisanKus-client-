package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pisankus.glass.model.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lowers the flames in front of the eyes. */
@Mixin(net.minecraft.client.renderer.ScreenEffectRenderer.class)
abstract class FireMixin {
    //? >=26.2
    private static final String METHOD = "submitFire";
    //? else
    //~ private static final String METHOD = "renderFire";
    //? end

    @Inject(method = METHOD, at = @At("HEAD"))
    private static void pisankusGlass$lower(CallbackInfo info, @Local(argsOnly = true) PoseStack pose) {
        pose.pushPose();
        if (Features.FIRE.on()) pose.translate(0.0, -Features.FIRE.by.get(), 0.0);
    }

    @Inject(method = METHOD, at = @At("RETURN"))
    private static void pisankusGlass$raise(CallbackInfo info, @Local(argsOnly = true) PoseStack pose) {
        pose.popPose();
    }
}
