package com.pisankus.glass.model;

import com.pisankus.glass.ui.Icon;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Natural Motion Blur's settings. It has no API, only a config object with public fields, so they are reached by name;
 * if one is renamed its line disappears and the rest stays.
 */
public final class MotionBlur {
    private static final String CONFIG = "net.natural.motionblur.config.ConfigManager";

    public static Module module() {
        try {
            Class<?> manager = Class.forName(CONFIG);
            Object config = manager.getMethod("getConfig").invoke(null);
            if (config == null) return null;
            Module module = new Module("motionblur", Lang.get("pisankus.glass.motionblur"), Lang.get("pisankus.glass.motionblur.about"), Icon.WIND);
            module.toggle = toggle(config, "enabled");
            if (module.toggle == null) return null;
            add(module, strength(config));
            add(module, choice(config, "blurAlgorithm"));
            add(module, choice(config, "blurProfile"));
            add(module, toggle(config, "refreshRateScaling"));
            return module;
        } catch (ReflectiveOperationException | LinkageError absent) {
            return null;
        }
    }

    public static void save() {
        try {
            Class.forName(CONFIG).getMethod("saveConfig").invoke(null);
        } catch (ReflectiveOperationException | LinkageError absent) {
            // Not installed: nothing was changed either.
        }
    }

    private static void add(Module module, Setting setting) {
        if (setting != null) module.settings.add(setting);
    }

    private static String name(String field) {
        return Lang.get("pisankus.glass.motionblur." + field.toLowerCase(Locale.ROOT));
    }

    private static Field field(Object config, String name, Class<?> type) {
        try {
            Field field = config.getClass().getField(name);
            return type.isAssignableFrom(field.getType()) ? field : null;
        } catch (NoSuchFieldException renamed) {
            return null;
        }
    }

    private static Object read(Field field, Object config) {
        try {
            return field.get(config);
        } catch (IllegalAccessException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static void write(Field field, Object config, Object value) {
        try {
            field.set(config, value);
        } catch (IllegalAccessException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static Setting.Toggle toggle(Object config, String name) {
        Field field = field(config, name, boolean.class);
        if (field == null) return null;
        return new Setting.Toggle("motionblur." + name, name(name), "") {
            @Override
            public boolean on() {
                return (boolean) read(field, config);
            }

            @Override
            public void set(boolean on) {
                write(field, config, on);
            }
        };
    }

    private static Setting strength(Object config) {
        Field field = field(config, "motionBlurStrength", float.class);
        if (field == null) return null;
        return new Setting.Range("motionblur.strength", name("strength"), "", 0, 2, 0.05) {
            @Override
            public double value() {
                return (float) read(field, config);
            }

            @Override
            public void set(double value) {
                write(field, config, (float) value);
            }

            @Override
            public String text() {
                return "%" + Math.round(value() * 100);
            }

            @Override
            public boolean changed() {
                return Math.abs(value() - 1) > 0.001;
            }

            @Override
            public void reset() {
                set(1);
            }
        };
    }

    private static Setting choice(Object config, String name) {
        Field field = field(config, name, Enum.class);
        if (field == null) return null;
        Object[] values = field.getType().getEnumConstants();
        List<String> labels = new ArrayList<>();
        for (Object value : values) {
            String id = ((Enum<?>) value).name().toLowerCase(Locale.ROOT);
            labels.add(Lang.or("pisankus.glass.motionblur." + id, id.replace('_', ' ')));
        }
        return new Setting.Choice("motionblur." + name, name(name), "") {
            @Override
            public List<String> labels() {
                return labels;
            }

            @Override
            public int chosen() {
                return List.of(values).indexOf(read(field, config));
            }

            @Override
            public void choose(int index) {
                write(field, config, values[index]);
            }
        };
    }

    private MotionBlur() {
    }
}
