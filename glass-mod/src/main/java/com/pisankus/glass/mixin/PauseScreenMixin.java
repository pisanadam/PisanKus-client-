package com.pisankus.glass.mixin;

import com.pisankus.glass.mc.ScreenSwap;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The way into the menu for players without a keyboard. */
@Mixin(PauseScreen.class)
abstract class PauseScreenMixin extends Screen {
    private PauseScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void pisankusGlass$button(CallbackInfo info) {
        if (!ScreenSwap.needsButton()) return;
        // Under the last button of the column, where a launcher's own buttons do not reach. Low windows have no room there.
        int below = 0;
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget widget && widget.getX() < width / 2 && widget.getX() + widget.getWidth() > width / 2) {
                below = Math.max(below, widget.getY() + widget.getHeight());
            }
        }
        boolean fits = below + 4 + 20 <= height;
        addRenderableWidget(Button.builder(Component.translatable("pisankus.glass.pause"), button -> ScreenSwap.open())
                .bounds(fits ? width / 2 - 102 : 6, fits ? below + 4 : 6, fits ? 204 : 98, 20).build());
    }
}
