package com.pisankus.glass.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.pisankus.glass.mc.Keys;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
abstract class KeyMappingMixin {
    @Inject(method = "click", at = @At("HEAD"))
    private static void pisankusGlass$count(InputConstants.Key key, CallbackInfo info) {
        Keys.clicked(key);
    }

    @Inject(method = "set", at = @At("HEAD"))
    private static void pisankusGlass$hold(InputConstants.Key key, boolean down, CallbackInfo info) {
        Keys.held(key, down);
    }

    @Inject(method = "releaseAll", at = @At("HEAD"))
    private static void pisankusGlass$release(CallbackInfo info) {
        Keys.released();
    }
}
