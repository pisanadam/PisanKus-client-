package com.pisankus.glass.mc;

import com.mojang.blaze3d.platform.InputConstants;
import com.pisankus.glass.model.hud.HudElement;
import com.pisankus.glass.ui.HudBar;
import com.pisankus.glass.ui.HudEditor;
import com.pisankus.glass.ui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
//? >=1.21.9
import net.minecraft.client.input.MouseButtonEvent;
//? end
import net.minecraft.network.chat.Component;

/** The game's side of {@link HudEditor}: the untouched game, the HUD over it, and a strip of glass with the buttons. */
final class GlassHudEditor extends Screen {
    private final Screen menu;
    private final HudBar bar = new HudBar(GlassMod.look, true);
    private final HudEditor editor = new HudEditor();
    private final GameCanvas canvas = new GameCanvas();
    private long last;
    private boolean onBar;

    GlassHudEditor(Screen menu) {
        super(Component.translatable("pisankus.glass.edit_hud"));
        this.menu = menu;
    }

    @Override
    public void init() {
        super.init();
        Phone.tell(Phone.MENU_OPEN);
    }

    @Override
    public void removed() {
        super.removed();
        GlassMod.save();
        Phone.tell(Phone.MENU_CLOSED);
    }

    //? >=1.20.2
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics/*, int mouseX, int mouseY, float delta*/) {
    //? else
    //~ @Override
    //~ public void extractBackground(GuiGraphicsExtractor graphics) {
    //? end
        // Elements are placed against the real picture, so nothing is blurred or dimmed.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics/*, int mouseX, int mouseY, float delta*/) {
        long now = System.nanoTime();
        float passed = last == 0 ? 0 : (now - last) / 1e9f;
        last = now;
        canvas.on(graphics).glassHere();
        float gui = gui();
        editor.frame(GameHud.PEN.on(graphics), GameHud.FACTS, canvas.pointerX() / gui, canvas.pointerY() / gui, GlassMod.look.accent(), GlassMod.TOUCH);
        canvas.above();
        canvas.begin();
        HudBar.Action action = bar.frame(canvas, passed, canvas.pointerX(), canvas.pointerY(), HudEditor.snapping(), GlassMod.TOUCH);
        if (!Ui.plain) GlassRenderer.queue(bar.shapes());
        canvas.end();
        switch (action) {
            case SNAP -> HudEditor.flipSnapping();
            case MENU -> minecraft.execute(() -> minecraft.gui.setScreen(menu));
            case DONE -> minecraft.execute(() -> minecraft.gui.setScreen(null));
            default -> {
            }
        }
    }

    //? >=1.21.9
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return pressed(event.button());
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return released();
    }
    //? else
    //~ @Override
    //~ public boolean mouseClicked(double x, double y, int button) {
    //~     return pressed(button);
    //~ }
    //~
    //~ @Override
    //~ public boolean mouseReleased(double x, double y, int button) {
    //~     return released();
    //~ }
    //? end

    private float gui() {
        return (float) minecraft.getWindow().getGuiScale();
    }

    private boolean pressed(int button) {
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            HudElement pointed = editor.pointed(width, height);
            if (pointed != null) minecraft.gui.setScreen(new GlassScreen(null).show(pointed));
            return true;
        }
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return true;
        onBar = bar.covers(canvas.pointerX(), canvas.pointerY());
        if (onBar) bar.press();
        else editor.press(width, height, GlassMod.TOUCH);
        return true;
    }

    private boolean released() {
        if (onBar) bar.release();
        else editor.release();
        onBar = false;
        return true;
    }

    //? >=1.20.2
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double amount) {
    //? else
    //~ @Override
    //~ public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
    //? end
        editor.scroll((float) amount, width, height);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(menu);
    }
}
