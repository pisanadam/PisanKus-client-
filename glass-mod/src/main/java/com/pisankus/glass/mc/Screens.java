package com.pisankus.glass.mc;

import com.pisankus.glass.ui.Ui;
import net.minecraft.client.Minecraft;

/** Opens the menu. */
public final class Screens {
    /** Whether a phone needs a button for the menu: there is no Right Shift on a touch screen. */
    public static boolean needsButton() {
        return GlassMod.TOUCH;
    }

    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!GlassRenderer.ready()) Ui.plain = true;
        minecraft.gui.setScreen(new GlassScreen(minecraft.gui.screen()));
    }

    /** From here on the menu is drawn without the glass. */
    static void plain(Throwable reason) {
        GlassMod.LOG.error(Ui.plain ? "The menu does not work" : "The glass does not work here, so the menu does without", reason);
        Ui.plain = true;
    }

    private Screens() {
    }
}
