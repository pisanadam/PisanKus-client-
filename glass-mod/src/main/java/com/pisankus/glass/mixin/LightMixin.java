package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.pisankus.glass.model.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Everything as bright as at noon. */
//? >=26.1
@Mixin(net.minecraft.client.renderer.LightmapRenderStateExtractor.class)
abstract class LightMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void pisankusGlass$bright(net.minecraft.client.renderer.state.LightmapRenderState state, float partial, CallbackInfo info) {
        if (Features.BRIGHT.on()) state.brightness = 15;
    }
}
//? or >=1.19
//~ @Mixin(net.minecraft.client.renderer.LightTexture.class)
//~ abstract class LightMixin {
//~     @ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;", ordinal = 0),
//~             slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;gamma()Lnet/minecraft/client/OptionInstance;")))
//~     private Object pisankusGlass$bright(Object gamma) {
//~         return Features.BRIGHT.on() ? (Object) 15.0 : gamma;
//~     }
//~ }
//? else
//~ @Mixin(net.minecraft.client.renderer.LightTexture.class)
//~ abstract class LightMixin {
//~     @ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;gamma:D"))
//~     private double pisankusGlass$bright(double gamma) {
//~         return Features.BRIGHT.on() ? 15 : gamma;
//~     }
//~ }
//? end
