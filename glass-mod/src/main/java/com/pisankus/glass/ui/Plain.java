package com.pisankus.glass.ui;

/** The shapes of the menu without a shader, for graphics drivers that refuse it: the same places and colours, no glass. */
final class Plain {
    static void draw(Ui ui, int kind, float x, float y, float w, float h, float radius, int argb, float strength, float a) {
        switch (kind) {
            case Shapes.GLASS -> round(ui, x, y, w, h, radius, argb & 0xFFFFFF | 0xF0000000, strength);
            case Shapes.KNOB -> round(ui, x, y, w, h, radius, 0xFFFFFFFF, strength);
            case Shapes.HUES -> {
                for (int i = 0; i < 48; i++) ui.rect(x + w * i / 48, y, w / 48, h, 0xFF000000 | Ui.rgb(i / 48f, 1, 1));
            }
            case Shapes.OPACITIES -> {
                for (int i = 0; i < 32; i++) ui.rect(x + w * i / 32, y, w / 32, h, Ui.alpha(argb, i / 31f));
            }
            case Shapes.SHADES -> {
                for (int i = 0; i < 24; i++) {
                    for (int j = 0; j < 16; j++) {
                        ui.rect(x + w * i / 24, y + h * j / 16, w / 24, h / 16, 0xFF000000 | Ui.rgb(a, i / 23f, 1 - j / 15f));
                    }
                }
            }
            default -> round(ui, x, y, w, h, radius, argb, strength);
        }
    }

    private static void round(Ui ui, float x, float y, float w, float h, float radius, int argb, float strength) {
        int colour = Ui.alpha(argb, (argb >>> 24) / 255f * strength);
        float unit = ui.unit;
        int round = Math.round(Math.min(radius, Math.min(w, h) / 2) * unit);
        if (round < 2) {
            ui.rect(x, y, w, h, colour);
            return;
        }
        // Whole pixels all the way, or rows would overlap and show.
        float left = Math.round(x * unit) / unit, top = Math.round(y * unit) / unit;
        float wide = Math.round(w * unit) / unit, tall = Math.round(h * unit) / unit;
        float corner = round / unit;
        ui.rect(left, top + corner, wide, tall - corner * 2, colour);
        int from = 0;
        int inset = inset(round, 0);
        for (int row = 1; row <= round; row++) {
            int next = row == round ? -1 : inset(round, row);
            if (next == inset) continue;
            float in = inset / unit;
            ui.rect(left + in, top + from / unit, wide - in * 2, (row - from) / unit, colour);
            ui.rect(left + in, top + tall - row / unit, wide - in * 2, (row - from) / unit, colour);
            from = row;
            inset = next;
        }
    }

    private static int inset(int round, int row) {
        double up = round - row - 0.5;
        return (int) Math.round(round - Math.sqrt(round * round - up * up));
    }

    private Plain() {
    }
}
