package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.pisankus.glass.mc.Talk;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(net.minecraft.client.Screenshot.class)
abstract class ScreenshotMixin {
    //? >=1.21.5
    @ModifyVariable(method = "grab(Ljava/io/File;Ljava/lang/String;Lcom/mojang/blaze3d/pipeline/RenderTarget;ILjava/util/function/Consumer;)V", at = @At("HEAD"), argsOnly = true)
    //? or >=1.17
    //~ @ModifyVariable(method = "grab(Ljava/io/File;Ljava/lang/String;Lcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V", at = @At("HEAD"), argsOnly = true)
    //? else
    //~ @ModifyVariable(method = "grab(Ljava/io/File;Ljava/lang/String;IILcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V", at = @At("HEAD"), argsOnly = true)
    //? end
    private static java.util.function.Consumer<Component> pisankusGlass$tell(java.util.function.Consumer<Component> tell, @Local(argsOnly = true) java.io.File game) {
        return Talk.shot(game, tell);
    }
}
