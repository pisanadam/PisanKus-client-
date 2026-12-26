package com.pisankus.glass.model.hud;

import com.pisankus.glass.model.Value;
import com.pisankus.glass.ui.Icon;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** How many of the things a fight is decided by are left. */
final class Counter extends Panel {
    private final Map<String, Value.Flag> wanted = new LinkedHashMap<>();
    private final Value.Pick lay = pick("lay", "row", "column");
    private final Value.Flag empty = flag("empty", false);
    private final List<Object> stacks = new ArrayList<>();
    private final List<String> counts = new ArrayList<>();

    Counter() {
        super("counter", Icon.PACKAGE);
        for (String id : new String[]{"totem_of_undying", "golden_apple", "enchanted_golden_apple", "ender_pearl", "end_crystal",
                "obsidian", "respawn_anchor", "glowstone", "arrow", "potion", "experience_bottle", "wind_charge", "cobweb"}) {
            wanted.put(id, flag(id, List.of("totem_of_undying", "golden_apple", "ender_pearl", "arrow", "potion").contains(id)));
        }
        home(0.5f, 1, 120, -4);
    }

    @Override
    protected void measure(Pen pen, Facts facts, boolean sample) {
        stacks.clear();
        counts.clear();
        for (Map.Entry<String, Value.Flag> entry : wanted.entrySet()) {
            if (!entry.getValue().on()) continue;
            int count = facts.count(entry.getKey());
            Object stack = count > 0 || empty.on() || sample ? facts.item(entry.getKey()) : null;
            if (stack == null) continue;
            stacks.add(stack);
            counts.add("" + count);
        }
        boolean row = lay.is("row");
        w = stacks.isEmpty() ? 0 : row ? stacks.size() * 19 + 3 : 21;
        h = row ? 21 : stacks.size() * 19 + 3;
    }

    @Override
    protected void draw(Pen pen, Facts facts, boolean sample) {
        sheet(pen);
        for (int i = 0; i < stacks.size(); i++) {
            pen.item(stacks.get(i), lay.is("row") ? 3 + i * 19 : 3, lay.is("row") ? 3 : 3 + i * 19, counts.get(i));
        }
    }
}
