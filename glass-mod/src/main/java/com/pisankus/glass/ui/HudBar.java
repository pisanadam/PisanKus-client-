package com.pisankus.glass.ui;

import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.Look;
import com.pisankus.glass.ui.Canvas.Face;

/** The strip of glass shown while HUD elements are being moved. */
public final class HudBar {
    public enum Action { NONE, SNAP, MENU, DONE }

    private static final int WHITE = 0xF7FFFFFF;
    private static final int SOFT = 0xB8FFFFFF;
    private final Ui ui = new Ui();
    private final Look look;
    private final boolean resizes;
    private float seconds;
    private float x;
    private float y;
    private float w;
    private float h;

    /** {@code resizes}: whether the editor lets elements be made larger by their corners. */
    public HudBar(Look look, boolean resizes) {
        this.look = look;
        this.resizes = resizes;
        ui.jump("open", 0);
    }

    public Shapes shapes() {
        return ui.shapes;
    }

    public boolean covers(float px, float py) {
        float at = px / ui.unit;
        float down = py / ui.unit;
        return at >= x && at < x + w && down >= y && down < y + h;
    }

    public void press() {
        ui.pressed = true;
        ui.down = true;
    }

    public void release() {
        ui.released = true;
        ui.down = false;
    }

    public Action frame(Canvas canvas, float dt, float mouseX, float mouseY, boolean snapping, boolean touch) {
        seconds += dt;
        float unit = Ui.unit(canvas, touch);
        ui.begin(canvas, unit, dt, seconds);
        ui.mouseX = mouseX / unit;
        ui.mouseY = mouseY / unit;
        float shown = ui.spring("open", 1, 17, 0.86f);
        ui.opacity = Ui.clamp(shown, 0, 1);
        int accent = look.accent();
        ui.shapes.accent(accent);
        ui.shapes.pointer(mouseX, mouseY, unit, 0);
        ui.shapes.look(look.blur() * unit, Ui.clamp(shown, 0, 1.15f), 0);

        String snap = Lang.get("pisankus.glass.snap");
        String menu = Lang.get("pisankus.glass.menu");
        String done = Lang.get("pisankus.glass.done");
        String hint = Lang.get("pisankus.glass.hud_hint" + (resizes ? "" : ".move") + (touch ? ".touch" : ""));
        float snapWidth = ui.width(snap, Face.MEDIUM, 12.5f) + 40 + 34;
        float menuWidth = ui.width(menu, Face.MEDIUM, 12.5f) + 32;
        float doneWidth = ui.width(done, Face.MEDIUM, 12.5f) + 36;
        w = 8 + snapWidth + menuWidth + 8 + doneWidth + 8;
        h = 50;
        x = (canvas.width() / unit - w) / 2;
        y = canvas.height() / unit * 0.5f + 34 + (1 - shown) * 12;
        ui.shape(Shapes.GLASS, x, y, w, h, 25, look.tint(), 1, 0.7f, look.clearness(), 0);
        float cy = y + h / 2;
        Action action = Action.NONE;

        ui.text(snap, Face.MEDIUM, 12.5f, x + 20, cy, WHITE);
        float at = ui.spring("snap", snapping ? 1 : 0, 24, 0.68f);
        float sx = x + 8 + snapWidth - 52;
        ui.shape(Shapes.WELL, sx, cy - 11, 40, 22, 11, Ui.mix(0x3D101418, Ui.alpha(accent, 1), at), 1, 0, 0, 0);
        ui.shape(Shapes.KNOB, sx + 2.5f + Ui.clamp(at, -0.05f, 1.05f) * 12, cy - 8.5f, 23, 17, 8.5f, 0xFFFFFFFF, 1, 0, 0, 0);
        if (ui.clicked("snap", x, y, snapWidth, h)) action = Action.SNAP;

        float mx = x + 8 + snapWidth;
        if (pill("menu", menu, mx, cy, menuWidth, 0x24FFFFFF)) action = Action.MENU;
        if (pill("done", done, mx + menuWidth + 8, cy, doneWidth, Ui.alpha(accent, 0.9f))) action = Action.DONE;

        float hintWidth = ui.width(hint, Face.MEDIUM, 11) + 28;
        float hx = (canvas.width() / unit - hintWidth) / 2;
        ui.shape(Shapes.GLASS, hx, y + h + 10, hintWidth, 26, 13, look.tint(), 1, 0.35f, look.clearness(), 0);
        ui.text(hint, Face.MEDIUM, 11, hx + 14, y + h + 23, SOFT);
        ui.end();
        return action;
    }

    private boolean pill(String id, String label, float x, float cy, float w, int argb) {
        float glow = ui.hoverGlow(id, ui.over(x, cy - 17, w, 34));
        ui.fill(x, cy - 17, w, 34, 17, Ui.mix(argb, Ui.alpha(argb, (argb >>> 24) / 255f + 0.14f), glow), 1, glow);
        ui.centred(label, Face.MEDIUM, 12.5f, x + w / 2, cy, WHITE);
        return ui.clicked(id, x, cy - 17, w, 34);
    }
}
