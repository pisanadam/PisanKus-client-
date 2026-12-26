package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pisankus.glass.model.Effects;
import com.pisankus.glass.model.OwnSounds;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? >=1.21.6
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//? else
//~ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? end

import java.util.HashMap;
import java.util.Map;

/** Louder, quieter, higher and lower. Changed where the engine asks, so that the sound itself stays the one the game knows. */
@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
    @Unique
    private final Map<String, SoundInstance> pisankusGlass$lasting = new HashMap<>();

    @Shadow
    public abstract void stop(SoundInstance sound);

    @WrapOperation(method = {"play", "tickInGameSound", "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/sounds/SoundInstance;getVolume()F"))
    private float pisankusGlass$volume(SoundInstance sound, Operation<Float> original) {
        float volume = original.call(sound);
        String event = pisankusGlass$event(sound);
        return event == null ? volume : volume * Effects.volume(event);
    }

    @WrapOperation(method = "calculatePitch", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/sounds/SoundInstance;getPitch()F"))
    private float pisankusGlass$pitch(SoundInstance sound, Operation<Float> original) {
        float pitch = original.call(sound);
        String event = pisankusGlass$event(sound);
        return event == null ? pitch : pitch * Effects.pitch(event);
    }

    /** A long recording starts again instead of playing on top of itself. */
    @Inject(method = "play", at = @At("HEAD"))
    private void pisankusGlass$again(SoundInstance sound, 
                                     //? >=1.21.6
                                     CallbackInfoReturnable<?> info
                                     //? else
                                     //~ CallbackInfo info
                                     //? end
    ) {
        String event = pisankusGlass$event(sound);
        OwnSounds.Cut own = event == null ? null : Effects.own(event);
        if (own == null || !own.lasting()) return;
        SoundInstance before = pisankusGlass$lasting.put(own.name(), sound);
        if (before != null && before != sound) stop(before);
    }

    @Unique
    private static String pisankusGlass$event(SoundInstance sound) {
        Identifier id = sound.getIdentifier();
        return id != null && id.getNamespace().equals("minecraft") ? id.getPath() : null;
    }
}
