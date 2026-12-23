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
            if (!(child instanceof AbstractWidget widget)) continue;
            //? >=1.19.4
            int left = widget.getX(), top = widget.getY(), tall = widget.getHeight();
            //? else
            //~ int left = widget.x, top = widget.y, tall = widget.getHeight();
            //? end
            if (left < width / 2 && left + widget.getWidth() > width / 2) below = Math.max(below, top + tall);
        }
        boolean fits = below + 4 + 20 <= height;
        int x = fits ? width / 2 - 102 : 6;
        int y = fits ? below + 4 : 6;
        Component label = Component.translatable("pisankus.glass.pause");
        //? >=1.19.4
        addRenderableWidget(Button.builder(label, button -> ScreenSwap.open()).bounds(x, y, fits ? 204 : 98, 20).build());
        //? else
        //~ addButton(new Button(x, y, fits ? 204 : 98, 20, label, button -> ScreenSwap.open()));
        //? end
    }
}
