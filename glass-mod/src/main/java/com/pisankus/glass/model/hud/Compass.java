package com.pisankus.glass.model.hud;

import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.Value;
import com.pisankus.glass.ui.Icon;

/** A strip with the points of the compass that turns with the player. */
final class Compass extends Panel {
    private static final String[] POINTS = {"s", "sw", "w", "nw", "n", "ne", "e", "se"};
    private final Value.Number wide = number("wide", 180, 100, 320, 10, "");
    private final Value.Flag degrees = flag("degrees", true);

    Compass() {
        super("compass", Icon.COMPASS);
        home(0.5f, 0, 0, 4);
    }

    /** The direction in words: "North". */
    static String word(float yaw) {
        return Lang.get("pisan.hud.point." + POINTS[Math.floorMod(Math.round(yaw / 45), 8)]);
    }

    @Override
    protected void measure(Pen pen, Facts facts, boolean sample) {
        w = wide.asFloat();
        h = degrees.on() ? 28 : 18;
    }

    @Override
    protected void draw(Pen pen, Facts facts, boolean sample) {
        sheet(pen);
        float yaw = facts.yaw();
        for (int at = 0; at < 360; at += 15) {
            float away = ((at - yaw) % 360 + 540) % 360 - 180;
            float x = w / 2 + away * 1.1f;
            float edge = Math.min(1, (w / 2 - Math.abs(away * 1.1f)) / 26);
            if (edge <= 0.05f || x < 6 || x > w - 6) continue;
            int fade = Math.round(255 * edge) << 24;
            if (at % 45 != 0) {
                pen.panel(x - 0.5f, 5, 1, 5, 0, fade & 0xFF000000 | 0xB0B8BE);
                continue;
            }
            String point = Lang.get("pisan.hud.short." + POINTS[at / 45]);
            boolean main = at % 90 == 0;
            int colour = main ? ink.argb() & 0xFFFFFF : 0xB0B8BE;
            pen.text(point, x - pen.measure(point) / 2f + 0.5f, 5, fade | colour, shadow.on());
        }
        pen.panel(w / 2 - 0.5f, 1, 1, 3, 0, ink.argb());
        if (degrees.on()) {
            String text = Math.floorMod(Math.round(yaw) + 180, 360) + "°";
            write(pen, text, (w - pen.measure(text)) / 2 + 1, 17);
        }
    }
}
