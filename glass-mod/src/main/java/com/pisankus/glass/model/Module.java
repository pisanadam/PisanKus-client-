package com.pisankus.glass.model;

import java.util.ArrayList;
import java.util.List;

/** One card in the menu: a feature with an optional switch, its settings, and the features nested under it. */
public final class Module {
    public final String id;
    public final String name;
    public final String about;
    public final String icon;
    public Setting.Toggle toggle;
    public final List<Setting> settings = new ArrayList<>();
    public final List<Module> children = new ArrayList<>();
    /** What the mod itself knows this module as, to open its own screen or to find it again. */
    public Object origin;
    /** For cards that lead somewhere else instead of having a page. */
    public Runnable action;

    public Module(String id, String name, String about, String icon) {
        this.id = id;
        this.name = name;
        this.about = about;
        this.icon = icon;
    }

    public boolean hasPage() {
        return !settings.isEmpty() || !children.isEmpty();
    }

    public boolean on() {
        return toggle != null && toggle.on() && !toggle.locked();
    }

    public boolean changed() {
        return settings.stream().anyMatch(Setting::changed) || children.stream().anyMatch(Module::changed);
    }

    public void reset() {
        settings.forEach(Setting::reset);
        children.forEach(Module::reset);
    }
}
