package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pisankus.glass.model.Effects;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets a sound pick its recording from another event. It keeps its own name, place and end. */
@Mixin(AbstractSoundInstance.class)
abstract class SoundInstanceMixin {
    @WrapOperation(method = "getOrResolve", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;getSoundEvent(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/sounds/WeighedSoundEvents;"))
    private WeighedSoundEvents pisankusGlass$other(SoundManager manager, Identifier id, Operation<WeighedSoundEvents> original) {
        String other = id.getNamespace().equals("minecraft") ? Effects.replacement(id.getPath()) : null;
        WeighedSoundEvents found = other == null ? null : original.call(manager, Identifier.withDefaultNamespace(other));
        return found != null ? found : original.call(manager, id);
    }
}
