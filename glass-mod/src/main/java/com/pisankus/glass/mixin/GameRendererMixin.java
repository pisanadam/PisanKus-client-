//? >=1.21.6
package com.pisankus.glass.mixin;

import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.pisankus.glass.mc.GlassRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @Shadow
    @Final
    private CrossFrameResourcePool resourcePool;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "processBlurEffect", at = @At("HEAD"), cancellable = true)
    private void pisankusGlass$draw(CallbackInfo info) {
        if (GlassRenderer.draw(minecraft.gameRenderer.mainRenderTarget(), resourcePool)) info.cancel();
    }
}
//? end
