package com.pisankus.glass.polyfrost;

import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import com.pisankus.glass.model.Crosshairs;
import com.pisankus.glass.model.Setting;
import com.pisankus.glass.ui.Host;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The crosshair of PolyCrosshair, whose place to draw on is made for OneConfig's screen alone. */
final class PolyCrosshair {
    /** What the menu's own place to draw on already has. */
    static final Set<String> REPLACED = Set.of("canvaSize", "mirror");
    /** PolyCrosshair counts in rows as long as its largest drawing, whatever the size of the current one. */
    private static final int ROW = 32;

    static boolean drawer(BasicOption option) {
        return option.getClass().getName().equals("org.polyfrost.crosshair.config.Drawer");
    }

    /** {@code options} are the others on its page, which decide on how it looks. */
    static Setting setting(BasicOption drawer, List<BasicOption> options, String id, String name, String about, Host host) {
        BasicOption mode = find(options, "mode");
        Object config = mode.getParent();
        BasicOption invert = find(options, "invertColor");
        BasicOption scale = find(options, "scale");
        List<int[]> presets = Crosshairs.presets();
        return new Setting.Pixels(id, name, about, (Integer) call(config, "getCanvaSize")) {
            @Override
            public int[] pixels() {
                Map<Integer, Integer> drawn = drawn();
                int[] pixels = new int[size * size];
                for (int i = 0; i < pixels.length; i++) {
                    int pixel = drawn.getOrDefault(i % size + i / size * ROW, 0);
                    pixels[i] = pixel >>> 24 == 0 ? 0 : pixel;
                }
                return pixels;
            }

            @SuppressWarnings("unchecked")
            private Map<Integer, Integer> drawn() {
                return (Map<Integer, Integer>) call(config, "getDrawer");
            }

            @Override
            public void set(int[] pixels) {
                boolean before = Crosshairs.coloured(pixels());
                BasicElement[] squares = (BasicElement[]) call(drawer, "getPixels");
                Map<Integer, Integer> drawn = drawn();
                drawn.clear();
                for (int i = 0; i < pixels.length; i++) {
                    int at = i % size + i / size * ROW;
                    squares[at].setToggled(pixels[i] != 0);
                    if (pixels[i] != 0) call(squares[at], "setColor", pixels[i]);
                }
                drawer.finishUpAndClose();
                OneConfigOptions.put(mode, true);
                // Inverting what lies behind works for white only; colours would come out as their opposite.
                if (before != Crosshairs.coloured(pixels)) OneConfigOptions.put(invert, before);
            }

            @Override
            public List<int[]> presets() {
                return size == Crosshairs.SIZE ? presets : List.of();
            }

            @Override
            public float scale() {
                return ((Number) OneConfigOptions.get(scale)).floatValue() / 100 * host.guiScale();
            }

            @Override
            public int shown(int pixel, int behind) {
                return Crosshairs.shown(pixel, behind, Boolean.TRUE.equals(OneConfigOptions.get(invert)));
            }
        };
    }

    private static BasicOption find(List<BasicOption> options, String field) {
        return options.stream().filter(option -> option.getField() != null && option.getField().getName().equals(field)).findFirst()
                .orElseThrow(() -> new IllegalStateException("PolyCrosshair has no " + field));
    }

    private static Object call(Object on, String name, Object... with) {
        try {
            for (Method method : on.getClass().getMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == with.length) return method.invoke(on, with);
            }
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(failure);
        }
        throw new IllegalStateException(on.getClass() + " has no " + name);
    }

    private PolyCrosshair() {
    }
}
