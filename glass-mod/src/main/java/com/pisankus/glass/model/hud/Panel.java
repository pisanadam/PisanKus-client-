package com.pisankus.glass.model.hud;

import com.pisankus.glass.model.Value;

/** An element with words on a sheet of its own. */
abstract class Panel extends HudElement {
    protected static final int LINE = 10;
    protected final Value.Ink ink;
    protected final Value.Flag shadow;
    protected final Value.Flag back;
    protected final Value.Ink backInk;
    protected final Value.Number round;

    Panel(String id, String icon) {
        super(id, icon);
        ink = ink("text", 0xFFFFFFFF);
        shadow = flag("shadow", true);
        back = flag("back", true);
        backInk = ink("backColor", 0x66000000).when(() -> back.on());
        round = number("round", 4, 0, 10, 1, "").when(() -> back.on());
        common = values.size();
    }

    protected final void sheet(Pen pen) {
        if (back.on()) pen.panel(0, 0, w, h, round.asFloat(), backInk.argb());
    }

    /** With a rainbow, every letter is a step further along it. */
    protected final void write(Pen pen, String text, float x, float y) {
        write(pen, text, x, y, ink);
    }

    protected final void write(Pen pen, String text, float x, float y, Value.Ink ink) {
        if (!ink.cycling()) {
            pen.text(text, x, y, ink.argb(), shadow.on());
            return;
        }
        for (int i = 0; i < text.length(); ) {
            int end = i + Character.charCount(text.codePointAt(i));
            String letter = text.substring(i, end);
            pen.text(letter, x, y, ink.argb((x + y) / 160), shadow.on());
            x += pen.measure(letter);
            i = end;
        }
    }
}
