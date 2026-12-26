package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.pisankus.glass.model.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Running and potions leave the view as wide as it is. */
@Mixin(net.minecraft.client.player.AbstractClientPlayer.class)
abstract class StillFovMixin {
    @ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("RETURN"))
    private float pisankusGlass$still(float modifier) {
        // A spyglass has to stay one: it gives a tenth.
        return Features.STILL_FOV.on() && Math.abs(modifier - 0.1f) > 0.001f ? 1 : modifier;
    }
}
