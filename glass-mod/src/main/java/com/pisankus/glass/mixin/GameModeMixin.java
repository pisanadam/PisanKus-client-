package com.pisankus.glass.mixin;

import com.pisankus.glass.model.hud.Meter;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.multiplayer.MultiPlayerGameMode.class)
abstract class GameModeMixin {
    @Inject(method = "attack", at = @At("HEAD"))
    private void pisankusGlass$hit(net.minecraft.world.entity.player.Player player, Entity target, CallbackInfo info) {
        net.minecraft.world.phys.HitResult aim = Minecraft.getInstance().hitResult;
        if (aim != null) Meter.hit(target.getId(), aim.getLocation().distanceTo(player.getEyePosition(1)));
    }
}
