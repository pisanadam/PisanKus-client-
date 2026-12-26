package com.pisankus.glass.model;

/** One line on a mod's page. Each kind is shown by its own control and writes straight through to the mod. */
public abstract sealed class Setting {
    public final String id;
    public final String name;
    public final String about;

    private Setting(String id, String name, String about) {
        this.id = id;
        this.name = name;
        this.about = about;
    }

    public boolean changed() {
        return false;
    }

    public void reset() {
    }

    /** Some settings only mean something while another one is on. */
    public boolean visible() {
        return true;
    }

    /** Stands above the settings that follow it. */
    public static final class Title extends Setting {
        public Title(String id, String name) {
            super(id, name, "");
        }
    }

    public abstract static non-sealed class Toggle extends Setting {
        protected Toggle(String id, String name, String about) {
            super(id, name, about);
        }

        public abstract boolean on();

        public abstract void set(boolean on);

        /** Servers can forbid a feature; it then stays off whatever the switch says. */
        public boolean locked() {
            return false;
        }
    }

    public abstract static non-sealed class Range extends Setting {
        public final double min;
        public final double max;
        public final double step;

        protected Range(String id, String name, String about, double min, double max, double step) {
            super(id, name, about);
            this.min = min;
            this.max = max;
            this.step = step;
        }

        public abstract double value();

        public abstract void set(double value);

        public String text() {
            double value = value();
            if (step >= 1) return Long.toString(Math.round(value));
            String text = String.format(java.util.Locale.ROOT, step >= 0.1 ? "%.1f" : "%.2f", value);
            return text.endsWith(".0") || text.endsWith(".00") ? text.substring(0, text.indexOf('.')) : text;
        }
    }

    public abstract static non-sealed class Choice extends Setting {
        protected Choice(String id, String name, String about) {
            super(id, name, about);
        }

        public abstract java.util.List<String> labels();

        public abstract int chosen();

        public abstract void choose(int index);
    }

    public abstract static non-sealed class Words extends Setting {
        protected Words(String id, String name, String about) {
            super(id, name, about);
        }

        public abstract String value();

        public abstract void set(String value);

        public int limit() {
            return 256;
        }
    }

    public abstract static non-sealed class Paint extends Setting {
        protected Paint(String id, String name, String about) {
            super(id, name, about);
        }

        public abstract int argb();

        public abstract void set(int argb);

        /** Whether the colour can cycle through the rainbow by itself. */
        public boolean cycles() {
            return false;
        }

        public boolean cycling() {
            return false;
        }

        public void cycle(boolean on) {
        }
    }

    /** A small picture the player draws square by square, row after row from the top left. */
    public abstract static non-sealed class Pixels extends Setting {
        public final int size;

        protected Pixels(String id, String name, String about, int size) {
            super(id, name, about);
            this.size = size;
        }

        public abstract int[] pixels();

        public abstract void set(int[] pixels);

        public java.util.List<int[]> presets() {
            return java.util.List.of();
        }

        /** Window pixels one square takes up in the game. */
        public abstract float scale();

        /** How a square looks in the game in front of {@code behind}. */
        public abstract int shown(int pixel, int behind);
    }

    /** Something the menu has no control for: a button that runs the mod's own code. */
    public abstract static non-sealed class Action extends Setting {
        private final String label;

        protected Action(String id, String name, String about, String label) {
            super(id, name, about);
            this.label = label;
        }

        public String label() {
            return label;
        }

        public abstract void run();
    }
}
