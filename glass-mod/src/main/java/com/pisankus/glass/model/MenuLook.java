package com.pisankus.glass.model;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.pisankus.glass.ui.Icon;

import java.nio.file.Files;
import java.nio.file.Path;

/** The menu's own settings, kept in {@code config/pisankus-glass.json}. */
public final class MenuLook implements Look {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    /** The launcher's own turquoise, so the menu reads as part of the client. */
    private static final int ACCENT = 0xFF14B8B8;

    private static final class Values {
        int accent = ACCENT;
        double blur = 13;
        double darkness = 34;
        double clearness = 0;
    }

    private final Path file;
    private Values values = new Values();

    public MenuLook(Path file) {
        this.file = file;
        try {
            if (Files.exists(file)) {
                Values read = GSON.fromJson(Files.readString(file), Values.class);
                if (read != null) values = read;
            }
        } catch (Exception broken) {
            // A damaged file only costs the player their colours, and is replaced on the next save.
            values = new Values();
        }
    }

    public void save() {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(values));
        } catch (java.io.IOException ignored) {
            // Read-only folder: the look simply resets next time.
        }
    }

    @Override
    public int accent() {
        return values.accent | 0xFF000000;
    }

    @Override
    public float blur() {
        return (float) values.blur;
    }

    @Override
    public int tint() {
        return Math.round((float) values.darkness * 2.55f) << 24 | 0x0B1418;
    }

    @Override
    public float clearness() {
        return (float) values.clearness / 100;
    }

    public Module module() {
        Module module = new Module("pisankus.glass.look", Lang.get("pisankus.glass.look"), Lang.get("pisankus.glass.look.about"), Icon.DROPLETS);
        Values standard = new Values();
        module.settings.add(new Setting.Paint("look.accent", Lang.get("pisankus.glass.look.accent"), "") {
            @Override
            public int argb() {
                return accent();
            }

            @Override
            public void set(int argb) {
                values.accent = argb | 0xFF000000;
            }

            @Override
            public boolean changed() {
                return accent() != ACCENT;
            }

            @Override
            public void reset() {
                values.accent = ACCENT;
            }
        });
        module.settings.add(number("look.blur", 0, 32, () -> values.blur, v -> values.blur = v, standard.blur));
        module.settings.add(number("look.darkness", 0, 90, () -> values.darkness, v -> values.darkness = v, standard.darkness));
        module.settings.add(number("look.clearness", 0, 100, () -> values.clearness, v -> values.clearness = v, standard.clearness));
        return module;
    }

    private static Setting number(String id, double min, double max, java.util.function.DoubleSupplier get,
                                  java.util.function.DoubleConsumer set, double standard) {
        return new Setting.Range(id, Lang.get("pisankus.glass." + id), "", min, max, 1) {
            @Override
            public double value() {
                return get.getAsDouble();
            }

            @Override
            public void set(double value) {
                set.accept(value);
            }

            @Override
            public boolean changed() {
                return get.getAsDouble() != standard;
            }

            @Override
            public void reset() {
                set.accept(standard);
            }
        };
    }

}
