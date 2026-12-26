//? >=1.21
//? else
//~ package com.pisankus.glass.mixin;
//~
//~ import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
//~ import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//~ import com.pisankus.glass.mc.GameHud;
//~ import com.pisankus.glass.model.hud.Hud;
//~ import net.minecraft.client.gui.GuiGraphicsExtractor;
//~ import net.minecraft.client.gui.components.PlayerTabOverlay;
//~ import net.minecraft.world.scores.Objective;
//~ import net.minecraft.world.scores.Scoreboard;
//~ import org.spongepowered.asm.mixin.Mixin;
//~
//~ /** Later versions have a method of the HUD for this, see HudMixin. */
//~ @Mixin(PlayerTabOverlay.class)
//~ abstract class TabMixin {
//~     @WrapMethod(method = "render")
//~     private void pisankusGlass$moved(GuiGraphicsExtractor graphics, int width, Scoreboard scores, Objective objective, Operation<Void> original) {
//~         GameHud.moved(graphics, Hud.TAB, () -> original.call(graphics, width, scores, objective));
//~     }
//~ }
//? end
