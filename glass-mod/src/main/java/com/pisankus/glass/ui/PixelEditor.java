package com.pisankus.glass.ui;

import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.Setting;
import com.pisankus.glass.ui.Canvas.Face;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/** Where a crosshair is drawn: the squares, pictures to start from, a few inks, and how it looks in the game. */
final class PixelEditor {
    static final float HEIGHT = 285;
    private static final int WHITE = 0xF7FFFFFF;
    private static final int SOFT = 0xB8FFFFFF;
    private static final int[] INKS = {0xFFFFFFFF, 0xFF000000, 0xFFFF3B30, 0xFFFF9500, 0xFFFFD60A, 0xFF30D158, 0xFF32D7FF,
            0xFF0A84FF, 0xFFBF5AF2, 0xFFFF5FA2};
    /** Dark ground and a bright sky, the two a crosshair has to be seen in front of. */
    private static final int[] SCENES = {0xFF35492B, 0xFF9CC4F2};

    private final Ui ui;
    private final Host host;
    private final Deque<int[]> past = new ArrayDeque<>();
    private Setting.Pixels drawing;
    private int ink = INKS[0];
    private boolean erasing;
    private boolean mirrored = true;
    /** What the stroke being drawn puts down, and the square it reached last. */
    private int stroke;
    private int last = -1;
    private boolean drawingNow;

    PixelEditor(Ui ui, Host host) {
        this.ui = ui;
        this.host = host;
    }

    void draw(Setting.Pixels picture, float x, float y, float w, int accent) {
        if (drawing != picture) {
            drawing = picture;
            past.clear();
            drawingNow = false;
        }
        int[] pixels = picture.pixels();
        squares(picture, pixels, x, y);

        float left = x + HEIGHT + 20;
        float room = w - HEIGHT - 20;
        float at = y;
        List<int[]> presets = picture.presets();
        if (!presets.isEmpty()) {
            ui.text(Lang.get("pisankus.glass.crosshair.presets"), Face.MEDIUM, 11.5f, left, at + 6, SOFT);
            at += 18;
            int columns = 6;
            float tile = (room - (columns - 1) * 8) / columns;
            for (int i = 0; i < presets.size(); i++) {
                float tx = left + i % columns * (tile + 8);
                float ty = at + i / columns * (tile + 8);
                int[] preset = presets.get(i);
                boolean chosen = Arrays.equals(preset, pixels);
                String id = "preset:" + i;
                float glow = ui.hoverGlow(id, ui.over(tx, ty, tile, tile));
                ui.card(tx, ty, tile, tile, 11, chosen ? Ui.alpha(accent, 0.75f) : 0x26FFFFFF, chosen ? 0.8f : 0.4f, glow);
                thumbnail(preset, picture.size, tx, ty, tile);
                if (ui.clicked(id, tx, ty, tile, tile)) {
                    host.click();
                    if (!chosen) remember(pixels);
                    picture.set(preset.clone());
                }
            }
            int rows = (presets.size() + columns - 1) / columns;
            at += rows * (tile + 8) + 6;
        }

        float swatch = Math.min(22, (room - 9 * 8) / 10);
        for (int i = 0; i < INKS.length; i++) {
            float sx = left + i * (swatch + 8);
            boolean chosen = !erasing && ink == INKS[i];
            float grow = ui.spring("ink:" + i, chosen ? 1 : 0, 24, 0.7f) * 3;
            if (chosen) ui.fill(sx - grow, at - grow, swatch + grow * 2, swatch + grow * 2, swatch / 2 + grow, WHITE, 0, 0);
            ui.fill(sx, at, swatch, swatch, swatch / 2, INKS[i], 0.35f, 0);
            if (ui.clicked("ink!" + i, sx - 4, at - 5, swatch + 8, swatch + 10)) {
                host.click();
                ink = INKS[i];
                erasing = false;
            }
        }
        at += swatch + 14;

        float tx = left;
        String rubber = Lang.get("pisankus.glass.crosshair.eraser");
        String mirror = Lang.get("pisankus.glass.crosshair.mirror");
        float width = ui.width(rubber, Face.MEDIUM, 12) + 44;
        if (tool("rubber", rubber, Icon.ERASER, tx, at, width, erasing, accent)) erasing = !erasing;
        tx += width + 8;
        width = ui.width(mirror, Face.MEDIUM, 12) + 44;
        if (tool("mirror", mirror, Icon.FLIP, tx, at, width, mirrored, accent)) mirrored = !mirrored;
        tx += width + 8;
        if (tool("undo", "", Icon.UNDO, tx, at, 34, false, accent) && !past.isEmpty()) picture.set(past.pop());
        if (tool("empty", "", Icon.TRASH, tx + 42, at, 34, false, accent)) {
            remember(pixels);
            picture.set(new int[pixels.length]);
        }
        at += 34 + 14;

        float height = Math.max(60, y + HEIGHT - at);
        float half = (room - 8) / 2;
        for (int i = 0; i < SCENES.length; i++) {
            float sx = left + i * (half + 8);
            ui.fill(sx, at, half, height, 14, SCENES[i], 0.25f, 0);
            preview(picture, pixels, sx + half / 2, at + height / 2, height, SCENES[i]);
        }
    }

    private void squares(Setting.Pixels picture, int[] pixels, float x, float y) {
        int size = picture.size;
        float cell = (float) Math.floor(HEIGHT / size * ui.unit) / ui.unit;
        float side = cell * size;
        ui.shape(Shapes.WELL, x, y, side, side, 8, 0x66101418, 1, 0, 0, 0);
        float hair = Math.max(1, Math.round(ui.unit * 0.5f)) / ui.unit;
        int middle = size / 2;
        ui.rect(x + middle * cell, y, cell, side, 0x12FFFFFF);
        ui.rect(x, y + middle * cell, side, cell, 0x12FFFFFF);
        for (int i = 1; i < size; i++) {
            ui.rect(x + i * cell, y, hair, side, 0x1AFFFFFF);
            ui.rect(x, y + i * cell, side, hair, 0x1AFFFFFF);
        }
        for (int i = 0; i < pixels.length; i++) {
            if (pixels[i] == 0) continue;
            ui.rect(x + i % size * cell + hair, y + i / size * cell + hair, cell - hair, cell - hair, pixels[i]);
        }

        int column = (int) Math.floor((ui.mouseX - x) / cell);
        int row = (int) Math.floor((ui.mouseY - y) / cell);
        boolean inside = column >= 0 && row >= 0 && column < size && row < size && ui.over(x, y, side, side);
        if (inside && !host.touch()) ui.rect(x + column * cell + hair, y + row * cell + hair, cell - hair, cell - hair, 0x40FFFFFF);

        if (!ui.dragging("squares", x, y, side, side)) {
            drawingNow = false;
            return;
        }
        if (!inside) {
            last = -1;
            return;
        }
        int here = row * size + column;
        if (!drawingNow) {
            drawingNow = true;
            remember(pixels);
            // Going over a square of the same ink takes it away again, so a slip needs no trip to the eraser.
            stroke = erasing || pixels[here] == ink ? 0 : ink;
            last = -1;
        }
        int[] changed = pixels.clone();
        // A quick hand skips squares between two frames; the stroke must not.
        int from = last < 0 ? here : last;
        int steps = Math.max(Math.abs(from % size - column), Math.abs(from / size - row));
        for (int i = 0; i <= steps; i++) {
            float t = steps == 0 ? 1 : (float) i / steps;
            put(changed, size, Math.round(Ui.lerp(from % size, column, t)), Math.round(Ui.lerp(from / size, row, t)));
        }
        last = here;
        if (!Arrays.equals(changed, pixels)) picture.set(changed);
    }

    private void put(int[] pixels, int size, int x, int y) {
        pixels[y * size + x] = stroke;
        if (!mirrored) return;
        pixels[y * size + size - 1 - x] = stroke;
        pixels[(size - 1 - y) * size + x] = stroke;
        pixels[(size - 1 - y) * size + size - 1 - x] = stroke;
    }

    private void remember(int[] pixels) {
        past.push(pixels);
        if (past.size() > 40) past.removeLast();
    }

    private boolean tool(String id, String label, String icon, float x, float y, float w, boolean on, int accent) {
        float glow = ui.hoverGlow(id, ui.over(x, y, w, 34));
        float lit = ui.spring("tool:" + id, on ? 1 : 0, 22, 1);
        ui.fill(x, y, w, 34, 17, Ui.mix(Ui.alpha(0xFFFFFF, 0.12f + 0.1f * glow), Ui.alpha(accent, 0.85f), lit), 0.8f, glow);
        ui.icon(icon, 15, label.isEmpty() ? x + w / 2 : x + 19, y + 17, WHITE);
        ui.text(label, Face.MEDIUM, 12, x + 32, y + 17, WHITE);
        boolean clicked = ui.clicked(id, x, y, w, 34);
        if (clicked) host.click();
        return clicked;
    }

    /** A picture as large as fits into a square, for tiles and rows. */
    void thumbnail(int[] pixels, int size, float x, float y, float room) {
        float cell = Math.max(1, (float) Math.floor(room * ui.unit * 0.74f / size)) / ui.unit;
        paint(pixels, size, x + room / 2, y + room / 2, cell);
    }

    private void paint(int[] pixels, int size, float cx, float cy, float cell) {
        // From a whole window pixel on, or squares would come out in different sizes.
        float x = Math.round((cx - size * cell / 2) * ui.unit) / ui.unit;
        float y = Math.round((cy - size * cell / 2) * ui.unit) / ui.unit;
        for (int i = 0; i < pixels.length; i++) {
            if (pixels[i] != 0) ui.rect(x + i % size * cell, y + i / size * cell, cell, cell, pixels[i]);
        }
    }

    /** At its true size, as long as that fits. */
    private void preview(Setting.Pixels picture, int[] pixels, float cx, float cy, float room, int scene) {
        int[] shown = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) shown[i] = pixels[i] == 0 ? 0 : picture.shown(pixels[i], scene);
        paint(shown, picture.size, cx, cy, Math.min(picture.scale() / ui.unit, (room - 6) / picture.size));
    }
}
