//? >=1.21
//? or >=1.20
//~ package com.pisankus.glass.mixin;
//~
//~ import com.pisankus.glass.mc.Trail;
//~ import net.minecraft.client.renderer.GameRenderer;
//~ import org.spongepowered.asm.mixin.Mixin;
//~ import org.spongepowered.asm.mixin.injection.At;
//~ import org.spongepowered.asm.mixin.injection.Inject;
//~ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//~
//~ @Mixin(GameRenderer.class)
//~ abstract class TrailMixin {
//~     @Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
//~             target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(FJLcom/mojang/blaze3d/vertex/PoseStack;)V"))
//~     private void pisankusGlass$trail(CallbackInfo info) {
//~         Trail.draw();
//~     }
//~ }
//? end
