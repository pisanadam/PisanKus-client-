package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.pisankus.glass.model.Features;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The player's own name over the head, for the view from outside. */
@Mixin(net.minecraft.client.renderer.entity.LivingEntityRenderer.class)
abstract class NameTagMixin {
    //? >=1.21.2
    @ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"))
    private boolean pisankusGlass$own(boolean shown, net.minecraft.world.entity.LivingEntity entity, double distance) {
        return shown || pisankusGlass$wanted(entity);
    }
    //? else
    //~ @ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("RETURN"))
    //~ private boolean pisankusGlass$own(boolean shown, net.minecraft.world.entity.LivingEntity entity) {
    //~     return shown || pisankusGlass$wanted(entity);
    //~ }
    //? end

    private static boolean pisankusGlass$wanted(Entity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!Features.OWN_TAG.on() || entity != minecraft.player || entity.isInvisible()) return false;
        // The small one in the inventory has none.
        if (minecraft.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen) return false;
        //? >=26.2
        return !minecraft.gui.hud.isHidden();
        //? else
        //~ return !minecraft.options.hideGui;
        //? end
    }
}
