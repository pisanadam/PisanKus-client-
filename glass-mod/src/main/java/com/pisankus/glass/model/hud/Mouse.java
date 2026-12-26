package com.pisankus.glass.model.hud;

import com.pisankus.glass.ui.Icon;

/** A dot that goes where the mouse goes. */
final class Mouse extends Panel {
    Mouse() {
        super("mouse", Icon.POINTER);
        home(0, 0, 4, 4);
    }

    @Override
    protected void measure(Pen pen, Facts facts, boolean sample) {
        w = 48;
        h = 32;
    }

    @Override
    protected void draw(Pen pen, Facts facts, boolean sample) {
        sheet(pen);
        pen.panel(w / 2 - 1, h / 2 - 1, 2, 2, 0, 0x66FFFFFF);
        float x = w / 2 + Meter.turnX * (w / 2 - 5);
        float y = h / 2 + Meter.turnY * (h / 2 - 5);
        pen.panel(x - 3, y - 3, 6, 6, 3, ink.argb());
    }
}
