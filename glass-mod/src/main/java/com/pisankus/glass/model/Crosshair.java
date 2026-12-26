package com.pisankus.glass.model;

import com.pisankus.glass.model.hud.Pen;
import com.pisankus.glass.ui.Icon;

import java.util.List;

/** The player's own crosshair: one put together from numbers, or one drawn square by square. */
public final class Crosshair extends Feature {
    private static final String DRAWING = "crosshair.drawing";
    private final Value.Pick shape;
    private final Value.Number size;
    private final Value.Number gap;
    private final Value.Number thick;
    private final Value.Flag dot;
    private final Value.Flag edge;
    private final Value.Number scale;
    private final Value.Ink color;
    private final Value.Flag aims;
    private final Value.Ink aimed;
    /** Whether it also shows when the player looks at themselves from behind. */
    public final Value.Flag behind;
    private int[] pixels = Store.numbers(DRAWING);

    Crosshair() {
        super("crosshair", Icon.CROSSHAIR);
        if (pixels == null || pixels.length != Crosshairs.SIZE * Crosshairs.SIZE) pixels = Crosshairs.presets().get(2);
        add(new Value.Other(DRAWING, this::drawing));
        shape = pick("shape", "drawn", "plus", "cross", "circle", "square", "none");
        scale = number("scale", 1, 0.5, 4, 0.25, "x").when(this::drawn);
        size = number("size", 5, 1, 16, 0.5, "").when(() -> !drawn());
        gap = number("gap", 2, 0, 10, 0.5, "").when(() -> shape.is("plus") || shape.is("cross"));
        thick = number("thick", 1, 0.5, 5, 0.5, "").when(() -> !drawn());
        dot = flag("dot", false).when(() -> !drawn());
        edge = flag("edge", true).when(() -> !drawn());
        color = ink("color", 0xFFFFFFFF);
        aims = flag("aims", false);
        aimed = ink("aimed", 0xFFFF4040).when(() -> aims.on());
        behind = flag("behind", false);
    }

    private boolean drawn() {
        return shape.is("drawn");
    }

    /** Around the middle of the window. {@code aiming} is whether it lies on somebody. */
    public void draw(Pen pen, boolean aiming) {
        int argb = aims.on() && aiming ? aimed.argb() : color.argb();
        pen.push(pen.width() / 2f, pen.height() / 2f, drawn() ? scale.asFloat() : 1);
        if (drawn()) {
            float corner = -Crosshairs.SIZE / 2f;
            for (int i = 0; i < pixels.length; i++) {
                if (pixels[i] >>> 24 == 0) continue;
                pen.panel(corner + i % Crosshairs.SIZE, corner + i / Crosshairs.SIZE, 1, 1, 0, tint(pixels[i], argb));
            }
        } else {
            if (edge.on()) parts(pen, 0.5f, 0xFF000000 & argb);
            parts(pen, 0, argb);
        }
        pen.pop();
    }

    private void parts(Pen pen, float more, int argb) {
        float half = thick.asFloat() / 2 + more;
        float from = gap.asFloat() - more;
        float to = gap.asFloat() + size.asFloat() + more;
        switch (shape.get()) {
            case "plus" -> {
                pen.panel(from, -half, to - from, half * 2, 0, argb);
                pen.panel(-to, -half, to - from, half * 2, 0, argb);
                pen.panel(-half, from, half * 2, to - from, 0, argb);
                pen.panel(-half, -to, half * 2, to - from, 0, argb);
            }
            case "cross" -> {
                // Steps of half a unit read as a slanted line.
                for (float at = from; at < to; at += 0.5f) {
                    float d = at * 0.7071f;
                    for (int side = 0; side < 4; side++) {
                        pen.panel((side & 1) == 0 ? d - half : -d - half, (side & 2) == 0 ? d - half : -d - half, half * 2, half * 2, 0, argb);
                    }
                }
            }
            case "circle" -> {
                int steps = Math.max(24, Math.round(size.asFloat() * 14));
                for (int i = 0; i < steps; i++) {
                    double angle = Math.PI * 2 * i / steps;
                    pen.panel((float) Math.cos(angle) * size.asFloat() - half, (float) Math.sin(angle) * size.asFloat() - half, half * 2, half * 2, 0, argb);
                }
            }
            case "square" -> {
                float s = size.asFloat();
                pen.panel(-s - half, -s - half, s * 2 + half * 2, half * 2, 0, argb);
                pen.panel(-s - half, s - half, s * 2 + half * 2, half * 2, 0, argb);
                pen.panel(-s - half, -s + half, half * 2, s * 2 - half * 2, 0, argb);
                pen.panel(s - half, -s + half, half * 2, s * 2 - half * 2, 0, argb);
            }
            default -> {
            }
        }
        if (dot.on()) pen.panel(-half, -half, half * 2, half * 2, 0, argb);
    }

    private static int tint(int pixel, int tint) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) result |= (pixel >>> shift & 255) * (tint >>> shift & 255) / 255 << shift;
        return result;
    }

    private Setting drawing() {
        return new Setting.Pixels(DRAWING, Lang.get("pisan.set.crosshair.drawing"), Lang.get("pisan.set.crosshair.drawing.about"), Crosshairs.SIZE) {
            @Override
            public int[] pixels() {
                return pixels.clone();
            }

            @Override
            public void set(int[] next) {
                pixels = next.clone();
                Store.put(DRAWING, pixels);
                // Nobody draws a crosshair to then wonder why nothing changed.
                shape.set("drawn");
                Crosshair.this.set(true);
            }

            @Override
            public List<int[]> presets() {
                return Crosshairs.presets();
            }

            @Override
            public float scale() {
                return Crosshair.this.scale.asFloat() * guiScale;
            }

            @Override
            public int shown(int pixel, int behind) {
                return Crosshairs.shown(tint(pixel, color.argb()), behind, false);
            }

            @Override
            public boolean visible() {
                return drawn();
            }
        };
    }

    /** Window pixels per unit of the game's interface; told by the menu's screen. */
    public static float guiScale = 2;
}
