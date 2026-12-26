package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pisankus.glass.model.Effects;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Louder, quieter, higher and lower. Changed where the engine asks, so that the sound itself stays the one the game knows. */
@Mixin(SoundEngine.class)
abstract class SoundEngineMixin {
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

    @Unique
    private static String pisankusGlass$event(SoundInstance sound) {
        Identifier id = sound.getIdentifier();
        return id != null && id.getNamespace().equals("minecraft") ? id.getPath() : null;
    }
}
