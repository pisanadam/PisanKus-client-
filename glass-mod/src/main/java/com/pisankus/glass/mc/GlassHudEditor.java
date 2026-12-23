package com.pisankus.glass.mc;

import com.mojang.blaze3d.platform.InputConstants;
import com.pisankus.glass.axolotl.Snapping;
import com.pisankus.glass.ui.HudBar;
import io.github.axolotlclient.modules.hud.HudEditScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
//? >=1.21.9
import net.minecraft.client.input.MouseButtonEvent;
//? end

import java.util.List;

/** AxolotlClient's HUD editor over the untouched game, with its grey buttons traded for a strip of glass. */
final class GlassHudEditor extends HudEditScreen {
    private final Screen menu;
    //? axolotl>=3.1
    private final HudBar bar = new HudBar(GlassMod.look, true);
    //? else
    //~ private final HudBar bar = new HudBar(GlassMod.look, false);
    //? end
    private final GameCanvas canvas = new GameCanvas();
    private long last;
    private boolean onBar;

    GlassHudEditor(Screen menu) {
        super(menu);
        this.menu = menu;
    }

    @Override
    public void init() {
        super.init();
        for (GuiEventListener child : List.copyOf(children())) {
            if (!(child instanceof Button)) continue;
            //? >=1.17
            removeWidget(child);
            //? else
            //~ children.remove(child);
            //~ buttons.remove(child);
            //? end
        }
        Phone.tell(Phone.MENU_OPEN);
    }

    @Override
    public void removed() {
        super.removed();
        Phone.tell(Phone.MENU_CLOSED);
    }

    //? >=1.20.2
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
    //? else
    //~ @Override
    //~ public void extractBackground(GuiGraphicsExtractor graphics) {
    //? end
        // Elements are placed against the real picture, so nothing is blurred or dimmed.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float passed = last == 0 ? 0 : (now - last) / 1e9f;
        last = now;
        canvas.on(graphics).glassHere();
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        canvas.above();
        canvas.begin();
        HudBar.Action action = bar.frame(canvas, passed, canvas.pointerX(), canvas.pointerY(), Snapping.on(), GlassMod.TOUCH);
        GlassRenderer.queue(bar.shapes());
        canvas.end();
        switch (action) {
            case SNAP -> Snapping.flip();
            case MENU -> minecraft.execute(() -> ScreenSwap.show(menu));
            case DONE -> minecraft.execute(() -> ScreenSwap.show(null));
            default -> {
            }
        }
    }

    //? >=1.21.9
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return pressed(event.button()) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return released() || super.mouseReleased(event);
    }
    //? else
    //~ @Override
    //~ public boolean mouseClicked(double x, double y, int button) {
    //~     return pressed(button) || super.mouseClicked(x, y, button);
    //~ }
    //~
    //~ @Override
    //~ public boolean mouseReleased(double x, double y, int button) {
    //~     return released() || super.mouseReleased(x, y, button);
    //~ }
    //? end

    private boolean pressed(int button) {
        onBar = button == InputConstants.MOUSE_BUTTON_LEFT && bar.covers(canvas.pointerX(), canvas.pointerY());
        if (onBar) bar.press();
        return onBar;
    }

    private boolean released() {
        if (!onBar) return false;
        onBar = false;
        bar.release();
        return true;
    }

    @Override
    public void onClose() {
        ScreenSwap.show(menu);
    }
}
