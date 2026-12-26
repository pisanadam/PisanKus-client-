package com.pisankus.glass.model.hud;

import com.pisankus.glass.model.Value;
import com.pisankus.glass.ui.Icon;

import java.util.ArrayList;
import java.util.List;

/** Tells what the player picked up and lost, for a few seconds. */
final class Changes extends Panel {
    private final Value.Number stay = number("stay", 3, 1, 10, 0.5, " s");
    private List<Meter.Change> shown = List.of();

    Changes() {
        super("items", Icon.BACKPACK);
        home(1, 1, -4, -110);
    }

    @Override
    protected void measure(Pen pen, Facts facts, boolean sample) {
        long since = System.currentTimeMillis() - Math.round(stay.get() * 1000);
        shown = new ArrayList<>();
        for (Meter.Change change : Meter.CHANGES) if (change.at() > since) shown.add(change);
        if (shown.isEmpty() && sample) shown = List.of(new Meter.Change(name(), 1, 0));
        float widest = 0;
        for (Meter.Change change : shown) widest = Math.max(widest, pen.measure(line(change)));
        w = shown.isEmpty() ? 0 : widest + 10;
        h = shown.size() * LINE + 7;
    }

    private static String line(Meter.Change change) {
        return (change.amount() > 0 ? "+" : "") + change.amount() + " " + change.name();
    }

    @Override
    protected void draw(Pen pen, Facts facts, boolean sample) {
        sheet(pen);
        for (int i = 0; i < shown.size(); i++) {
            Meter.Change change = shown.get(i);
            pen.text(line(change), 5, 4 + i * LINE, change.amount() > 0 ? 0xFF7CE38B : 0xFFFF7B72, shadow.on());
        }
    }
}
