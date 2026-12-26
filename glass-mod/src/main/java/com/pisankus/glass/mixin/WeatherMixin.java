package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.pisankus.glass.model.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The sky the player wants. What the player can do in the rain stays as the server has it. */
@Mixin(net.minecraft.world.level.Level.class)
abstract class WeatherMixin {
    private boolean pisankusGlass$real;

    @WrapMethod(method = "isRaining")
    private boolean pisankusGlass$isRaining(Operation<Boolean> original) {
        pisankusGlass$real = true;
        try {
            return original.call();
        } finally {
            pisankusGlass$real = false;
        }
    }

    @ModifyReturnValue(method = "getRainLevel", at = @At("RETURN"))
    private float pisankusGlass$rain(float level) {
        if (pisankusGlass$real || !((Object) this instanceof net.minecraft.client.multiplayer.ClientLevel) || !Features.WEATHER.on()) return level;
        return Features.WEATHER.what.is("rain") ? 1 : 0;
    }

    @ModifyReturnValue(method = "getThunderLevel", at = @At("RETURN"))
    private float pisankusGlass$thunder(float level) {
        return Features.WEATHER.on() && (Object) this instanceof net.minecraft.client.multiplayer.ClientLevel ? 0 : level;
    }
}
