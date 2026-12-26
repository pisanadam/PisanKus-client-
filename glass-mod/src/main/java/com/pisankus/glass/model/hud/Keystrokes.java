package com.pisankus.glass.model.hud;

import com.pisankus.glass.model.Value;
import com.pisankus.glass.ui.Icon;

import java.util.EnumMap;
import java.util.Map;

/** The keys the player walks and fights with, lit while they are held. */
final class Keystrokes extends Panel {
    private static final float KEY = 20;
    private static final float GAP = 2;
    private static final float WIDE = KEY * 3 + GAP * 2;
    private final Value.Ink held = ink("held", 0xB3FFFFFF);
    private final Value.Ink heldText = ink("heldText", 0xFF101418);
    private final Value.Flag arrows = flag("arrows", false);
    private final Value.Flag buttons = flag("buttons", true);
    private final Value.Flag cps = flag("cps", true).when(buttons::on);
    private final Value.Flag space = flag("space", true);
    private final Value.Flag sneak = flag("sneak", false);
    private final Value.Number fade = number("fade", 90, 0, 400, 10, " ms");
    private final Map<Facts.Key, Float> lit = new EnumMap<>(Facts.Key.class);
    private long last;
    private float passed;

    Keystrokes() {
        super("keystrokes", Icon.KEYBOARD);
        home(0, 0, 4, 4);
    }

    @Override
    protected void measure(Pen pen, Facts facts, boolean sample) {
        w = WIDE;
        h = KEY * 2 + GAP + (buttons.on() ? KEY + GAP : 0) + (space.on() ? 12 + GAP : 0) + (sneak.on() ? 14 + GAP : 0);
    }

    @Override
    protected void draw(Pen pen, Facts facts, boolean sample) {
        long now = System.nanoTime();
        passed = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        float step = KEY + GAP;
        key(pen, facts, Facts.Key.FORWARD, step, 0, KEY, KEY, "▲");
        key(pen, facts, Facts.Key.LEFT, 0, step, KEY, KEY, "◀");
        key(pen, facts, Facts.Key.BACK, step, step, KEY, KEY, "▼");
        key(pen, facts, Facts.Key.RIGHT, step * 2, step, KEY, KEY, "▶");
        float y = step * 2;
        if (buttons.on()) {
            float half = (WIDE - GAP) / 2;
            key(pen, facts, Facts.Key.ATTACK, 0, y, half, KEY, null);
            key(pen, facts, Facts.Key.USE, half + GAP, y, half, KEY, null);
            y += step;
        }
        if (space.on()) {
            key(pen, facts, Facts.Key.JUMP, 0, y, WIDE, 12, "");
            y += 12 + GAP;
        }
        if (sneak.on()) key(pen, facts, Facts.Key.SNEAK, 0, y, WIDE, 14, null);
    }

    private void key(Pen pen, Facts facts, Facts.Key key, float x, float y, float w, float h, String sign) {
        float goal = facts.down(key) ? 1 : 0;
        float at = lit.getOrDefault(key, 0f);
        float most = fade.get() <= 0 ? 1 : passed * 1000 / fade.asFloat();
        at += Math.max(-most, Math.min(most, goal - at));
        lit.put(key, at);
        if (back.on() || at > 0) pen.panel(x, y, w, h, round.asFloat(), mix(back.on() ? backInk.argb() : backInk.argb() & 0xFFFFFF, held.argb(), at));

        int colour = mix(ink.argb((x + y) / 160), heldText.argb(), at);
        boolean mouse = key == Facts.Key.ATTACK || key == Facts.Key.USE;
        if (key == Facts.Key.JUMP) {
            pen.panel(x + w / 2 - 12, y + h / 2 - 0.75f, 24, 1.5f, 0, colour);
            return;
        }
        String text = mouse ? key == Facts.Key.ATTACK ? "LMB" : "RMB" : arrows.on() && sign != null ? sign : facts.keyName(key);
        int clicks = mouse && cps.on() ? Meter.cps(key == Facts.Key.ATTACK) : 0;
        if (clicks > 0) text = clicks + " CPS";
        float size = Math.min(1, (w - 4) / Math.max(1, pen.measure(text)));
        pen.push(x + w / 2, y + h / 2, size);
        pen.text(text, -pen.measure(text) / 2f + 0.5f, -3.5f, colour, shadow.on() && at < 0.5f);
        pen.pop();
    }

    static int mix(int from, int to, float at) {
        int mixed = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            float a = from >>> shift & 255;
            float b = to >>> shift & 255;
            mixed |= Math.round(a + (b - a) * at) << shift;
        }
        return mixed;
    }
}
