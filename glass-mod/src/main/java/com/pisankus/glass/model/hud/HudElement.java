package com.pisankus.glass.model.hud;

import com.pisankus.glass.model.Feature;
import com.pisankus.glass.model.Value;

/** Something on the screen while playing that the player can put where they like. */
public abstract class HudElement extends Feature {
    /** Of the window: 0 is its left or top edge, 1 the other one. Growing elements grow away from it. */
    private float anchorX;
    private float anchorY;
    private float offsetX;
    private float offsetY;
    private boolean placed;
    private final Value.Text place;
    protected final Value.Number scale;
    /** Its size before it is scaled; set by {@link #measure}. */
    protected float w;
    protected float h;

    protected HudElement(String id, String icon) {
        super(id, icon);
        // Not a line in the menu: the editor is for this.
        place = new Value.Text(id + ".place", "");
        scale = number("scale", 1, 0.5, 3, 0.05, "%");
        common = values.size();
        read(place.get());
    }

    /** Where it starts out. It moves aside if something else is there already. */
    protected final void home(float anchorX, float anchorY, float offsetX, float offsetY) {
        if (placed) return;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }

    private void read(String saved) {
        String[] parts = saved.split(" ");
        if (parts.length != 4) return;
        try {
            anchorX = Float.parseFloat(parts[0]);
            anchorY = Float.parseFloat(parts[1]);
            offsetX = Float.parseFloat(parts[2]);
            offsetY = Float.parseFloat(parts[3]);
            placed = true;
        } catch (NumberFormatException broken) {
            // Then it starts where it did the first time.
        }
    }

    /** Works out {@link #w} and {@link #h}. With {@code sample} it shows something even if there is nothing to show. */
    protected abstract void measure(Pen pen, Facts facts, boolean sample);

    /** Draws itself from 0, 0 to {@link #w}, {@link #h}. */
    protected abstract void draw(Pen pen, Facts facts, boolean sample);

    /** Whether the game draws this and it is only moved. */
    public boolean belongsToGame() {
        return false;
    }

    public final float scale() {
        return scale.asFloat();
    }

    public final void scale(double to) {
        scale.set(to);
    }

    public final float width() {
        return w * scale();
    }

    public final float height() {
        return h * scale();
    }

    public final float left(float screen) {
        return Math.max(0, Math.min(screen - width(), anchorX * (screen - width()) + offsetX));
    }

    public final float top(float screen) {
        return Math.max(0, Math.min(screen - height(), anchorY * (screen - height()) + offsetY));
    }

    /** Puts its corner there. It then keeps its distance to whichever edge or middle of the window is closest. */
    public final void moveTo(float x, float y, float screenW, float screenH) {
        anchorX = nearest(x, width(), screenW);
        anchorY = nearest(y, height(), screenH);
        offsetX = x - anchorX * (screenW - width());
        offsetY = y - anchorY * (screenH - height());
        placed = true;
        place.set(String.format(java.util.Locale.ROOT, "%.1f %.1f %.2f %.2f", anchorX, anchorY, offsetX, offsetY));
    }

    private static float nearest(float at, float size, float screen) {
        float middle = (at + size / 2) / screen;
        return middle < 1 / 3f ? 0 : middle > 2 / 3f ? 1 : 0.5f;
    }

    public final boolean placed() {
        return placed;
    }

    /** Draws it where it belongs. */
    final void show(Pen pen, Facts facts, boolean sample) {
        measure(pen, facts, sample);
        if (w <= 0 || h <= 0) return;
        pen.push(left(pen.width()), top(pen.height()), scale());
        try {
            draw(pen, facts, sample);
        } finally {
            pen.pop();
        }
    }

    @Override
    public void set(boolean on) {
        if (on && !on()) Hud.settle(this);
        super.set(on);
    }
}
