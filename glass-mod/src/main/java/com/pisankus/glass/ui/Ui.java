package com.pisankus.glass.ui;

import com.pisankus.glass.ui.Canvas.Face;

import java.util.HashMap;
import java.util.Map;

/**
 * The small immediate-mode toolkit the menu is written in: input of this frame, springs, and drawing in design units.
 * A design unit is {@link #unit} window pixels, so the menu keeps its proportions on every monitor and GUI scale.
 */
public final class Ui {
    public final Shapes shapes = new Shapes();
    public Canvas canvas;
    public float unit = 1;
    public float mouseX = -9999;
    public float mouseY = -9999;
    public boolean down;
    public boolean pressed;
    public boolean released;
    public float scroll;
    /** Set when this machine does not take the glass: the same menu then, out of plain rectangles. */
    public static boolean plain;
    /** Multiplies everything drawn; pages fade with it. */
    public float opacity = 1;

    private final Map<Object, Spring> springs = new HashMap<>();
    private static final Object PAN = new Object();
    private Object active;
    /** Whether what holds the pointer moves with it, like a slider. */
    private boolean grabbed;
    private boolean panning;
    private float panY;
    private boolean clipped;
    private float clipX0;
    private float clipY0;
    private float clipX1;
    private float clipY1;
    private float fade;
    private float dt;

    private static final class Spring {
        float value;
        float velocity;
        long frame;
    }

    private long frame;

    public void begin(Canvas canvas, float unit, float dt, float seconds) {
        this.canvas = canvas;
        this.unit = unit;
        this.dt = Math.min(dt, 0.05f);
        frame++;
        shapes.begin(canvas.width(), canvas.height(), seconds);
        clipped = false;
        opacity = 1;
    }

    public void end() {
        if (released || !down) {
            active = null;
            grabbed = false;
        }
        pressed = false;
        released = false;
        scroll = 0;
        // Things that were not drawn for a while start over, and the map does not grow with every page visited.
        if (frame % 600 == 0) springs.values().removeIf(spring -> frame - spring.frame > 600);
    }

    // --- Movement ---

    /** Follows the target like a weight on a spring. {@code bounce} 1 stops dead, lower overshoots a little. */
    public float spring(Object id, float target, float speed, float bounce) {
        Spring spring = springs.get(id);
        if (spring == null) {
            springs.put(id, spring = new Spring());
            spring.value = target;
        } else if (spring.frame == frame) {
            // Asked again while laying out the same frame; it has moved already.
            return spring.value;
        }
        spring.frame = frame;
        float left = dt;
        while (left > 0) {
            float step = Math.min(left, 1 / 240f);
            left -= step;
            spring.velocity += ((target - spring.value) * speed * speed - 2 * bounce * speed * spring.velocity) * step;
            spring.value += spring.velocity * step;
        }
        if (Math.abs(target - spring.value) < 0.0005f && Math.abs(spring.velocity) < 0.001f) {
            spring.value = target;
            spring.velocity = 0;
        }
        return spring.value;
    }

    public float spring(Object id, float target) {
        return spring(id, target, 22, 1);
    }

    public float speed(Object id) {
        Spring spring = springs.get(id);
        return spring == null ? 0 : spring.velocity;
    }

    public void jump(Object id, float value) {
        Spring spring = springs.computeIfAbsent(id, key -> new Spring());
        spring.value = value;
        spring.velocity = 0;
        spring.frame = frame;
    }

    public float hoverGlow(Object id, boolean hovered) {
        return spring("hover:" + id, hovered ? 1 : 0, 18, 1);
    }

    // --- Pointer ---

    public boolean over(float x, float y, float w, float h) {
        return inside(x, y, w, h);
    }

    private boolean inside(float x, float y, float w, float h) {
        if (clipped && (mouseX < clipX0 || mouseX > clipX1 || mouseY < clipY0 || mouseY > clipY1)) return false;
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    /** True in the frame the pointer is let go over the area it was pressed on. */
    public boolean clicked(Object id, float x, float y, float w, float h) {
        if (pressed && active == null && inside(x, y, w, h)) active = id;
        return released && id.equals(active) && inside(x, y, w, h);
    }

    public boolean held(Object id) {
        return id.equals(active);
    }

    /** Takes the pointer on press and keeps it until release, wherever it goes. */
    public boolean dragging(Object id, float x, float y, float w, float h) {
        if (pressed && active == null && inside(x, y, w, h)) {
            active = id;
            grabbed = true;
        }
        return id.equals(active);
    }

    /**
     * How far a finger moved the page up or down in this frame. A press that wanders off scrolls instead of clicking,
     * unless it began on something that is dragged itself.
     */
    public float pan(float x, float y, float w, float h) {
        if (pressed) {
            panY = mouseY;
            panning = inside(x, y, w, h) && !grabbed;
        }
        if (!down && !released || !panning || grabbed) return 0;
        if (active != PAN) {
            if (Math.abs(mouseY - panY) < 7) return 0;
            active = PAN;
        }
        float moved = mouseY - panY;
        panY = mouseY;
        return moved;
    }

    // --- Scrolling area ---

    public void clip(float x, float y, float w, float h, float fade) {
        clipped = true;
        clipX0 = x;
        clipY0 = y;
        clipX1 = x + w;
        clipY1 = y + h;
        this.fade = fade;
        shapes.clip(x * unit, y * unit, clipX1 * unit, clipY1 * unit);
        canvas.clip(x * unit, y * unit, clipX1 * unit, clipY1 * unit);
    }

    public void unclip() {
        clipped = false;
        canvas.unclip();
    }

    public boolean visible(float y, float h) {
        return !clipped || y + h > clipY0 && y < clipY1;
    }

    private float edgeFade(float y) {
        if (!clipped || fade <= 0) return 1;
        return clamp(Math.min((y - clipY0) / fade, (clipY1 - y) / fade), 0, 1);
    }

    // --- Drawing ---

    public void shape(int kind, float x, float y, float w, float h, float radius, int argb, float strength, float a,
                      float b, float hover) {
        if (!visible(y, h)) return;
        if (plain) {
            Plain.draw(this, kind, x, y, w, h, radius, argb, strength, a);
            return;
        }
        shapes.add(kind, x * unit, y * unit, w * unit, h * unit, radius * unit, argb, strength * opacity, a, b, hover,
                clipped);
    }

    public void card(float x, float y, float w, float h, float radius, int argb, float rim, float hover) {
        shape(Shapes.CARD, x, y, w, h, radius, argb, 1, rim, 0, hover);
    }

    public void fill(float x, float y, float w, float h, float radius, int argb, float gloss, float hover) {
        shape(Shapes.FILL, x, y, w, h, radius, argb, 1, gloss, 0, hover);
    }

    public void line(float x0, float y, float x1, int argb) {
        if (!visible(y, 1)) return;
        float thickness = Math.max(1, Math.round(unit * 0.6f));
        float py = Math.round(y * unit);
        canvas.rect(Math.round(x0 * unit), py, Math.round(x1 * unit), py + thickness, fade(argb, y));
    }

    /** A plain rectangle on whole window pixels. */
    public void rect(float x, float y, float w, float h, int argb) {
        if (!visible(y, h)) return;
        canvas.rect(Math.round(x * unit), Math.round(y * unit), Math.round((x + w) * unit), Math.round((y + h) * unit),
                fade(argb, y + h / 2));
    }

    public float width(String text, Face face, float size) {
        return canvas.measure(text, face, pixels(size)) / unit;
    }

    /** Text whose capitals are centred on {@code cy}. */
    public void text(String text, Face face, float size, float x, float cy, int argb) {
        if (text.isEmpty() || !visible(cy - size, size * 2)) return;
        int colour = fade(argb, cy);
        if (colour >>> 24 < 8) return;
        int px = pixels(size);
        float half = face == Face.ICON ? px * 0.5f : px * 0.364f;
        canvas.text(text, face, px, Math.round(x * unit), Math.round(cy * unit + half), colour);
    }

    public void centred(String text, Face face, float size, float cx, float cy, int argb) {
        text(text, face, size, cx - width(text, face, size) / 2, cy, argb);
    }

    public void icon(String icon, float size, float cx, float cy, int argb) {
        text(icon, Face.ICON, size, cx - pixels(size) / unit / 2, cy, argb);
    }

    /** Shortens text that is too long, ending it with an ellipsis. */
    public String fit(String text, Face face, float size, float room) {
        if (width(text, face, size) <= room) return text;
        int low = 0;
        int high = text.length();
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (width(text.substring(0, middle).stripTrailing() + "…", face, size) <= room) low = middle;
            else high = middle - 1;
        }
        return low == 0 ? "" : text.substring(0, low).stripTrailing() + "…";
    }

    /**
     * Window pixels per design unit: the menu takes up about the same part of every monitor, and nearly all of a phone,
     * where a finger needs larger things to touch.
     */
    public static float unit(Canvas canvas, boolean touch) {
        float fit = touch ? Math.min(canvas.height() / 430f, canvas.width() / 900f)
                : Math.min(canvas.height() / 720f, canvas.width() / 1040f);
        return Math.max(touch ? 0.625f : 1, Math.round(fit * 8) / 8f);
    }

    private int pixels(float size) {
        return Math.max(9, Math.round(size * unit));
    }

    private int fade(int argb, float y) {
        int alpha = Math.round((argb >>> 24) * clamp(opacity, 0, 1) * edgeFade(y));
        return argb & 0xFFFFFF | alpha << 24;
    }

    public static float clamp(float value, float low, float high) {
        return Math.max(low, Math.min(high, value));
    }

    public static float lerp(float from, float to, float amount) {
        return from + (to - from) * amount;
    }

    public static int mix(int from, int to, float amount) {
        float t = clamp(amount, 0, 1);
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            result |= Math.round(lerp(from >>> shift & 255, to >>> shift & 255, t)) << shift;
        }
        return result;
    }

    /** Hue, saturation and brightness, each 0 to 1. Not java.awt.Color: loading AWT next to the game hangs on macOS. */
    public static float[] hsv(int rgb) {
        float r = (rgb >> 16 & 255) / 255f;
        float g = (rgb >> 8 & 255) / 255f;
        float b = (rgb & 255) / 255f;
        float high = Math.max(r, Math.max(g, b));
        float span = high - Math.min(r, Math.min(g, b));
        float hue = 0;
        if (span > 0) {
            if (high == r) hue = (g - b) / span;
            else if (high == g) hue = 2 + (b - r) / span;
            else hue = 4 + (r - g) / span;
            hue = (hue / 6 + 1) % 1;
        }
        return new float[]{hue, high > 0 ? span / high : 0, high};
    }

    public static int rgb(float hue, float saturation, float brightness) {
        int result = 0;
        for (int channel = 0; channel < 3; channel++) {
            float turn = Math.abs((hue + (channel == 0 ? 1 : channel == 1 ? 2 / 3f : 1 / 3f)) % 1 * 6 - 3);
            float value = brightness * lerp(1, clamp(turn - 1, 0, 1), saturation);
            result = result << 8 | Math.round(value * 255);
        }
        return result;
    }

    public static int alpha(int rgb, float alpha) {
        return rgb & 0xFFFFFF | Math.round(clamp(alpha, 0, 1) * 255) << 24;
    }
}
