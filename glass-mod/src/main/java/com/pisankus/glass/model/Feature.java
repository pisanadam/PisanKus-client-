package com.pisankus.glass.model;

import java.util.ArrayList;
import java.util.List;

/** Something the client can do: a switch, and what there is to set about it. */
public class Feature {
    public final String id;
    public final String icon;
    protected final Value.Flag on;
    protected final List<Value> values = new ArrayList<>();
    /** How many of the first {@link #values} are about looks that many features share. They come last on the page. */
    protected int common;

    public Feature(String id, String icon) {
        this(id, icon, false);
    }

    public Feature(String id, String icon, boolean standard) {
        this.id = id;
        this.icon = icon;
        on = new Value.Flag(id + ".on", standard);
    }

    /** Whether it is at work. Asked every frame. */
    public final boolean on() {
        return on.on();
    }

    public void set(boolean on) {
        this.on.set(on);
    }

    public final String name() {
        return Lang.get("pisan.mod." + id);
    }

    public final Value.Flag flag(String key, boolean standard) {
        return add(new Value.Flag(id + "." + key, standard));
    }

    public final Value.Number number(String key, double standard, double min, double max, double step, String unit) {
        return add(new Value.Number(id + "." + key, standard, min, max, step, unit));
    }

    public final Value.Pick pick(String key, String... options) {
        return add(new Value.Pick(id + "." + key, options));
    }

    public final Value.Ink ink(String key, int standard) {
        return add(new Value.Ink(id + "." + key, standard, true));
    }

    public final Value.Text text(String key, String standard) {
        return add(new Value.Text(id + "." + key, standard));
    }

    public final Value.Do button(String key, Runnable action) {
        return add(new Value.Do(id + "." + key, action));
    }

    protected final <V extends Value> V add(V value) {
        values.add(value);
        return value;
    }

    /** Its card. */
    public Module module() {
        Module module = new Module(id, name(), Lang.get("pisan.mod." + id + ".about"), icon);
        Setting.Toggle plain = on.row(module.name, module.about);
        module.toggle = new Setting.Toggle(plain.id, plain.name, plain.about) {
            @Override
            public boolean on() {
                return plain.on();
            }

            @Override
            public void set(boolean on) {
                Feature.this.set(on);
            }
        };
        module.origin = this;
        for (Value value : values.subList(common, values.size())) module.settings.add(value.row());
        if (common > 0 && common < values.size()) module.settings.add(new Setting.Title(id + ".look", Lang.get("pisan.set.look")));
        for (Value value : values.subList(0, common)) module.settings.add(value.row());
        return module;
    }
}
