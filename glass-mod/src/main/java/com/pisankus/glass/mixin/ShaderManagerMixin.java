//? >=1.21.6
package com.pisankus.glass.mixin;

import com.pisankus.glass.mc.GlassRenderer;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * When an effect does not compile, the game drops every resource pack, reloads, and leaves the server. A menu is not
 * worth that: if a graphics driver refuses the glass, the glass is simply not used.
 */
@Mixin(ShaderManager.class)
abstract class ShaderManagerMixin {
    @Inject(method = "tryTriggerRecovery", at = @At("HEAD"), cancellable = true)
    private void pisankusGlass$stay(Exception reason, CallbackInfo info) {
        if (GlassRenderer.loading()) info.cancel();
    }
}
//? end
