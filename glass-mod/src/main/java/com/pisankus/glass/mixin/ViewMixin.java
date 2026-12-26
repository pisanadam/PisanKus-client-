package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pisankus.glass.mc.View;
import com.pisankus.glass.model.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** How the picture moves: with a hit, with a step, and closer with the zoom. */
@Mixin(net.minecraft.client.renderer.GameRenderer.class)
abstract class ViewMixin {
    //? >=26.1
    private static final String BOB = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V";

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = BOB))
    private void pisankusGlass$still(net.minecraft.client.renderer.GameRenderer self, net.minecraft.client.renderer.state.level.CameraRenderState camera, PoseStack pose, Operation<Void> original) {
        if (!Features.BOB.on() || !Features.BOB.what.is("world")) original.call(self, camera, pose);
    }

    @WrapOperation(method = "renderItemInHand", at = @At(value = "INVOKE", target = BOB))
    private void pisankusGlass$stillHand(net.minecraft.client.renderer.GameRenderer self, net.minecraft.client.renderer.state.level.CameraRenderState camera, PoseStack pose, Operation<Void> original) {
        if (!Features.BOB.on() || !Features.BOB.what.is("hand")) original.call(self, camera, pose);
    }
    //? else
    //~ private static final String BOB = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lcom/mojang/blaze3d/vertex/PoseStack;F)V";
    //~
    //~ @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = BOB))
    //~ private void pisankusGlass$still(net.minecraft.client.renderer.GameRenderer self, PoseStack pose, float partial, Operation<Void> original) {
    //~     if (!Features.BOB.on() || !Features.BOB.what.is("world")) original.call(self, pose, partial);
    //~ }
    //~
    //~ @WrapOperation(method = "renderItemInHand", at = @At(value = "INVOKE", target = BOB))
    //~ private void pisankusGlass$stillHand(net.minecraft.client.renderer.GameRenderer self, PoseStack pose, float partial, Operation<Void> original) {
    //~     if (!Features.BOB.on() || !Features.BOB.what.is("hand")) original.call(self, pose, partial);
    //~ }
    //? end

    //? >=1.19.4
    @ModifyConstant(method = "bobHurt", constant = @Constant(doubleValue = 14))
    private double pisankusGlass$hurt(double degrees) {
        return Features.HURT_CAM.on() ? degrees * Features.HURT_CAM.strength.get() : degrees;
    }
    //? else
    //~ @ModifyConstant(method = "bobHurt", constant = @Constant(floatValue = 14))
    //~ private float pisankusGlass$hurt(float degrees) {
    //~     return Features.HURT_CAM.on() ? degrees * Features.HURT_CAM.strength.asFloat() : degrees;
    //~ }
    //? end

    //? >=26.1
    //? or >=1.21.2
    //~ @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    //~ private float pisankusGlass$zoom(float wanted, net.minecraft.client.Camera camera, float partial, boolean world) {
    //~     return world ? (float) View.fov(wanted, partial) : wanted;
    //~ }
    //? else
    //~ @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    //~ private double pisankusGlass$zoom(double wanted, net.minecraft.client.Camera camera, float partial, boolean world) {
    //~     return world ? View.fov(wanted, partial) : wanted;
    //~ }
    //? end
}
