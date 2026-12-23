package com.pisankus.glass.mc;

import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.hud.Position;
import cc.polyfrost.oneconfig.internal.hud.HudCore;
import cc.polyfrost.oneconfig.libs.universal.UMatrixStack;
import com.pisankus.glass.polyfrost.OneConfigSource;
import com.pisankus.glass.ui.HudBar;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Moves and resizes the elements of OneConfig's mods over the untouched game. OneConfig has an editor of its own, but it
 * always snaps, cannot open an element's settings, and leads back to OneConfig's menu.
 */
final class GlassHudEditor extends GuiScreen {
    private static final int EDGE = 0x8CFFFFFF;
    private static final int LOCKED = 0x8CFF6060;
    /** Kept while the game runs, like in the newer versions. */
    private static boolean snapping = true;

    private final GlassScreen menu;
    private final HudBar bar = new HudBar(GlassMod.look, true);
    private final GameCanvas canvas = new GameCanvas();
    private long last;
    private boolean onBar;
    private Hud chosen;
    private boolean moving;
    private boolean sizing;
    private float holdX;
    private float holdY;
    /** Where a line is drawn to show what the element snapped to, or NaN. */
    private float guideX = Float.NaN;
    private float guideY = Float.NaN;

    GlassHudEditor(GlassScreen menu) {
        this.menu = menu;
    }

    @Override
    public void initGui() {
        HudCore.editing = true;
        Keyboard.enableRepeatEvents(true);
        Phone.tell(Phone.MENU_OPEN);
    }

    @Override
    public void onGuiClosed() {
        HudCore.editing = false;
        Keyboard.enableRepeatEvents(false);
        OneConfigSource.save();
        ScreenSwap.left();
        Phone.tell(Phone.MENU_CLOSED);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private static float pointerX() {
        return Game.pointerX() / Game.guiScale();
    }

    private static float pointerY() {
        return Game.pointerY() / Game.guiScale();
    }

    /** How near the pointer has to be to grab a corner, a finger being less exact. */
    private static float reach() {
        return GlassMod.TOUCH ? 14 : 5;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float passed = last == 0 ? 0 : (now - last) / 1e9f;
        last = now;
        drag();
        for (Hud hud : HudCore.huds.values()) {
            if (hud.isEnabled()) hud.drawAll(new UMatrixStack(), true);
        }
        Paint2D.begin(Game.width(), Game.height());
        try {
            outlines();
        } finally {
            Paint2D.end();
        }

        canvas.begin();
        HudBar.Action action;
        try {
            action = bar.frame(canvas, passed, canvas.pointerX(), canvas.pointerY(), snapping, GlassMod.TOUCH);
            GlassRenderer.queue(bar.shapes());
        } finally {
            canvas.end();
        }
        switch (action) {
            case SNAP -> snapping = !snapping;
            case MENU -> mc.addScheduledTask(() -> ScreenSwap.show(menu));
            case DONE -> mc.addScheduledTask(() -> ScreenSwap.show(null));
            default -> {
            }
        }
    }

    private void outlines() {
        float scale = Game.guiScale();
        int accent = GlassMod.look.accent();
        int line = Math.max(1, Math.round(Game.height() / 1080f));
        Hud over = moving || sizing ? chosen : at(pointerX(), pointerY());
        for (Hud hud : HudCore.huds.values()) {
            if (!hud.isEnabled()) continue;
            Position place = hud.position;
            float x0 = Math.round(place.getX() * scale) - line;
            float y0 = Math.round(place.getY() * scale) - line;
            float x1 = Math.round(place.getRightX() * scale) + line;
            float y1 = Math.round(place.getBottomY() * scale) + line;
            boolean marked = hud == chosen || hud == over;
            int colour = hud.isLocked() ? LOCKED : marked ? accent : EDGE;
            if (marked) Paint2D.rect(x0, y0, x1, y1, colour & 0xFFFFFF | 0x2E000000);
            Paint2D.rect(x0, y0, x1, y0 + line, colour);
            Paint2D.rect(x0, y1 - line, x1, y1, colour);
            Paint2D.rect(x0, y0 + line, x0 + line, y1 - line, colour);
            Paint2D.rect(x1 - line, y0 + line, x1, y1 - line, colour);
            if (hud == chosen && !hud.isLocked()) {
                float half = Math.max(4, scale * 2) * (GlassMod.TOUCH ? 1.8f : 1);
                Paint2D.rect(x1 - half, y1 - half, x1 + half, y1 + half, 0xFFFFFFFF);
                Paint2D.rect(x1 - half + line, y1 - half + line, x1 + half - line, y1 + half - line, accent);
            }
        }
        if (!Float.isNaN(guideX)) Paint2D.rect(Math.round(guideX * scale), 0, Math.round(guideX * scale) + line, Game.height(), accent);
        if (!Float.isNaN(guideY)) Paint2D.rect(0, Math.round(guideY * scale), Game.width(), Math.round(guideY * scale) + line, accent);
    }

    // --- Moving things ---

    private void drag() {
        guideX = guideY = Float.NaN;
        if (chosen == null || !moving && !sizing) return;
        Position place = chosen.position;
        if (sizing) {
            float plain = place.getWidth() / chosen.getScale();
            if (plain <= 0) return;
            float right = pointerX() - holdX;
            if (snapping) {
                guideX = nearest(right, 0, lines(true));
                if (!Float.isNaN(guideX)) right = guideX;
            }
            chosen.setScale(Math.max(0.3f, Math.min(10, (right - place.getX()) / plain)), true);
            return;
        }
        float x = pointerX() - holdX;
        float y = pointerY() - holdY;
        if (snapping) {
            guideX = nearest(x, place.getWidth(), lines(true));
            if (!Float.isNaN(guideX)) x = guideX - side(x, place.getWidth(), guideX);
            guideY = nearest(y, place.getHeight(), lines(false));
            if (!Float.isNaN(guideY)) y = guideY - side(y, place.getHeight(), guideY);
        }
        move(place, x, y);
    }

    private void move(Position place, float x, float y) {
        place.setPosition(Math.max(0, Math.min(width - place.getWidth(), x)), Math.max(0, Math.min(height - place.getHeight(), y)));
    }

    /** What there is to line up with: the edges and the middle of the screen and of every other element. */
    private List<Float> lines(boolean across) {
        float end = across ? width : height;
        List<Float> lines = new ArrayList<>(List.of(0f, end / 2, end));
        for (Hud hud : HudCore.huds.values()) {
            if (hud == chosen || !hud.isEnabled()) continue;
            Position place = hud.position;
            lines.add(across ? place.getX() : place.getY());
            lines.add(across ? place.getCenterX() : place.getCenterY());
            lines.add(across ? place.getRightX() : place.getBottomY());
        }
        return lines;
    }

    private static float nearest(float at, float size, List<Float> lines) {
        float found = Float.NaN;
        float closest = 10 / Game.guiScale();
        for (float line : lines) {
            float away = Math.abs(at + side(at, size, line) - line);
            if (away < closest) {
                closest = away;
                found = line;
            }
        }
        return found;
    }

    /** Which part of an element is nearest to a line: its start, its middle or its end, counted from the start. */
    private static float side(float at, float size, float line) {
        float best = 0;
        for (float part : new float[]{size / 2, size}) {
            if (Math.abs(at + part - line) < Math.abs(at + best - line)) best = part;
        }
        return best;
    }

    /** The smallest element there, since a large one may lie over it. */
    private static Hud at(float x, float y) {
        Hud found = null;
        for (Hud hud : HudCore.huds.values()) {
            Position place = hud.position;
            if (!hud.isEnabled() || x < place.getX() || x > place.getRightX() || y < place.getY() || y > place.getBottomY()) continue;
            if (found == null || place.getWidth() * place.getHeight() < found.position.getWidth() * found.position.getHeight()) found = hud;
        }
        return found;
    }

    // --- Input ---

    @Override
    public void handleMouseInput() throws IOException {
        int button = Mouse.getEventButton();
        if (button < 0) return;
        if (Mouse.getEventButtonState()) pressed(button);
        else if (button == 0) released();
    }

    private void pressed(int button) {
        if (button == 0 && bar.covers(canvas.pointerX(), canvas.pointerY())) {
            onBar = true;
            bar.press();
            return;
        }
        float x = pointerX();
        float y = pointerY();
        if (button == 1) {
            Hud hud = at(x, y);
            if (hud != null && menu.showHud(hud)) ScreenSwap.show(menu);
            return;
        }
        if (button != 0) return;
        if (chosen != null && !chosen.isLocked() && Math.abs(x - chosen.position.getRightX()) <= reach()
                && Math.abs(y - chosen.position.getBottomY()) <= reach()) {
            sizing = true;
            holdX = x - chosen.position.getRightX();
            return;
        }
        chosen = at(x, y);
        if (chosen == null || chosen.isLocked()) return;
        moving = true;
        holdX = x - chosen.position.getX();
        holdY = y - chosen.position.getY();
    }

    private void released() {
        moving = sizing = false;
        if (!onBar) return;
        onBar = false;
        bar.release();
    }

    @Override
    protected void keyTyped(char typed, int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            ScreenSwap.show(menu);
            return;
        }
        if (chosen == null || chosen.isLocked() || moving) return;
        Position place = chosen.position;
        switch (key) {
            case Keyboard.KEY_LEFT -> move(place, place.getX() - 1, place.getY());
            case Keyboard.KEY_RIGHT -> move(place, place.getX() + 1, place.getY());
            case Keyboard.KEY_UP -> move(place, place.getX(), place.getY() - 1);
            case Keyboard.KEY_DOWN -> move(place, place.getX(), place.getY() + 1);
            default -> {
            }
        }
    }
}
