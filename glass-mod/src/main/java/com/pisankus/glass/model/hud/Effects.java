package com.pisankus.glass.model.hud;

import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.Value;
import com.pisankus.glass.ui.Icon;

import java.util.ArrayList;
import java.util.List;

/** The potion effects on the player and how long they last. */
final class Effects extends Panel {
    private static final String[] LEVELS = {"", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};
    private final Value.Pick mode = pick("mode", "both", "icons", "words");
    private final Value.Flag blink = flag("blink", true);
    private final Value.Flag bad = flag("bad", true);
    private List<Facts.Effect> effects = List.of();

    Effects() {
        super("potions", Icon.FLASK);
        home(1, 0.5f, -4, 0);
    }

    @Override
    protected void measure(Pen pen, Facts facts, boolean sample) {
        List<Facts.Effect> all = new ArrayList<>();
        for (Facts.Effect effect : facts.effects()) if (bad.on() || effect.good()) all.add(effect);
        effects = all;
        if (all.isEmpty() && sample) effects = List.of(new Facts.Effect(null, Lang.get("pisan.hud.effect"), 1, 1840, true));
        if (effects.isEmpty()) {
            w = 0;
            return;
        }
        float widest = 0;
        for (Facts.Effect effect : effects) {
            widest = Math.max(widest, pen.measure(time(effect)));
            if (!mode.is("icons")) widest = Math.max(widest, pen.measure(name(effect)));
        }
        w = widest + (mode.is("words") ? 10 : 28);
        h = effects.size() * 22 + 2;
    }

    private static String name(Facts.Effect effect) {
        return effect.name() + (effect.level() < LEVELS.length ? LEVELS[Math.max(0, effect.level())] : " " + (effect.level() + 1));
    }

    private static String time(Facts.Effect effect) {
        return effect.ticks() < 0 ? "∞" : Meter.clock(effect.ticks() * 50L, false);
    }

    @Override
    protected void draw(Pen pen, Facts facts, boolean sample) {
        sheet(pen);
        float x = mode.is("words") ? 5 : 23;
        for (int i = 0; i < effects.size(); i++) {
            Facts.Effect effect = effects.get(i);
            float y = 2 + i * 22;
            if (!mode.is("words") && effect.icon() != null) pen.effect(effect.icon(), 3, y + 1);
            boolean ending = blink.on() && effect.ticks() >= 0 && effect.ticks() < 200 && System.currentTimeMillis() % 700 < 280;
            if (!mode.is("icons")) write(pen, name(effect), x, y + 2);
            if (!ending) pen.text(time(effect), x, mode.is("icons") ? y + 7 : y + 12, 0xFFB8C4CC, shadow.on());
        }
    }
}
