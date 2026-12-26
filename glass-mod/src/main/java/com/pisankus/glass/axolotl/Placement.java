package com.pisankus.glass.axolotl;

import com.mojang.blaze3d.platform.Window;
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory;
//? axolotl>=3.1.3
import io.github.axolotlclient.modules.hud.HudManagerCommon;
//? else
//~ import io.github.axolotlclient.modules.hud.HudManager;
//? end
//? axolotl>=3.1
//? else
//~ import io.github.axolotlclient.modules.hud.gui.AbstractHudEntry;
//? end
import io.github.axolotlclient.modules.hud.gui.component.HudEntry;
import io.github.axolotlclient.modules.hud.util.Rectangle;
import net.minecraft.client.Minecraft;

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
        //? axolotl>=3.1.3
        var hud = HudManagerCommon.getInstance();
        //? else
        //~ var hud = HudManager.getInstance();
        //? end
        List<Rectangle> taken = new ArrayList<>();
        HudEntry entry = null;
        for (HudEntry other : hud.getMoveableEntries()) {
            //? axolotl>=3.1
            boolean wanted = other.getCategory() == category;
            //? else
            //~ boolean wanted = other instanceof AbstractHudEntry known && known.getNameKey().equals(category.getName());
            //? end
            if (wanted) entry = other;
            else taken.add(other.getTrueBounds());
        }
        Window window = Minecraft.getInstance().getWindow();
        if (entry == null) return;
        entry.onBoundsUpdate();
        if (entry.getRawTrueX() != 0 || entry.getRawTrueY() != 0) return;

        int width = entry.getTrueWidth();
        int height = entry.getTrueHeight();
        int right = window.getGuiScaledWidth() - GAP - width;
        int floor = (int) (window.getGuiScaledHeight() * FLOOR);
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
        //? axolotl>=3.2
        entry.setPos(x + entry.offsetTrueWidth(), y + entry.offsetTrueHeight());
        //? else
        //~ entry.setX(x + entry.offsetTrueWidth());
        //~ entry.setY(y + entry.offsetTrueHeight());
        //? end
    }

    private Placement() {
    }
}
