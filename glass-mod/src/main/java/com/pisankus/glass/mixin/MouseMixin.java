package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pisankus.glass.mc.Tips;
import com.pisankus.glass.mc.View;
import com.pisankus.glass.model.hud.Meter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.MouseHandler.class)
abstract class MouseMixin {
    @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void pisankusGlass$turn(LocalPlayer player, double x, double y, Operation<Void> original) {
        double pace = View.pace();
        Meter.turned(x, y);
        if (!View.turn(x * pace, y * pace)) original.call(player, x * pace, y * pace);
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void pisankusGlass$scroll(long window, double across, double up, CallbackInfo info) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        if (minecraft.gui.screen() != null) {
            Tips.scroll(across, up, minecraft.options.keyShift.isDown() || pisankusGlass$shift(minecraft));
        } else if (View.scroll(up)) {
            info.cancel();
        }
    }

    private static boolean pisankusGlass$shift(Minecraft minecraft) {
        //? >=1.21.9
        return minecraft.hasShiftDown();
        //? else
        //~ return net.minecraft.client.gui.screens.Screen.hasShiftDown();
        //? end
    }
}
