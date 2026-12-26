package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pisankus.glass.mc.View;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The camera looks where the player pointed it, not where the player looks. */
@Mixin(net.minecraft.client.Camera.class)
abstract class CameraMixin {
    //? >=26.1
    private static final String METHOD = "alignWithEntity";

    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float pisankusGlass$zoom(float wanted, float partial) {
        return (float) View.fov(wanted, partial);
    }
    //? else
    //~ private static final String METHOD = "setup";
    //? end

    @WrapOperation(method = METHOD, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
    private float pisankusGlass$yaw(Entity entity, float partial, Operation<Float> original) {
        return View.yaw(original.call(entity, partial));
    }

    @WrapOperation(method = METHOD, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
    private float pisankusGlass$pitch(Entity entity, float partial, Operation<Float> original) {
        return View.pitch(original.call(entity, partial));
    }
}
