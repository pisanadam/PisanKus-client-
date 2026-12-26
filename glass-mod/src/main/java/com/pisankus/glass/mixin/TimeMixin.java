package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.pisankus.glass.model.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The hour the player wants, on the same day. */
//? >=26.3
@Mixin(targets = "net.minecraft.client.ClientClockManager$ClientClockInstance")
//? or >=26.1
//~ @Mixin(net.minecraft.client.ClientClockManager.class)
//? else
//~ @Mixin(targets = "net.minecraft.client.multiplayer.ClientLevel$ClientLevelData")
//? end
abstract class TimeMixin {
    //? >=26.3
    @ModifyReturnValue(method = "totalTicks", at = @At("RETURN"))
    //? or >=26.1
    //~ @ModifyReturnValue(method = "getTotalTicks", at = @At("RETURN"))
    //? else
    //~ @ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
    //? end
    private long pisankusGlass$time(long ticks) {
        return Features.TIME.on() ? Math.floorDiv(ticks, 24000L) * 24000L + Features.TIME.ticks() : ticks;
    }
}
