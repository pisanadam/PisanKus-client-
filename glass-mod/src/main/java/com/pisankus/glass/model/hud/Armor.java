package com.pisankus.glass.model.hud;

import com.pisankus.glass.model.Value;
import com.pisankus.glass.ui.Icon;

import java.util.ArrayList;
import java.util.List;

/** What the player wears and holds, and how long it will last. */
final class Armor extends Panel {
    private final Value.Pick lay = pick("lay", "column", "row");
    private final Value.Pick wear = pick("wear", "percent", "left", "full", "none");
    private final Value.Flag tint = flag("tint", true);
    private final Value.Flag hand = flag("hand", true);
    private List<Facts.Piece> pieces = List.of();
    private float each;

    Armor() {
        super("armor", Icon.SHIELD);
        home(1, 1, -4, -4);
    }

    @Override
    protected void measure(Pen pen, Facts facts, boolean sample) {
        List<Facts.Piece> all = new ArrayList<>(facts.armor());
        if (hand.on()) all.addAll(facts.hands());
        all.removeIf(piece -> piece == null);
        if (all.isEmpty() && sample) {
            for (String id : new String[]{"diamond_helmet", "diamond_chestplate", "diamond_leggings", "diamond_boots"}) {
                all.add(new Facts.Piece(facts.item(id), 1, 300, 363));
            }
        }
        pieces = all;
        if (pieces.isEmpty()) {
            w = 0;
            return;
        }
        float widest = 0;
        for (Facts.Piece piece : pieces) widest = Math.max(widest, pen.measure(note(piece)));
        boolean column = lay.is("column");
        each = column ? 17 : Math.max(17, widest + 3);
        w = column ? 20 + (widest > 0 ? widest + 5 : 0) : each * pieces.size() + 4;
        h = column ? pieces.size() * 17 + 3 : widest > 0 ? 30 : 20;
    }

    private String note(Facts.Piece piece) {
        if (piece.max() <= 0) return piece.count() > 1 ? "" + piece.count() : "";
        return switch (wear.get()) {
            case "percent" -> piece.left() * 100 / piece.max() + "%";
            case "left" -> "" + piece.left();
            case "full" -> piece.left() + "/" + piece.max();
            default -> "";
        };
    }

    @Override
    protected void draw(Pen pen, Facts facts, boolean sample) {
        sheet(pen);
        boolean column = lay.is("column");
        for (int i = 0; i < pieces.size(); i++) {
            Facts.Piece piece = pieces.get(i);
            float x = column ? 2 : 2 + i * each + (each - 16) / 2;
            float y = column ? 2 + i * each : 2;
            pen.item(piece.stack(), x, y, null);
            String note = note(piece);
            float tx = column ? 21 : 2 + i * each + (each - pen.measure(note)) / 2;
            float ty = column ? y + 4 : 19;
            if (tint.on() && piece.max() > 0) {
                // Green while it is whole, yellow in the middle, red before it breaks.
                float share = Math.max(0, Math.min(1, piece.left() / (float) piece.max()));
                pen.text(note, tx, ty, 0xFF000000 | Value.Ink.hue(share / 3), shadow.on());
            } else {
                write(pen, note, tx, ty);
            }
        }
    }
}
