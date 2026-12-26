package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pisankus.glass.model.Features;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Holds a shield lower, so that it hides less. */
//? >=26.3
@Mixin(net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer.class)
//? else
//~ @Mixin(net.minecraft.client.renderer.ItemInHandRenderer.class)
//? end
abstract class HandMixin {
    //? >=26.2
    private static final String METHOD = "submitArmWithItem";
    //? else
    //~ private static final String METHOD = "renderArmWithItem";
    //? end

    @Inject(method = METHOD, at = @At("HEAD"))
    private void pisankusGlass$lower(CallbackInfo info, @Local(argsOnly = true) PoseStack pose, @Local(argsOnly = true) ItemStack stack) {
        pose.pushPose();
        if (Features.SHIELD.on() && stack.getItem() == Items.SHIELD) pose.translate(0.0, -Features.SHIELD.by.get(), 0.0);
    }

    @Inject(method = METHOD, at = @At("RETURN"))
    private void pisankusGlass$raise(CallbackInfo info, @Local(argsOnly = true) PoseStack pose) {
        pose.popPose();
    }
}
