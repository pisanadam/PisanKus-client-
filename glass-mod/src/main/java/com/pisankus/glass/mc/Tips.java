package com.pisankus.glass.mc;

import com.pisankus.glass.model.Features;

/** Moves the description of an item with the wheel, so that all of a long one can be read. */
public final class Tips {
    private static float x;
    private static float y;
    private static long seen;

    /** A description is about to be drawn. */
    public static void shown() {
        long now = System.currentTimeMillis();
        // Another item, or the same one again: from the start.
        if (now - seen > 200) {
            x = 0;
            y = 0;
        }
        seen = now;
    }

    public static int x() {
        return Features.TOOLTIP.on() ? Math.round(x) : 0;
    }

    public static int y() {
        return Features.TOOLTIP.on() ? Math.round(y) : 0;
    }

    /** The wheel was turned while there is a screen. */
    public static void scroll(double across, double up, boolean sideways) {
        if (!Features.TOOLTIP.on() || System.currentTimeMillis() - seen > 200) return;
        x += (float) (across + (sideways ? up : 0)) * 12;
        y += (float) (sideways ? 0 : up) * 12;
        x = Math.max(-600, Math.min(600, x));
        y = Math.max(-600, Math.min(600, y));
    }

    private Tips() {
    }
}
