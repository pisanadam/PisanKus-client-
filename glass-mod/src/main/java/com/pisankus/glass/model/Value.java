package com.pisankus.glass.model;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * One thing a player can set. The features read it as a plain field, every frame if they like; the line the menu shows for
 * it is made when the menu opens, in the language the game has then.
 */
public abstract class Value {
    public final String id;
    /** The part after the feature's own name; many features share the words for "size" or "colour". */
    private final String key;
    private BooleanSupplier shown = () -> true;

    Value(String id) {
        this.id = id;
        key = id.substring(id.indexOf('.') + 1);
    }

    /** Only listed while something else is on. */
    @SuppressWarnings("unchecked")
    public <V extends Value> V when(BooleanSupplier shown) {
        this.shown = shown;
        return (V) this;
    }

    final String name() {
        // The last two are for what is an item: the game has names for those in every language.
        for (String known : new String[]{"pisan.set." + id, "pisan.set." + key, "item.minecraft." + key, "block.minecraft." + key}) {
            if (Lang.known.test(known)) return Lang.get(known);
        }
        return key;
    }

    final String about() {
        return Lang.or("pisan.set." + id + ".about", Lang.or("pisan.set." + key + ".about", ""));
    }

    final boolean shown() {
        return shown.getAsBoolean();
    }

    abstract Setting row();

    public static final class Flag extends Value {
        private final boolean standard;
        private boolean on;

        public Flag(String id, boolean standard) {
            super(id);
            this.standard = standard;
            on = Store.flag(id, standard);
        }

        public boolean on() {
            return on;
        }

        public void set(boolean on) {
            if (this.on == on) return;
            this.on = on;
            Store.put(id, on == standard ? null : on);
        }

        Setting.Toggle row(String name, String about) {
            return new Setting.Toggle(id, name, about) {
                @Override
                public boolean on() {
                    return on;
                }

                @Override
                public void set(boolean on) {
                    Flag.this.set(on);
                }

                @Override
                public boolean changed() {
                    return on != standard;
                }

                @Override
                public void reset() {
                    Flag.this.set(standard);
                }

                @Override
                public boolean visible() {
                    return shown();
                }
            };
        }

        @Override
        Setting row() {
            return row(name(), about());
        }
    }

    public static final class Number extends Value {
        private final double standard;
        private final double min;
        private final double max;
        private final double step;
        private final String unit;
        private double value;

        /** {@code unit} is written after the number, and "%" also makes 1 read as 100. */
        public Number(String id, double standard, double min, double max, double step, String unit) {
            super(id);
            this.standard = standard;
            this.min = min;
            this.max = max;
            this.step = step;
            this.unit = unit;
            value = Math.max(min, Math.min(max, Store.number(id, standard)));
        }

        public double get() {
            return value;
        }

        public float asFloat() {
            return (float) value;
        }

        public int asInt() {
            return (int) Math.round(value);
        }

        public void set(double wanted) {
            // Steps of a twentieth do not add up exactly, and 1.0000000000000002 is not "unchanged".
            double next = Math.round(Math.max(min, Math.min(max, wanted)) * 1000) / 1000.0;
            if (next == value) return;
            value = next;
            Store.put(id, next == standard ? null : next);
        }

        @Override
        Setting row() {
            return new Setting.Range(id, name(), about(), min, max, step) {
                @Override
                public double value() {
                    return value;
                }

                @Override
                public void set(double value) {
                    Number.this.set(value);
                }

                @Override
                public String text() {
                    return unit.equals("%") ? Math.round(value * 100) + "%" : super.text() + unit;
                }

                @Override
                public boolean changed() {
                    return value != standard;
                }

                @Override
                public void reset() {
                    Number.this.set(standard);
                }

                @Override
                public boolean visible() {
                    return shown();
                }
            };
        }
    }

    /** One of a few words. */
    public static final class Pick extends Value {
        private final List<String> options;
        private String value;

        /** The first option is the one to start with. Names without an entry in the language files are shown as they are. */
        public Pick(String id, String... options) {
            super(id);
            this.options = List.of(options);
            String read = Store.text(id, options[0]);
            value = this.options.contains(read) ? read : options[0];
        }

        public boolean is(String option) {
            return value.equals(option);
        }

        public String get() {
            return value;
        }

        public void set(String option) {
            value = option;
            Store.put(id, option.equals(options.get(0)) ? null : option);
        }

        @Override
        Setting row() {
            List<String> labels = new java.util.ArrayList<>();
            for (String option : options) labels.add(Lang.or("pisan.pick." + id + "." + option, Lang.or("pisan.pick." + option, option)));
            return new Setting.Choice(id, name(), about()) {
                @Override
                public List<String> labels() {
                    return labels;
                }

                @Override
                public int chosen() {
                    return options.indexOf(value);
                }

                @Override
                public void choose(int index) {
                    Pick.this.set(options.get(index));
                }

                @Override
                public boolean changed() {
                    return chosen() > 0;
                }

                @Override
                public void reset() {
                    choose(0);
                }

                @Override
                public boolean visible() {
                    return shown();
                }
            };
        }
    }

    /** A colour, which may run through the rainbow. */
    public static final class Ink extends Value {
        private final int standard;
        private final boolean cycles;
        private int argb;
        private boolean cycling;

        public Ink(String id, int standard, boolean cycles) {
            super(id);
            this.standard = standard;
            this.cycles = cycles;
            argb = (int) Store.number(id, standard);
            cycling = cycles && Store.flag(id + ".rainbow", false);
        }

        public int argb() {
            return cycling ? rainbow(0) : argb;
        }

        /** {@code along} shifts the rainbow, so that it travels through a word: one is a whole turn. */
        public int argb(float along) {
            return cycling ? rainbow(along) : argb;
        }

        public boolean cycling() {
            return cycling;
        }

        private int rainbow(float along) {
            float hue = (System.currentTimeMillis() % 4000) / 4000f - along;
            return argb & 0xFF000000 | hue(hue - (float) Math.floor(hue));
        }

        /** A bright colour of the rainbow, for a hue from 0 to 1. */
        public static int hue(float hue) {
            float at = hue * 6;
            return channel(at, 5) << 16 | channel(at, 3) << 8 | channel(at, 1);
        }

        private static int channel(float at, int shift) {
            float k = (shift + at) % 6;
            return Math.round(255 * (1 - 0.65f * Math.max(0, Math.min(1, Math.min(k, 4 - k)))));
        }

        @Override
        Setting row() {
            return new Setting.Paint(id, name(), about()) {
                @Override
                public int argb() {
                    return argb;
                }

                @Override
                public void set(int next) {
                    argb = next;
                    Store.put(id, next == standard ? null : next);
                }

                @Override
                public boolean cycles() {
                    return cycles;
                }

                @Override
                public boolean cycling() {
                    return cycling;
                }

                @Override
                public void cycle(boolean on) {
                    cycling = on;
                    Store.put(id + ".rainbow", on ? true : null);
                }

                @Override
                public boolean changed() {
                    return argb != standard || cycling;
                }

                @Override
                public void reset() {
                    set(standard);
                    if (cycles) cycle(false);
                }

                @Override
                public boolean visible() {
                    return shown();
                }
            };
        }
    }

    public static final class Text extends Value {
        private final String standard;
        private String value;

        public Text(String id, String standard) {
            super(id);
            this.standard = standard;
            value = Store.text(id, standard);
        }

        public String get() {
            return value;
        }

        public void set(String next) {
            value = next;
            Store.put(id, next.equals(standard) ? null : next);
        }

        @Override
        Setting row() {
            return new Setting.Words(id, name(), about()) {
                @Override
                public String value() {
                    return value;
                }

                @Override
                public void set(String value) {
                    Text.this.set(value);
                }

                @Override
                public boolean changed() {
                    return !value.equals(standard);
                }

                @Override
                public void reset() {
                    Text.this.set(standard);
                }

                @Override
                public boolean visible() {
                    return shown();
                }
            };
        }
    }

    /** A line that does something when it is clicked. */
    public static final class Do extends Value {
        private final Runnable action;

        public Do(String id, Runnable action) {
            super(id);
            this.action = action;
        }

        @Override
        Setting row() {
            return new Setting.Action(id, name(), about(), Lang.get("pisan.do." + id)) {
                @Override
                public void run() {
                    action.run();
                }

                @Override
                public boolean visible() {
                    return shown();
                }
            };
        }
    }

    /** A line made by hand. */
    public static final class Other extends Value {
        private final java.util.function.Supplier<Setting> row;

        public Other(String id, java.util.function.Supplier<Setting> row) {
            super(id);
            this.row = row;
        }

        @Override
        Setting row() {
            return row.get();
        }
    }
}
