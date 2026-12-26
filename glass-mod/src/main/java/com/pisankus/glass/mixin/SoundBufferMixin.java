package com.pisankus.glass.mixin;

import com.mojang.blaze3d.audio.SoundBuffer;
import com.pisankus.glass.mc.OwnSound;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Hands out the player's own recordings where the game would look for a file in its resource packs. */
@Mixin(SoundBufferLibrary.class)
abstract class SoundBufferMixin {
    @Shadow
    @Final
    private Map<Identifier, CompletableFuture<SoundBuffer>> cache;

    @Inject(method = "getCompleteBuffer", at = @At("HEAD"), cancellable = true)
    private void pisankusGlass$own(Identifier id, CallbackInfoReturnable<CompletableFuture<SoundBuffer>> info) {
        // Kept with the game's own ones, which are given back when the player plugs in other headphones.
        if (OwnSound.is(id)) info.setReturnValue(cache.computeIfAbsent(id, OwnSound::buffer));
    }
}
