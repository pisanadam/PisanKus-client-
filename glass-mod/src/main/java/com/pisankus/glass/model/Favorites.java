package com.pisankus.glass.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The cards the player put a star on, in the order they did. */
public final class Favorites {
    private static final String KEY = "favorites";

    private static List<String> ids() {
        String saved = Store.text(KEY, "");
        return new ArrayList<>(saved.isEmpty() ? List.of() : Arrays.asList(saved.split(",")));
    }

    public static boolean has(Module module) {
        return ids().contains(module.id);
    }

    public static void flip(Module module) {
        List<String> ids = ids();
        if (!ids.remove(module.id)) ids.add(module.id);
        Store.put(KEY, ids.isEmpty() ? null : String.join(",", ids));
    }

    /** Those of {@code all} that have a star. One that this version of the game does not have keeps its star for others. */
    public static List<Module> of(List<Section> all) {
        List<Module> found = new ArrayList<>();
        for (String id : ids()) {
            Module module = find(all, id);
            if (module != null) found.add(module);
        }
        return found;
    }

    private static Module find(List<Section> all, String id) {
        for (Section section : all) {
            for (Module module : section.modules()) {
                if (module.id.equals(id)) return module;
                for (Module child : module.children) if (child.id.equals(id)) return child;
            }
        }
        return null;
    }

    private Favorites() {
    }
}
