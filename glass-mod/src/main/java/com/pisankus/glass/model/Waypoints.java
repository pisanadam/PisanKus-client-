package com.pisankus.glass.model;

import java.util.ArrayList;
import java.util.List;

/** Places the player marked. Kept for each server and world, and each dimension of it. */
public final class Waypoints {
    public record Mark(String world, String name, int x, int y, int z) {
        private String line() {
            return String.join("\t", world, name, "" + x, "" + y, "" + z);
        }
    }

    private static final String KEY = "marks.all";
    private static final int MOST = 200;
    private static List<Mark> marks;
    private static String here = "";

    private static List<Mark> all() {
        if (marks != null) return marks;
        marks = new ArrayList<>();
        for (String line : Store.text(KEY, "").split("\n")) {
            String[] parts = line.split("\t");
            if (parts.length != 5) continue;
            try {
                marks.add(new Mark(parts[0], parts[1], Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), Integer.parseInt(parts[4])));
            } catch (NumberFormatException broken) {
                // Only this one is lost.
            }
        }
        return marks;
    }

    /** Where the player is: the server or world, and the dimension. */
    public static void enter(String world) {
        here = world.replaceAll("\\s", " ");
    }

    public static List<Mark> here() {
        List<Mark> found = new ArrayList<>();
        for (Mark mark : all()) if (mark.world().equals(here)) found.add(mark);
        return found;
    }

    /** Null as a name gives it a number. */
    public static Mark add(String name, double x, double y, double z) {
        if (name == null) name = Lang.get("pisan.mark") + " " + (here().size() + 1);
        Mark mark = new Mark(here, name.replaceAll("\\s", " "), (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        all().add(mark);
        while (all().size() > MOST) all().remove(0);
        keep();
        return mark;
    }

    /** The last place the player died at; there is only ever one of them in a world. */
    public static void died(double x, double y, double z) {
        String name = Lang.get("pisan.mark.death");
        all().removeIf(mark -> mark.world().equals(here) && mark.name().equals(name));
        add(name, x, y, z);
    }

    /** Takes away the marks of this world. */
    static void clear() {
        all().removeIf(mark -> mark.world().equals(here));
        keep();
    }

    private static void keep() {
        List<String> lines = new ArrayList<>();
        for (Mark mark : all()) lines.add(mark.line());
        Store.put(KEY, lines.isEmpty() ? null : String.join("\n", lines));
        Store.save();
    }

    private Waypoints() {
    }
}
