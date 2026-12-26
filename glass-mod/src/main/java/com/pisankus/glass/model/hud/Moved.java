package com.pisankus.glass.model.hud;

/** Part of the game's own interface. While it is switched on, the game draws it here instead of where it usually is. */
public final class Moved extends HudElement {
    private final float fullW;
    private final float fullH;
    private final float usualX;
    private final float usualY;
    private final float anchorX;
    private final float anchorY;

    /** Size and place are those the game gives it, roughly: they are for the frame in the editor. */
    Moved(String id, String icon, float w, float h, float anchorX, float anchorY, float offsetX, float offsetY) {
        super(id, icon);
        this.w = fullW = w;
        this.h = fullH = h;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        usualX = offsetX;
        usualY = offsetY;
        home(anchorX, anchorY, offsetX, offsetY);
    }

    @Override
    public boolean belongsToGame() {
        return true;
    }

    /** Calls {@code push} with how the game's drawing has to be moved: it scales by the third after moving by the first two. */
    public float[] shift(float screenW, float screenH) {
        float naturalX = anchorX * (screenW - fullW) + usualX;
        float naturalY = anchorY * (screenH - fullH) + usualY;
        return new float[]{left(screenW) - naturalX * scale(), top(screenH) - naturalY * scale(), scale()};
    }

    @Override
    protected void measure(Pen pen, Facts facts, boolean sample) {
    }

    @Override
    protected void draw(Pen pen, Facts facts, boolean sample) {
        pen.panel(0, 0, w, h, 4, 0x33FFFFFF);
        String name = name();
        pen.text(name, (w - pen.measure(name)) / 2, h / 2 - 4, 0xFFFFFFFF, true);
    }
}
