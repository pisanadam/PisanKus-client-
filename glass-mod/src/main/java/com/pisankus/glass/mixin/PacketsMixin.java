package com.pisankus.glass.mixin;

import com.pisankus.glass.model.hud.Meter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.multiplayer.ClientPacketListener.class)
abstract class PacketsMixin {
    /** At the end: the game begins twice, the first time only to hand it to the right thread. */
    @Inject(method = "handleSetTime", at = @At("TAIL"))
    private void pisankusGlass$time(CallbackInfo info) {
        Meter.serverTime();
    }
}
