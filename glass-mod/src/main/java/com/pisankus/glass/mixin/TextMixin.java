package com.pisankus.glass.mixin;

import com.pisankus.glass.mc.Talk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** All text passes here on its way to the screen, piece by piece. */
@Mixin(net.minecraft.util.StringDecomposer.class)
abstract class TextMixin {
    @ModifyVariable(method = "iterateFormatted(Ljava/lang/String;ILnet/minecraft/network/chat/Style;Lnet/minecraft/network/chat/Style;Lnet/minecraft/util/FormattedCharSink;)Z", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static String pisankusGlass$hide(String text) {
        return Talk.hide(text);
    }
}
