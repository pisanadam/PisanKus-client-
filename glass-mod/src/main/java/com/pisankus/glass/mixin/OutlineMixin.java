package com.pisankus.glass.mixin;

import com.pisankus.glass.model.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** The colour of the lines around the block the player looks at. */
@Mixin(net.minecraft.client.renderer.LevelRenderer.class)
abstract class OutlineMixin {
    //? >=1.21.2
    //? >=26.2
    @ModifyVariable(method = "submitHitOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    //? else
    //~ @ModifyVariable(method = "renderHitOutline", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    //? end
    private int pisankusGlass$color(int color) {
        return Features.OUTLINE.on() ? Features.OUTLINE.color.argb() : color;
    }
    //? else
    //~ @ModifyArgs(method = "renderHitOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderShape(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/phys/shapes/VoxelShape;DDDFFFF)V"))
    //~ private void pisankusGlass$color(Args args) {
    //~     if (!Features.OUTLINE.on()) return;
    //~     int color = Features.OUTLINE.color.argb();
    //~     args.set(6, (color >> 16 & 0xFF) / 255f);
    //~     args.set(7, (color >> 8 & 0xFF) / 255f);
    //~     args.set(8, (color & 0xFF) / 255f);
    //~     args.set(9, (color >>> 24) / 255f);
    //~ }
    //? end
}
