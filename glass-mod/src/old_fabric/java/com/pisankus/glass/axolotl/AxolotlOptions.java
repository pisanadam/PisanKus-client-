package com.pisankus.glass.axolotl;

import com.pisankus.glass.model.Crosshairs;
import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.Setting;
import com.pisankus.glass.ui.Host;
import io.github.axolotlclient.AxolotlClientConfig.Color;
import io.github.axolotlclient.AxolotlClientConfig.common.options.Option;
import io.github.axolotlclient.AxolotlClientConfig.common.options.OptionCategory;
import io.github.axolotlclient.AxolotlClientConfig.options.BooleanOption;
import io.github.axolotlclient.AxolotlClientConfig.options.ColorOption;
import io.github.axolotlclient.AxolotlClientConfig.options.EnumOption;
import io.github.axolotlclient.AxolotlClientConfig.options.GenericOption;
import io.github.axolotlclient.AxolotlClientConfig.options.GraphicsOption;
import io.github.axolotlclient.AxolotlClientConfig.options.NumericOption;
import io.github.axolotlclient.AxolotlClientConfig.options.StringOption;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Gives each of AxolotlClient's options the control that fits it. Its settings library was another one up to 3.0. */
final class AxolotlOptions {
    /** Which switch of shape decides whether a drawing is used. */
    private static final Map<String, String> DRAWINGS = Map.of("customTextureGraphics", "crosshair_type",
            "entity_crosshair_graphics", "entity_crosshair_type", "container_crosshair_graphics", "container_crosshair_type");

    private final Host host;

    AxolotlOptions(Host host) {
        this.host = host;
    }

    Setting setting(Option<?> option, OptionCategory category, String path) {
        String id = path + "." + option.getName();
        String name = Lang.get(option.getName());
        String tooltip = option.getTooltip();
        String about = tooltip == null || tooltip.isBlank() ? "" : Lang.plain(Lang.get(tooltip));
        if (about.equals(tooltip)) about = "";
        if (option instanceof BooleanOption bool) return bool(bool, id, name, about);
        if (option instanceof NumericOption<?> number) return number(number, id, name, about);
        if (option instanceof ColorOption colour) return colour(colour, id, name, about);
        if (option instanceof EnumOption choice) return choice(choice, id, name, about);
        if (option instanceof StringOption words) return words(words, id, name, about);
        if (option instanceof GenericOption button) {
            return new Setting.Action(id, name, about, label(button.getLabel())) {
                @Override
                public void run() {
                    button.get().onClick(0, 0);
                }
            };
        }
        if (option instanceof GraphicsOption drawing && drawing.get().length > 0 && drawing.get().length == drawing.get()[0].length && DRAWINGS.containsKey(option.getName())) {
            return crosshair(drawing, category, id, name, about.isEmpty() ? Lang.get("pisankus.glass.crosshair.about") : about);
        }
        // Whatever else comes later keeps the editor it was made with.
        return new Setting.Action(id, name, about, Lang.get("pisankus.glass.open")) {
            @Override
            public void run() {
                host.openOriginal(category);
            }
        };
    }

    private static <T> boolean differs(Option<T> option) {
        return !Objects.equals(option.get(), option.getDefault());
    }

    private static Setting bool(BooleanOption option, String id, String name, String about) {
        return new Setting.Toggle(id, name, about) {
            @Override
            public boolean on() {
                return option.get();
            }

            @Override
            public void set(boolean on) {
                option.set(on);
            }

            @Override
            public boolean locked() {
                return option.getForceDisabled();
            }

            @Override
            public boolean changed() {
                return !Objects.equals(option.get(), option.getDefault());
            }

            @Override
            public void reset() {
                option.setDefaults();
            }
        };
    }

    private static Setting number(NumericOption<?> option, String id, String name, String about) {
        double min = option.getMin().doubleValue();
        double max = option.getMax().doubleValue();
        boolean whole = option.getDefault() instanceof Integer;
        double step = whole ? 1 : max - min > 20 ? 0.5 : max - min > 4 ? 0.1 : 0.05;
        return new Setting.Range(id, name, about, min, max, step) {
            @Override
            public double value() {
                return option.get().doubleValue();
            }

            @Override
            @SuppressWarnings({"rawtypes", "unchecked"})
            public void set(double value) {
                // The untyped overload converts to whatever number the option holds.
                Object boxed = whole ? (Object) (int) Math.round(value) : option.getDefault() instanceof Float ? (Object) (float) value : (Object) value;
                ((NumericOption) option).set(boxed);
            }

            @Override
            public boolean changed() {
                return differs(option);
            }

            @Override
            public void reset() {
                option.setDefaults();
            }
        };
    }

    private static Setting colour(ColorOption option, String id, String name, String about) {
        return new Setting.Paint(id, name, about) {
            @Override
            public int argb() {
                return option.get().getAsInt();
            }

            @Override
            public void set(int argb) {
                option.set(new Color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24), false);
            }

            @Override
            public boolean cycles() {
                return true;
            }

            @Override
            public boolean cycling() {
                return option.getChroma();
            }

            @Override
            public void cycle(boolean on) {
                option.setChroma(on);
            }

            @Override
            public boolean changed() {
                return option.getChroma() || option.get().getAsInt() != option.getDefault().getAsInt();
            }

            @Override
            public void reset() {
                option.setChroma(false);
                option.setDefaults();
            }
        };
    }

    private static Setting choice(EnumOption option, String id, String name, String about) {
        List<String> values = values(option);
        List<String> labels = values.stream().map(AxolotlOptions::label).toList();
        return new Setting.Choice(id, name, about) {
            @Override
            public List<String> labels() {
                return labels;
            }

            @Override
            public int chosen() {
                return values.indexOf(option.get());
            }

            @Override
            public void choose(int index) {
                option.set(values.get(index));
            }

            @Override
            public boolean changed() {
                return !Objects.equals(option.get(), option.getDefault());
            }

            @Override
            public void reset() {
                option.setDefaults();
            }
        };
    }

    private static Setting words(StringOption option, String id, String name, String about) {
        return new Setting.Words(id, name, about) {
            @Override
            public String value() {
                return option.get();
            }

            @Override
            public void set(String value) {
                option.set(value);
            }

            @Override
            public int limit() {
                return 256;
            }

            @Override
            public boolean changed() {
                return !Objects.equals(option.get(), option.getDefault());
            }

            @Override
            public void reset() {
                option.setDefaults();
            }
        };
    }

    /** A hand-drawn crosshair. Drawing one also puts it to use, whatever shape was chosen before. */
    private Setting crosshair(GraphicsOption option, OptionCategory category, String id, String name, String about) {
        BooleanOption enabled = find(category, "enabled", BooleanOption.class);
        BooleanOption invert = find(category, "applyBlend", BooleanOption.class);
        ColorOption colour = find(category, "defaultcolor", ColorOption.class);
        NumericOption<?> scale = find(category, "scale", NumericOption.class);
        EnumOption shape = find(category, DRAWINGS.get(option.getName()), EnumOption.class);
        List<int[]> presets = Crosshairs.presets();
        return new Setting.Pixels(id, name, about, option.get().length) {
            @Override
            public int[] pixels() {
                int[][] drawing = option.get();
                int[] pixels = new int[size * size];
                for (int i = 0; i < pixels.length; i++) {
                    int pixel = drawing[i % size][i / size];
                    pixels[i] = pixel >>> 24 == 0 ? 0 : pixel;
                }
                return pixels;
            }

            @Override
            public void set(int[] pixels) {
                boolean before = coloured(pixels());
                int[][] drawing = new int[size][size];
                for (int i = 0; i < pixels.length; i++) drawing[i % size][i / size] = pixels[i];
                option.set(drawing);
                if (enabled != null) enabled.set(true);
                if (shape != null && values(shape).contains("CUSTOM")) shape.set("CUSTOM");
                // Inverting what lies behind works for white only; colours would come out as their opposite.
                if (invert != null && before != coloured(pixels)) invert.set(before);
            }

            @Override
            public List<int[]> presets() {
                return size == Crosshairs.SIZE ? presets : List.of();
            }

            @Override
            public float scale() {
                return (scale == null ? 1 : scale.get().floatValue()) * host.guiScale();
            }

            @Override
            public int shown(int pixel, int behind) {
                int tint = colour == null ? -1 : colour.get().getAsInt();
                int result = 0xFF;
                for (int shift = 16; shift >= 0; shift -= 8) {
                    int part = (pixel >> shift & 255) * (tint >> shift & 255) / 255;
                    int back = behind >> shift & 255;
                    // The same sum as the game's crosshair pipeline.
                    if (invert != null && invert.get() && (tint & 0xFFFFFF) == 0xFFFFFF) part = (part * (255 - back) + back * (255 - part)) / 255;
                    result = result << 8 | part;
                }
                return result;
            }

            @Override
            public boolean changed() {
                return !Arrays.deepEquals(option.get(), option.getDefault());
            }

            @Override
            public void reset() {
                option.setDefaults();
            }
        };
    }

    private static boolean coloured(int[] pixels) {
        return Arrays.stream(pixels).anyMatch(pixel -> pixel != 0 && (pixel & 0xFFFFFF) != 0xFFFFFF);
    }

    private static <T> T find(OptionCategory category, String name, Class<T> type) {
        return category.getOptions().stream().filter(option -> option.getName().equals(name)).filter(type::isInstance)
                .map(type::cast).findFirst().orElse(null);
    }

    /** The library does not say what there is to choose from, only what comes next. */
    private static List<String> values(EnumOption option) {
        try {
            var field = EnumOption.class.getDeclaredField("values");
            field.setAccessible(true);
            return List.of((String[]) field.get(option));
        } catch (ReflectiveOperationException renamed) {
            throw new IllegalStateException(renamed);
        }
    }

    /** "potionshud.mode.icons_only" is translated; a bare "TOP_LEFT" at least reads like words. */
    private static String label(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        String words = lower.substring(lower.lastIndexOf('.') + 1).replace('_', ' ');
        String fallback = words.isEmpty() ? value : words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1);
        return Lang.or("pisankus.glass.value." + lower, Lang.or(value, fallback));
    }
}
