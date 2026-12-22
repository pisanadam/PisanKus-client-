package com.pisankus.glass.axolotl;

import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory;
import io.github.axolotlclient.bridge.render.AxoWindow;
import io.github.axolotlclient.modules.hud.HudManagerCommon;
import io.github.axolotlclient.modules.hud.gui.component.HudEntry;
import io.github.axolotlclient.modules.hud.util.Rectangle;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds room for a HUD element that was just switched on.
 *
 * AxolotlClient starts almost all of them in the top left corner, on top of each other, so switching on three of them
 * gives an unreadable pile. Only an element still in that corner is moved; one the player has placed stays put.
 */
final class Placement {
    private static final int GAP = 4;
    /** Below this part of the screen are the chat and the hotbar. */
    private static final double FLOOR = 0.72;

    static void settle(OptionCategory category) {
        HudManagerCommon hud = HudManagerCommon.getInstance();
        List<Rectangle> taken = new ArrayList<>();
        HudEntry entry = null;
        for (HudEntry other : hud.getMoveableEntries()) {
            if (other.getCategory() == category) entry = other;
            else taken.add(other.getTrueBounds());
        }
        AxoWindow window = AxoWindow.getWindow();
        if (entry == null || window == null) return;
        entry.onBoundsUpdate();
        if (entry.getRawTrueX() != 0 || entry.getRawTrueY() != 0) return;

        int width = entry.getTrueWidth();
        int height = entry.getTrueHeight();
        int right = (int) window.br$getScaledWidth() - GAP - width;
        int floor = (int) (window.br$getScaledHeight() * FLOOR);
        for (int x : new int[]{GAP, right}) {
            int y = drop(taken, x, width, height);
            if (y + height <= floor) {
                move(entry, x, y);
                return;
            }
        }
        // Both sides are full: a second column beside the first.
        int beside = GAP;
        for (Rectangle bounds : taken) {
            if (bounds.x() <= GAP) beside = Math.max(beside, bounds.x() + bounds.width() + GAP);
        }
        move(entry, beside, drop(taken, beside, width, height));
    }

    /** The highest free spot in a column. */
    private static int drop(List<Rectangle> taken, int x, int width, int height) {
        int y = GAP;
        for (int i = 0; i < taken.size(); i++) {
            Rectangle bounds = taken.get(i);
            boolean apart = x >= bounds.x() + bounds.width() + GAP || bounds.x() >= x + width + GAP
                    || y >= bounds.y() + bounds.height() + GAP || bounds.y() >= y + height + GAP;
            if (apart) continue;
            y = bounds.y() + bounds.height() + GAP;
            // Lower down it may meet one that was already passed.
            i = -1;
        }
        return y;
    }

    private static void move(HudEntry entry, int x, int y) {
        entry.setPos(x + entry.offsetTrueWidth(), y + entry.offsetTrueHeight());
    }

    private Placement() {
    }
}
