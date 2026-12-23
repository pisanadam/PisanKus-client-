package com.pisankus.glass.polyfrost;

import cc.polyfrost.oneconfig.config.annotations.Number;
import cc.polyfrost.oneconfig.config.core.OneColor;
import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigButton;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigCheckbox;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigColorElement;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigDropdown;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigDualOption;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigHeader;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigInfo;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigKeyBind;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigNumber;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigSlider;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigSwitch;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigTextBox;
import cc.polyfrost.oneconfig.hud.Hud;
import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.Setting;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Turns single options of OneConfig into the menu's own kinds of settings. */
final class OneConfigOptions {
    /** How long a colour takes to go once round the rainbow when the player lets it, in seconds. */
    private static final int ROUND = 10;

    /** The key bind that takes the next key pressed, or null. */
    private static ConfigKeyBind waiting;

    /** Null for what is not a setting of its own, like a note between two others. */
    static Setting setting(BasicOption option, String id) {
        // Some buttons only say "Reset" and leave it to where they stand what that is about.
        String name = Words.name(option.name.isEmpty() && option instanceof ConfigButton ? "Settings on this page" : option.name);
        String about = Words.about(option.name, option.description);
        if (option instanceof ConfigHeader) return new Setting.Title(id, name);
        if (option instanceof ConfigInfo) return null;
        if (option instanceof ConfigSwitch || option instanceof ConfigCheckbox) return toggle(option, id, name, about);
        if (option instanceof ConfigDualOption) {
            return choice(option, id, name, about, List.of(Words.name(field(option, "left")), Words.name(field(option, "right"))), true);
        }
        if (option instanceof ConfigDropdown) {
            String[] labels = field(option, "originalOptions");
            return choice(option, id, name, about, Arrays.stream(labels).map(Words::name).toList(), false);
        }
        if (option instanceof ConfigSlider) {
            float min = field(option, "min");
            float max = field(option, "max");
            int step = field(option, "step");
            return range(option, id, name, about, min, max, step);
        }
        if (option instanceof ConfigNumber) {
            Number limits = option.getField().getAnnotation(Number.class);
            return limits == null ? null : range(option, id, name, about, limits.min(), limits.max(), limits.step());
        }
        if (option instanceof ConfigTextBox) return words(option, id, name, about);
        if (option instanceof ConfigColorElement) return paint(option, id, name, about, field(option, "allowAlpha"));
        if (option instanceof ConfigKeyBind) return key((ConfigKeyBind) option, id, name, about);
        if (option instanceof ConfigButton) return button(option, id, name, about, field(option, "button"));
        return null;
    }

    private static Setting toggle(BasicOption option, String id, String name, String about) {
        return new Setting.Toggle(id, name, about) {
            @Override
            public boolean on() {
                return Boolean.TRUE.equals(get(option));
            }

            @Override
            public void set(boolean on) {
                put(option, on);
            }

            @Override
            public boolean visible() {
                return shown(option);
            }
        };
    }

    /** Kept as the place in the list, or as yes and no where there are just two. */
    private static Setting choice(BasicOption option, String id, String name, String about, List<String> labels, boolean two) {
        return new Setting.Choice(id, name, about) {
            @Override
            public List<String> labels() {
                return labels;
            }

            @Override
            public int chosen() {
                Object value = get(option);
                int at = value instanceof Integer ? (Integer) value : Boolean.TRUE.equals(value) ? 1 : 0;
                return Math.max(0, Math.min(labels.size() - 1, at));
            }

            @Override
            public void choose(int index) {
                if (two) put(option, index == 1);
                else put(option, index);
            }

            @Override
            public boolean visible() {
                return shown(option);
            }
        };
    }

    private static Setting range(BasicOption option, String id, String name, String about, float min, float max, int step) {
        boolean whole = get(option) instanceof Integer;
        double fine = step > 0 ? step : whole ? 1 : max - min > 20 ? 0.5 : max - min > 2 ? 0.1 : 0.01;
        return new Setting.Range(id, name, about, min, max, fine) {
            @Override
            public double value() {
                Object value = get(option);
                return value instanceof java.lang.Number ? ((java.lang.Number) value).doubleValue() : min;
            }

            @Override
            public void set(double value) {
                if (whole) put(option, (int) Math.round(value));
                else put(option, (float) (Math.round(value * 1000) / 1000.0));
            }

            @Override
            public boolean visible() {
                return shown(option);
            }
        };
    }

    private static Setting words(BasicOption option, String id, String name, String about) {
        return new Setting.Words(id, name, about) {
            @Override
            public String value() {
                Object value = get(option);
                return value == null ? "" : value.toString();
            }

            @Override
            public void set(String value) {
                put(option, value);
            }

            @Override
            public boolean visible() {
                return shown(option);
            }
        };
    }

    private static Setting paint(BasicOption option, String id, String name, String about, boolean clear) {
        return new Setting.Paint(id, name, about) {
            private OneColor colour() {
                Object value = get(option);
                return value instanceof OneColor ? (OneColor) value : new OneColor(0xFFFFFFFF);
            }

            @Override
            public int argb() {
                return colour().getRGB();
            }

            @Override
            public void set(int argb) {
                put(option, new OneColor(clear ? argb : argb | 0xFF000000));
            }

            @Override
            public boolean cycles() {
                return true;
            }

            @Override
            public boolean cycling() {
                return colour().getDataBit() != -1;
            }

            @Override
            public void cycle(boolean on) {
                OneColor now = colour();
                put(option, new OneColor(now.getHue(), now.getSaturation(), now.getBrightness(), now.getAlpha(), on ? ROUND : -1));
            }

            @Override
            public boolean visible() {
                return shown(option);
            }
        };
    }

    private static Setting button(BasicOption option, String id, String name, String about, BasicButton button) {
        return new Setting.Action(id, name, about, Words.name(field(button, "text"))) {
            @Override
            public void run() {
                button.onClick();
            }

            @Override
            public boolean visible() {
                return shown(option);
            }
        };
    }

    // --- Key binds ---

    private static Setting key(ConfigKeyBind option, String id, String name, String about) {
        return new Setting.Action(id, name, about, "") {
            @Override
            public String label() {
                if (waiting == option) return Lang.get("pisankus.glass.poly.press_a_key");
                Object bind = get(option);
                // An unset bind has no keys, or the key 0, which OneConfig calls "NONE".
                boolean set = bind instanceof OneKeyBind && ((OneKeyBind) bind).getKeyBinds().stream().anyMatch(key -> key != 0);
                return set ? ((OneKeyBind) bind).getDisplay() : Lang.get("pisankus.glass.poly.no_key");
            }

            @Override
            public void run() {
                waiting = waiting == option ? null : option;
            }

            @Override
            public boolean visible() {
                return shown(option);
            }
        };
    }

    /** Takes a key for the bind that waits for one, 0 for none at all. False when none does. */
    static boolean recording(int key) {
        if (waiting == null) return false;
        ConfigKeyBind option = waiting;
        waiting = null;
        Object value = get(option);
        if (!(value instanceof OneKeyBind)) return true;
        OneKeyBind bind = (OneKeyBind) value;
        bind.clearKeys();
        if (key != 0) bind.addKey(key);
        put(option, bind);
        try {
            // The key is still down, and would do at once what it was only just told to.
            Field ran = OneKeyBind.class.getDeclaredField("hasRun");
            ran.setAccessible(true);
            ran.setBoolean(bind, true);
        } catch (ReflectiveOperationException gone) {
            // It then does it once too often.
        }
        return true;
    }

    static void forget() {
        waiting = null;
    }

    // --- What OneConfig keeps to itself ---

    static Object get(BasicOption option) {
        try {
            if (option.getField() != null) option.getField().setAccessible(true);
            return option.get();
        } catch (IllegalAccessException never) {
            throw new IllegalStateException(never);
        }
    }

    static void put(BasicOption option, Object value) {
        try {
            option.getField().setAccessible(true);
            // Some kinds of options have their own way of setting, which this finds as well.
            Method set = BasicOption.class.getDeclaredMethod("set", Object.class);
            set.setAccessible(true);
            set.invoke(option, value);
        } catch (ReflectiveOperationException changed) {
            throw new IllegalStateException(changed);
        }
    }

    /**
     * OneConfig greys out what has no effect as things stand; here it is left out. Only an element that is switched off
     * keeps all of its settings, or there would be nothing on its page.
     */
    static boolean shown(BasicOption option) {
        if (option.isHidden()) return false;
        if (option.isEnabled()) return true;
        if (!(option.getParent() instanceof Hud) || ((Hud) option.getParent()).isEnabled()) return false;
        Map<String, Supplier<Boolean>> dependencies = field(option, "dependencies");
        String element = OneConfigSource.element(option);
        return dependencies.entrySet().stream().allMatch(entry -> entry.getKey().equals(element) || entry.getValue().get());
    }

    @SuppressWarnings("unchecked")
    static <T> T field(Object of, String name) {
        for (Class<?> type = of.getClass(); type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!field.getName().equals(name)) continue;
                try {
                    field.setAccessible(true);
                    return (T) field.get(of);
                } catch (IllegalAccessException never) {
                    throw new IllegalStateException(never);
                }
            }
        }
        throw new IllegalStateException(of.getClass() + " has no " + name);
    }

    private OneConfigOptions() {
    }
}
