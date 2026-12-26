package com.pisankus.glass.ui;

import com.pisankus.glass.model.Store;
import com.pisankus.glass.model.Value;
import com.pisankus.glass.model.hud.Facts;
import com.pisankus.glass.model.hud.Hud;
import com.pisankus.glass.model.hud.HudElement;
import com.pisankus.glass.model.hud.Pen;

/** Moves the parts of the HUD about: drag to place, pull a corner or turn the wheel to resize. Units of the game's interface. */
public final class HudEditor {
    private static final float NEAR = 4;
    private static final float CORNER = 5;
    private static final Value.Flag SNAP = new Value.Flag("editor.snap", true);
    private HudElement held;
    /** Which corner is pulled, as its place in the element: 0 or 1 each. Negative while the whole of it is moved. */
    private float cornerX = -1;
    private float cornerY;
    private float grabX;
    private float grabY;
    private float startScale;
    private float fixedX;
    private float fixedY;
    private float mouseX;
    private float mouseY;
    private float guideX = -1;
    private float guideY = -1;

    public static boolean snapping() {
        return SNAP.on();
    }

    public static void flipSnapping() {
        SNAP.set(!SNAP.on());
    }

    public void frame(Pen pen, Facts facts, float mouseX, float mouseY, int accent, boolean touch) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        guideX = -1;
        guideY = -1;
        float w = pen.width();
        float h = pen.height();
        if (held != null) {
            if (cornerX < 0) move(w, h);
            else resize(w, h);
        }
        Hud.drawAll(pen, facts);

        HudElement over = held != null ? held : at(mouseX, mouseY, w, h);
        for (HudElement element : Hud.ALL) {
            if (!element.on()) continue;
            boolean lit = element == over;
            frame(pen, element.left(w), element.top(h), element.width(), element.height(), lit ? accent : 0x59FFFFFF);
            if (lit || touch) corners(pen, element, w, h, lit ? 0xFFFFFFFF : 0x99FFFFFF);
        }
        if (guideX >= 0) pen.panel(guideX - 0.5f, 0, 0.5f, h, 0, accent);
        if (guideY >= 0) pen.panel(0, guideY - 0.5f, w, 0.5f, 0, accent);
        if (over != null) label(pen, over, w, h);
    }

    private static void frame(Pen pen, float x, float y, float w, float h, int argb) {
        pen.panel(x - 1, y - 1, w + 2, 0.5f, 0, argb);
        pen.panel(x - 1, y + h + 0.5f, w + 2, 0.5f, 0, argb);
        pen.panel(x - 1, y - 0.5f, 0.5f, h + 1, 0, argb);
        pen.panel(x + w + 0.5f, y - 0.5f, 0.5f, h + 1, 0, argb);
    }

    private static void corners(Pen pen, HudElement element, float w, float h, int argb) {
        for (int i = 0; i < 4; i++) {
            float x = element.left(w) + (i & 1) * element.width();
            float y = element.top(h) + (i >> 1) * element.height();
            pen.panel(x - 1.5f, y - 1.5f, 3, 3, 0, argb);
        }
    }

    private static void label(Pen pen, HudElement element, float w, float h) {
        String text = element.name() + "  " + Math.round(element.scale() * 100) + "%";
        float wide = pen.measure(text) + 8;
        float x = Math.max(2, Math.min(w - wide - 2, element.left(w)));
        float y = element.top(h) - 16;
        if (y < 2) y = Math.min(h - 15, element.top(h) + element.height() + 4);
        pen.panel(x, y, wide, 13, 4, 0xD90B1418);
        pen.text(text, x + 4, y + 3, 0xFFFFFFFF, false);
    }

    /** The one on top. */
    private static HudElement at(float x, float y, float w, float h) {
        HudElement found = null;
        for (HudElement element : Hud.ALL) {
            if (!element.on()) continue;
            float left = element.left(w);
            float top = element.top(h);
            boolean inside = x >= left - 3 && x < left + element.width() + 3 && y >= top - 3 && y < top + element.height() + 3;
            // A small one that lies on a large one is the harder to reach, so it goes first.
            if (inside && (found == null || element.width() * element.height() <= found.width() * found.height())) found = element;
        }
        return found;
    }

    public void press(float w, float h, boolean touch) {
        held = at(mouseX, mouseY, w, h);
        if (held == null) return;
        float left = held.left(w);
        float top = held.top(h);
        grabX = mouseX - left;
        grabY = mouseY - top;
        cornerX = -1;
        float reach = touch ? CORNER * 1.8f : CORNER;
        for (int i = 0; i < 4; i++) {
            float x = i & 1;
            float y = i >> 1;
            if (Math.abs(mouseX - left - x * held.width()) > reach || Math.abs(mouseY - top - y * held.height()) > reach) continue;
            cornerX = x;
            cornerY = y;
            startScale = held.scale();
            // The corner across stays where it is.
            fixedX = left + (1 - x) * held.width();
            fixedY = top + (1 - y) * held.height();
            grabX = Math.max(1, Math.abs(mouseX - fixedX));
            grabY = Math.max(1, Math.abs(mouseY - fixedY));
            break;
        }
    }

    public void release() {
        held = null;
        Store.save();
    }

    public void scroll(float amount, float w, float h) {
        HudElement element = at(mouseX, mouseY, w, h);
        if (element == null || held != null) return;
        float x = element.left(w) + element.width() / 2;
        float y = element.top(h) + element.height() / 2;
        element.scale(element.scale() + Math.signum(amount) * 0.05);
        element.moveTo(clamp(x - element.width() / 2, w - element.width()), clamp(y - element.height() / 2, h - element.height()), w, h);
    }

    /** What lies under the pointer, to open its settings. */
    public HudElement pointed(float w, float h) {
        return at(mouseX, mouseY, w, h);
    }

    private void resize(float w, float h) {
        float wide = Math.abs(mouseX - fixedX) / grabX;
        float tall = Math.abs(mouseY - fixedY) / grabY;
        held.scale(Math.round(startScale * Math.max(wide, tall) * 20) / 20.0);
        float x = cornerX == 1 ? fixedX : fixedX - held.width();
        float y = cornerY == 1 ? fixedY : fixedY - held.height();
        held.moveTo(clamp(x, w - held.width()), clamp(y, h - held.height()), w, h);
    }

    private void move(float w, float h) {
        float x = clamp(mouseX - grabX, w - held.width());
        float y = clamp(mouseY - grabY, h - held.height());
        if (SNAP.on()) {
            float[] across = snap(x, held.width(), w, true);
            float[] down = snap(y, held.height(), h, false);
            x = across[0];
            guideX = across[1];
            y = down[0];
            guideY = down[1];
        }
        held.moveTo(clamp(x, w - held.width()), clamp(y, h - held.height()), w, h);
    }

    /** Pulls an edge or the middle to those of the window and of the other elements. Returns the place, and the line it is on. */
    private float[] snap(float at, float size, float screen, boolean across) {
        float[] best = {at, -1};
        float closest = NEAR;
        java.util.List<float[]> lines = new java.util.ArrayList<>();
        lines.add(new float[]{4, 0});
        lines.add(new float[]{screen / 2, 1});
        lines.add(new float[]{screen - 4, 2});
        for (HudElement other : Hud.ALL) {
            if (other == held || !other.on()) continue;
            float from = across ? other.left(screen) : other.top(screen);
            float length = across ? other.width() : other.height();
            lines.add(new float[]{from, 0});
            lines.add(new float[]{from + length, 2});
            lines.add(new float[]{from + length / 2, 1});
            // Right beside it, with a little air.
            lines.add(new float[]{from + length + 2, 0});
            lines.add(new float[]{from - 2, 2});
        }
        for (float[] line : lines) {
            float mine = at + size * line[1] / 2;
            float away = Math.abs(mine - line[0]);
            if (away >= closest) continue;
            closest = away;
            best = new float[]{line[0] - size * line[1] / 2, line[0]};
        }
        return best;
    }

    private static float clamp(float value, float most) {
        return Math.max(0, Math.min(most, value));
    }
}
