package com.pisankus.glass.model.hud;

import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.Value;

import java.util.List;
import java.util.function.BiFunction;

/** One or more lines of text, which is what most of the HUD is. */
class Lines extends Panel {
    private final BiFunction<Lines, Facts, List<String>> source;
    final Value.Flag label;
    private List<String> lines = List.of();

    Lines(String id, String icon, BiFunction<Lines, Facts, List<String>> source) {
        super(id, icon);
        this.source = source;
        label = flag("label", true);
    }

    /** The value alone, or in the words that belong to it: "{} FPS". */
    final String say(String value) {
        return label.on() ? Lang.get("pisan.hud." + id).replace("{}", value) : value;
    }

    @Override
    protected void measure(Pen pen, Facts facts, boolean sample) {
        lines = source.apply(this, facts);
        if (lines.isEmpty() && sample) lines = List.of(name());
        float widest = 0;
        for (String line : lines) widest = Math.max(widest, pen.measure(line));
        w = lines.isEmpty() ? 0 : widest + 10;
        h = lines.size() * LINE + 7;
    }

    @Override
    protected void draw(Pen pen, Facts facts, boolean sample) {
        sheet(pen);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            write(pen, line, lines.size() > 1 ? 5 : (w - pen.measure(line)) / 2, 4 + i * LINE);
        }
    }
}
