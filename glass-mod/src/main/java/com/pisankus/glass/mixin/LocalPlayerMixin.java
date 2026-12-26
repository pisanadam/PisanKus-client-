package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.pisankus.glass.model.Features;
import com.pisankus.glass.model.hud.Meter;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @WrapMethod(method = "crit")
    private void pisankusGlass$crit(Entity target, Operation<Void> original) {
        for (int i = pisankusGlass$times(); i > 0; i--) original.call(target);
    }

    @WrapMethod(method = "magicCrit")
    private void pisankusGlass$magicCrit(Entity target, Operation<Void> original) {
        for (int i = pisankusGlass$times(); i > 0; i--) original.call(target);
    }

    private static int pisankusGlass$times() {
        return Features.PARTICLES.on() ? Features.PARTICLES.crits.asInt() : 1;
    }

    /** The server tells how much health is left. */
    @Inject(method = "hurtTo", at = @At("HEAD"))
    private void pisankusGlass$hurt(float health, CallbackInfo info) {
        if (health < ((LocalPlayer) (Object) this).getHealth()) Meter.hurt();
    }
}
