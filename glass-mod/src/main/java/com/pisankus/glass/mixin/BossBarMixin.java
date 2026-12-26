package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.pisankus.glass.mc.GameHud;
import com.pisankus.glass.model.hud.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BossHealthOverlay.class)
abstract class BossBarMixin {
    @WrapMethod(method = "extractRenderState")
    private void pisankusGlass$moved(GuiGraphicsExtractor graphics, Operation<Void> original) {
        GameHud.moved(graphics, Hud.BOSSBAR, () -> original.call(graphics));
    }
}
