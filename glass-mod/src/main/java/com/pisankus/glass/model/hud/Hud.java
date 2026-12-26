package com.pisankus.glass.model.hud;

import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.Value;
import com.pisankus.glass.ui.Icon;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Everything on the screen while playing. */
public final class Hud {
    public static final List<HudElement> ALL = new ArrayList<>();
    private static final int GAP = 4;
    private static Pen lastPen;
    private static Facts lastFacts;

    // --- Fights ---

    /** Told what the player carries only while it is switched on. */
    public static final HudElement CHANGES = new Changes();

    static {
        add(new Keystrokes());
        lines("cps", Icon.CLICK, new Extra() {
            private Value.Pick mode;

            @Override
            public void options(Lines lines) {
                mode = lines.pick("mode", "both", "left", "right");
            }

            @Override
            public List<String> lines(Lines lines, Facts facts) {
                return List.of(lines.say(mode.is("both") ? Meter.cps(true) + " | " + Meter.cps(false) : "" + Meter.cps(mode.is("left"))));
            }
        });
        lines("reach", Icon.RULER, (lines, facts) -> List.of(lines.say(decimal(Meter.reach(), 2))));
        lines("combo", Icon.SWORDS, (lines, facts) -> List.of(lines.say("" + Meter.combo())));
        add(new Armor());
        add(new Effects());
        add(new Counter());
        lines("strength", Icon.TIMER, (lines, facts) -> List.of(lines.say(Math.round(facts.strength() * 100) + "%")));
        lines("saturation", Icon.FOOD, (lines, facts) -> List.of(lines.say(decimal(facts.saturation(), 1))));
        lines("sprint", Icon.FOOTPRINTS, (lines, facts) -> facts.sneaking() ? List.of(Lang.get("pisan.hud.sneaking"))
                : facts.sprinting() ? List.of(Lang.get("pisan.hud.sprinting")) : List.of());
        add(new Mouse());

        // --- The computer and the server ---

        lines("fps", Icon.GAUGE, (lines, facts) -> List.of(lines.say("" + facts.fps())));
        lines("ping", Icon.SIGNAL, (lines, facts) -> facts.ping() < 0 ? List.of() : List.of(lines.say("" + facts.ping())));
        lines("tps", Icon.ACTIVITY, (lines, facts) -> List.of(lines.say(decimal(Meter.tps(), 1))));
        lines("server", Icon.SERVER, (lines, facts) -> List.of(facts.server() == null ? Lang.get("pisan.hud.alone") : facts.server()));
        lines("players", Icon.USERS, (lines, facts) -> List.of(lines.say("" + facts.players())));
        lines("memory", Icon.MEMORY, (lines, facts) -> {
            Runtime java = Runtime.getRuntime();
            long used = java.totalMemory() - java.freeMemory();
            return List.of(lines.say(used * 100 / java.maxMemory() + "% " + (used >> 20) + "/" + (java.maxMemory() >> 20)));
        });
        lines("entities", Icon.BUG, (lines, facts) -> List.of(lines.say("" + facts.entities())));
        lines("packs", Icon.LAYERS, (lines, facts) -> facts.packs());

        // --- The place ---

        lines("coords", Icon.MAP_PIN, new Extra() {
            private Value.Flag wide;
            private Value.Flag nether;
            private Value.Flag biome;
            private Value.Flag direction;

            @Override
            public void options(Lines lines) {
                wide = lines.flag("wide", false);
                direction = lines.flag("direction", true);
                biome = lines.flag("biome", true);
                nether = lines.flag("nether", false);
            }

            @Override
            public List<String> lines(Lines lines, Facts facts) {
                List<String> all = new ArrayList<>();
                int x = (int) Math.floor(facts.x());
                int y = (int) Math.floor(facts.y());
                int z = (int) Math.floor(facts.z());
                if (wide.on()) all.add(x + ", " + y + ", " + z);
                else all.addAll(List.of("X: " + x, "Y: " + y, "Z: " + z));
                boolean below = facts.dimension().equals("the_nether");
                if (nether.on() && (below || facts.dimension().equals("overworld"))) {
                    int there = below ? x * 8 : Math.floorDiv(x, 8);
                    all.add(Lang.get(below ? "pisan.hud.overworld" : "pisan.hud.nether") + ": " + there + ", " + (below ? z * 8 : Math.floorDiv(z, 8)));
                }
                if (direction.on()) all.add(Compass.word(facts.yaw()));
                if (biome.on()) all.add(facts.biome());
                return all;
            }
        });
        add(new Compass());
        lines("biome", Icon.MOUNTAIN, (lines, facts) -> List.of(lines.say(facts.biome())));
        lines("speed", Icon.WIND, new Extra() {
            private Value.Flag level;

            @Override
            public void options(Lines lines) {
                level = lines.flag("level", true);
            }

            @Override
            public List<String> lines(Lines lines, Facts facts) {
                return List.of(lines.say(decimal(Meter.speed(level.on()), 1)));
            }
        });
        lines("light", Icon.LIGHT, (lines, facts) -> List.of(lines.say("" + facts.light())));
        lines("day", Icon.CALENDAR, (lines, facts) -> List.of(lines.say("" + facts.day())));

        // --- Clocks and the rest ---

        lines("clock", Icon.CLOCK, new Extra() {
            private Value.Flag seconds;
            private Value.Flag half;
            private Value.Flag date;

            @Override
            public void options(Lines lines) {
                seconds = lines.flag("seconds", false);
                half = lines.flag("half", false);
                date = lines.flag("date", false);
            }

            @Override
            public List<String> lines(Lines lines, Facts facts) {
                String form = (date.on() ? "dd.MM.yyyy " : "") + (half.on() ? "h:mm" : "HH:mm") + (seconds.on() ? ":ss" : "") + (half.on() ? " a" : "");
                return List.of(java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern(form, Locale.ROOT)));
            }
        });
        lines("playtime", Icon.TIMER, (lines, facts) -> List.of(lines.say(Meter.clock(Meter.session(), false))));
        lines("stopwatch", Icon.PLAY, new Extra() {
            @Override
            public void options(Lines lines) {
                lines.button("reset", Meter::watchReset);
            }

            @Override
            public List<String> lines(Lines lines, Facts facts) {
                return List.of(lines.say(Meter.clock(Meter.watched(), true)));
            }
        });
        lines("xp", Icon.STAR, (lines, facts) -> List.of(lines.say(facts.level() + " · " + Math.round(facts.progress() * 100) + "%")));
        add(CHANGES);
        add(new Inventory());
        for (int i = 1; i <= 3; i++) {
            lines("custom" + i, Icon.TYPE, new Extra() {
                private Value.Text text;

                @Override
                public void options(Lines lines) {
                    text = lines.text("words", "PisanKus {fps} FPS");
                }

                @Override
                public List<String> lines(Lines lines, Facts facts) {
                    return text.get().isBlank() ? List.of() : List.of(fill(text.get(), facts));
                }
            });
        }
    }

    // --- What the game draws itself ---

    public static final Moved HOTBAR = add(new Moved("hotbar", Icon.GRID, 182, 54, 0.5f, 1, 0, 0));
    public static final Moved SCOREBOARD = add(new Moved("scoreboard", Icon.TROPHY, 110, 90, 1, 0.5f, -2, 0));
    public static final Moved BOSSBAR = add(new Moved("bossbar", Icon.HEART, 182, 20, 0.5f, 0, 0, 2));
    public static final Moved ACTIONBAR = add(new Moved("actionbar", Icon.MESSAGE, 140, 12, 0.5f, 1, 0, -60));
    public static final Moved TITLE = add(new Moved("title", Icon.CAPTIONS, 200, 60, 0.5f, 0.5f, 0, -4));
    public static final Moved TAB = add(new Moved("tab", Icon.LIST, 200, 60, 0.5f, 0, 0, 8));
    public static final Moved CHAT = add(new Moved("chat", Icon.CHAT, 320, 90, 0, 1, 2, -40));

    interface Extra {
        default void options(Lines lines) {
        }

        List<String> lines(Lines lines, Facts facts);
    }

    private static void lines(String id, String icon, Extra extra) {
        Lines lines = add(new Lines(id, icon, extra::lines));
        extra.options(lines);
        lines.home(0, 0, GAP, GAP);
    }

    private static <E extends HudElement> E add(E element) {
        ALL.add(element);
        return element;
    }

    static String decimal(double value, int places) {
        return String.format(Locale.ROOT, "%." + places + "f", value);
    }

    /** Puts what is meant by {fps} and its like into a player's own words. */
    private static String fill(String words, Facts facts) {
        if (words.indexOf('{') < 0) return words;
        Map<String, Object> known = new LinkedHashMap<>();
        known.put("fps", facts.fps());
        known.put("ping", Math.max(0, facts.ping()));
        known.put("cps", Meter.cps(true));
        known.put("combo", Meter.combo());
        known.put("reach", decimal(Meter.reach(), 2));
        known.put("tps", decimal(Meter.tps(), 1));
        known.put("x", (int) Math.floor(facts.x()));
        known.put("y", (int) Math.floor(facts.y()));
        known.put("z", (int) Math.floor(facts.z()));
        known.put("server", facts.server() == null ? Lang.get("pisan.hud.alone") : facts.server());
        known.put("players", facts.players());
        for (Map.Entry<String, Object> entry : known.entrySet()) {
            words = words.replace("{" + entry.getKey() + "}", entry.getValue().toString());
        }
        return words;
    }

    // --- Drawing ---

    public static void draw(Pen pen, Facts facts) {
        lastPen = pen;
        lastFacts = facts;
        for (HudElement element : ALL) {
            if (element.on() && !element.belongsToGame()) element.show(pen, facts, false);
        }
    }

    /** For the editor: also what has nothing to show just now. */
    public static void drawAll(Pen pen, Facts facts) {
        lastPen = pen;
        lastFacts = facts;
        for (HudElement element : ALL) {
            if (element.on()) element.show(pen, facts, true);
        }
    }

    // --- Finding room ---

    /** Moves an element that is switched on for the first time off those that are there already. */
    static void settle(HudElement element) {
        if (lastPen == null || element.placed() || element.belongsToGame()) return;
        try {
            settle(element, lastPen, lastFacts);
        } catch (RuntimeException gone) {
            // The world it could have been measured in is not there any more. It starts at its usual place.
        }
    }

    private static void settle(HudElement element, Pen pen, Facts facts) {
        element.measure(pen, facts, true);
        float screenW = pen.width();
        float screenH = pen.height();
        List<float[]> taken = new ArrayList<>();
        for (HudElement other : ALL) {
            if (other == element || !other.on() || other.belongsToGame()) continue;
            other.measure(pen, facts, true);
            taken.add(new float[]{other.left(screenW), other.top(screenH), other.width(), other.height()});
        }
        float x = element.left(screenW);
        float y = element.top(screenH);
        float width = element.width();
        float height = element.height();
        if (free(taken, x, y, width, height)) return;
        // Down the side it belongs to, then down the other one, then in columns beside the first. Below are chat and hotbar.
        float floor = screenH * 0.7f;
        float right = screenW - width - GAP;
        float side = x > screenW / 2 ? right : GAP;
        for (float column : new float[]{side, side == right ? GAP : right, 90, 180, 270}) {
            for (float down = GAP; down + height <= floor; down += 2) {
                if (column + width <= screenW && free(taken, column, down, width, height)) {
                    element.moveTo(column, down, screenW, screenH);
                    return;
                }
            }
        }
    }

    private static boolean free(List<float[]> taken, float x, float y, float w, float h) {
        for (float[] box : taken) {
            if (x < box[0] + box[2] + 2 && box[0] < x + w + 2 && y < box[1] + box[3] + 2 && box[1] < y + h + 2) return false;
        }
        return true;
    }

    private Hud() {
    }
}
