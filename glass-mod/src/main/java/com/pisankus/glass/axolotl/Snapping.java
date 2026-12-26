package com.pisankus.glass.axolotl;

//? axolotl>=3.2
import io.github.axolotlclient.modules.hud.HudManagerCommon;
//? else
//~ import io.github.axolotlclient.modules.hud.HudEditScreen;
//? end

/** Whether elements in the HUD editor line up with each other. */
public final class Snapping {
    //? axolotl>=3.2
    public static boolean on() {
        return HudManagerCommon.getInstance().isSnappingEnabled();
    }

    public static void flip() {
        HudManagerCommon.getInstance().toggleSnapping();
    }
    //? else
    //~ public static boolean on() {
    //~     return HudEditScreen.isSnappingEnabled();
    //~ }
    //~
    //~ public static void flip() {
    //~     HudEditScreen.toggleSnapping();
    //~ }
    //? end

    private Snapping() {
    }
}
