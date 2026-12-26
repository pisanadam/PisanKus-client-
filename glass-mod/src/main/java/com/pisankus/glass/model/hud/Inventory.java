package com.pisankus.glass.model.hud;

import com.pisankus.glass.ui.Icon;

import java.util.List;

/** The bag without opening it. */
final class Inventory extends Panel {
    Inventory() {
        super("inventory", Icon.BACKPACK);
        home(1, 1, -4, -4);
    }

    @Override
    protected void measure(Pen pen, Facts facts, boolean sample) {
        w = 9 * 18 + 4;
        h = 3 * 18 + 4;
    }

    @Override
    protected void draw(Pen pen, Facts facts, boolean sample) {
        sheet(pen);
        List<Facts.Piece> pieces = facts.inventory();
        for (int i = 0; i < pieces.size(); i++) {
            Facts.Piece piece = pieces.get(i);
            if (piece != null) pen.item(piece.stack(), 3 + i % 9 * 18, 3 + i / 9 * 18, piece.count() > 1 ? "" + piece.count() : "");
        }
    }
}
