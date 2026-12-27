package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.pisankus.glass.mc.GameHud;
import com.pisankus.glass.model.Features;
import com.pisankus.glass.model.hud.Hud;
//? >=1.21
import net.minecraft.client.DeltaTracker;
//? end
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.gui.Hud.class)
abstract class HudMixin {
    //? >=1.21
    /** Before the list of players, which then covers the HUD. The game gets here in every frame that has an interface. */
    //? >=26.4
    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    //? else
    //~ @Inject(method = "extractTabList", at = @At("HEAD"))
    //? end
    private void pisankusGlass$hud(GuiGraphicsExtractor graphics/*, DeltaTracker delta*/, CallbackInfo info) {
        GameHud.draw(graphics);
    }

    @WrapMethod(method = "extractCrosshair")
    private void pisankusGlass$crosshair(GuiGraphicsExtractor graphics/*, DeltaTracker delta*/, Operation<Void> original) {
        if (!GameHud.crosshair(graphics)) original.call(graphics/*, delta*/);
    }

    @WrapMethod(method = "extractEffects")
    private void pisankusGlass$effects(GuiGraphicsExtractor graphics/*, DeltaTracker delta*/, Operation<Void> original) {
        if (!Features.HIDE_EFFECTS.on()) original.call(graphics/*, delta*/);
    }

    @WrapMethod(method = "extractHotbarAndDecorations")
    private void pisankusGlass$hotbar(GuiGraphicsExtractor graphics/*, DeltaTracker delta*/, Operation<Void> original) {
        GameHud.moved(graphics, Hud.HOTBAR, () -> original.call(graphics/*, delta*/));
    }

    @WrapMethod(method = "extractScoreboardSidebar")
    private void pisankusGlass$scoreboard(GuiGraphicsExtractor graphics/*, DeltaTracker delta*/, Operation<Void> original) {
        GameHud.moved(graphics, Hud.SCOREBOARD, () -> original.call(graphics/*, delta*/));
    }

    @WrapMethod(method = "extractOverlayMessage")
    private void pisankusGlass$actionBar(GuiGraphicsExtractor graphics/*, DeltaTracker delta*/, Operation<Void> original) {
        GameHud.moved(graphics, Hud.ACTIONBAR, () -> original.call(graphics/*, delta*/));
    }

    @WrapMethod(method = "extractTitle")
    private void pisankusGlass$title(GuiGraphicsExtractor graphics/*, DeltaTracker delta*/, Operation<Void> original) {
        GameHud.moved(graphics, Hud.TITLE, () -> original.call(graphics/*, delta*/));
    }

    //? >=26.4
    // See TabMixin.
    //? else
    //~ @WrapMethod(method = "extractTabList")
    //~ private void pisankusGlass$tab(GuiGraphicsExtractor graphics/*, DeltaTracker delta*/, Operation<Void> original) {
    //~     GameHud.moved(graphics, Hud.TAB, () -> original.call(graphics/*, delta*/));
    //~ }
    //? end

    @WrapMethod(method = "extractChat")
    private void pisankusGlass$chat(GuiGraphicsExtractor graphics/*, DeltaTracker delta*/, Operation<Void> original) {
        if (!Features.HIDE_CHAT.on() || net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen) {
            GameHud.moved(graphics, Hud.CHAT, () -> original.call(graphics/*, delta*/));
        }
    }
    //? else
    //~ /** Before the list of players, which then covers the HUD. The game gets here in every frame that has an interface. */
    //~ @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;setVisible(Z)V"))
    //~ private void pisankusGlass$hud(GuiGraphicsExtractor graphics, float delta, CallbackInfo info) {
    //~     GameHud.draw(graphics);
    //~ }
    //~
    //~ @WrapMethod(method = "renderCrosshair")
    //~ private void pisankusGlass$crosshair(GuiGraphicsExtractor graphics, Operation<Void> original) {
    //~     if (!GameHud.crosshair(graphics)) original.call(graphics);
    //~ }
    //~
    //~ @WrapMethod(method = "renderEffects")
    //~ private void pisankusGlass$effects(GuiGraphicsExtractor graphics, Operation<Void> original) {
    //~     if (!Features.HIDE_EFFECTS.on()) original.call(graphics);
    //~ }
    //~
    //~ @WrapMethod(method = "renderHotbar")
    //~ private void pisankusGlass$hotbar(float delta, GuiGraphicsExtractor graphics, Operation<Void> original) {
    //~     GameHud.moved(graphics, Hud.HOTBAR, () -> original.call(delta, graphics));
    //~ }
    //~
    //~ @WrapMethod(method = "renderPlayerHealth")
    //~ private void pisankusGlass$health(GuiGraphicsExtractor graphics, Operation<Void> original) {
    //~     GameHud.moved(graphics, Hud.HOTBAR, () -> original.call(graphics));
    //~ }
    //~
    //~ @WrapMethod(method = "renderVehicleHealth")
    //~ private void pisankusGlass$vehicle(GuiGraphicsExtractor graphics, Operation<Void> original) {
    //~     GameHud.moved(graphics, Hud.HOTBAR, () -> original.call(graphics));
    //~ }
    //~
    //~ @WrapMethod(method = "renderExperienceBar")
    //~ private void pisankusGlass$experience(GuiGraphicsExtractor graphics, int left, Operation<Void> original) {
    //~     GameHud.moved(graphics, Hud.HOTBAR, () -> original.call(graphics, left));
    //~ }
    //~
    //~ @WrapMethod(method = "renderSelectedItemName")
    //~ private void pisankusGlass$itemName(GuiGraphicsExtractor graphics, Operation<Void> original) {
    //~     GameHud.moved(graphics, Hud.HOTBAR, () -> original.call(graphics));
    //~ }
    //~
    //~ @WrapMethod(method = "displayScoreboardSidebar")
    //~ private void pisankusGlass$scoreboard(GuiGraphicsExtractor graphics, net.minecraft.world.scores.Objective objective, Operation<Void> original) {
    //~     GameHud.moved(graphics, Hud.SCOREBOARD, () -> original.call(graphics, objective));
    //~ }
    //? end

    @Inject(method = "extractVignette", at = @At("HEAD"), cancellable = true)
    private void pisankusGlass$vignette(CallbackInfo info) {
        if (Features.OVERLAYS.on() && Features.OVERLAYS.vignette.on()) info.cancel();
    }

    @Inject(method = "extractPortalOverlay", at = @At("HEAD"), cancellable = true)
    private void pisankusGlass$portal(CallbackInfo info) {
        if (Features.OVERLAYS.on() && Features.OVERLAYS.portal.on()) info.cancel();
    }

    //? >=1.17
    @Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true)
    private void pisankusGlass$cover(GuiGraphicsExtractor graphics, net.minecraft.resources.Identifier picture, float strength, CallbackInfo info) {
        if (!Features.OVERLAYS.on()) return;
        boolean frost = picture.getPath().contains("powder_snow");
        boolean pumpkin = picture.getPath().contains("pumpkin");
        if (frost && Features.OVERLAYS.frost.on() || pumpkin && Features.OVERLAYS.pumpkin.on()) info.cancel();
    }
    //? else
    //~ @Inject(method = "renderPumpkin", at = @At("HEAD"), cancellable = true)
    //~ private void pisankusGlass$cover(CallbackInfo info) {
    //~     if (Features.OVERLAYS.on() && Features.OVERLAYS.pumpkin.on()) info.cancel();
    //~ }
    //? end
}
