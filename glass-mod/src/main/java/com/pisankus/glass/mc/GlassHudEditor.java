package com.pisankus.glass.mc;

import com.mojang.blaze3d.platform.InputConstants;
import com.pisankus.glass.ui.HudBar;
import io.github.axolotlclient.modules.hud.HudEditScreen;
import io.github.axolotlclient.modules.hud.HudManagerCommon;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.List;

/** AxolotlClient's HUD editor over the untouched game, with its grey buttons traded for a strip of glass. */
final class GlassHudEditor extends HudEditScreen {
    private final Screen menu;
    private final HudBar bar = new HudBar(GlassMod.look);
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
            if (child instanceof Button) removeWidget(child);
        }
        Phone.tell(Phone.MENU_OPEN);
    }

    @Override
    public void removed() {
        super.removed();
        Phone.tell(Phone.MENU_CLOSED);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        // Elements are placed against the real picture, so nothing is blurred or dimmed.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float passed = last == 0 ? 0 : (now - last) / 1e9f;
        last = now;
        graphics.blurBeforeThisStratum();
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.nextStratum();
        canvas.on(graphics).begin();
        HudBar.Action action = bar.frame(canvas, passed, pointerX(), pointerY(), HudManagerCommon.getInstance().isSnappingEnabled(),
                GlassMod.TOUCH);
        canvas.end();
        GlassRenderer.queue(bar.shapes());
        switch (action) {
            case SNAP -> HudManagerCommon.getInstance().toggleSnapping();
            case MENU -> minecraft.execute(() -> ScreenSwap.show(menu));
            case DONE -> minecraft.execute(() -> ScreenSwap.show(null));
            default -> {
            }
        }
    }

    private float pointerX() {
        return (float) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()) * minecraft.getWindow().getGuiScale();
    }

    private float pointerY() {
        return (float) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()) * minecraft.getWindow().getGuiScale();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        onBar = event.button() == InputConstants.MOUSE_BUTTON_LEFT && bar.covers(pointerX(), pointerY());
        if (onBar) {
            bar.press();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (onBar) {
            onBar = false;
            bar.release();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        ScreenSwap.show(menu);
    }
}
