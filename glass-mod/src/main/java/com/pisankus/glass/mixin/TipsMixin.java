package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pisankus.glass.mc.Tips;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//? >=1.20
@Mixin(net.minecraft.client.gui.GuiGraphicsExtractor.class)
abstract class TipsMixin {
    //? >=26.1
    @WrapOperation(method = "tooltip",
    //? or >=1.21.6
    //~ @WrapOperation(method = "renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;)V",
    //? else
    //~ @WrapOperation(method = "renderTooltipInternal",
    //? end
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;positionTooltip(IIIIII)Lorg/joml/Vector2ic;"))
    private org.joml.Vector2ic pisankusGlass$move(net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner positioner, int screenWidth, int screenHeight,
                                                  int x, int y, int width, int height, Operation<org.joml.Vector2ic> original) {
        org.joml.Vector2ic place = original.call(positioner, screenWidth, screenHeight, x, y, width, height);
        Tips.shown();
        return new org.joml.Vector2i(place.x() + Tips.x(), place.y() + Tips.y());
    }
}
//? else
//~ @Mixin(net.minecraft.client.gui.screens.Screen.class)
//~ abstract class TipsMixin {
//~     private static final String METHOD = "renderTooltip(Lcom/mojang/blaze3d/vertex/PoseStack;Ljava/util/List;II)V";
//~
//~     @Inject(method = METHOD, at = @At("HEAD"))
//~     private void pisankusGlass$move(CallbackInfo info, @Local(argsOnly = true) PoseStack pose) {
//~         Tips.shown();
//~         pose.pushPose();
//~         pose.translate(Tips.x(), Tips.y(), 0);
//~     }
//~
//~     @Inject(method = METHOD, at = @At("RETURN"))
//~     private void pisankusGlass$back(CallbackInfo info, @Local(argsOnly = true) PoseStack pose) {
//~         pose.popPose();
//~     }
//~ }
//? end
