package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.pisankus.glass.model.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The colour behind the loading screen. */
@Mixin(net.minecraft.client.gui.screens.LoadingOverlay.class)
abstract class LoadingMixin {
    //? >=1.17
    @ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
    private int pisankusGlass$color(int color) {
        return Features.LOADING.on() ? Features.LOADING.color.argb() | 0xFF000000 : color;
    }
    //? else
    //~ @ModifyExpressionValue(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/screens/LoadingOverlay;BRAND_BACKGROUND:I"))
    //~ private int pisankusGlass$color(int color) {
    //~     return Features.LOADING.on() ? Features.LOADING.color.argb() | 0xFF000000 : color;
    //~ }
    //~
    //~ @ModifyExpressionValue(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/screens/LoadingOverlay;BRAND_BACKGROUND_NO_ALPHA:I"))
    //~ private int pisankusGlass$clear(int color) {
    //~     return Features.LOADING.on() ? Features.LOADING.color.argb() & 0xFFFFFF : color;
    //~ }
    //? end
}
