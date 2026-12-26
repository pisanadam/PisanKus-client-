package com.pisankus.glass.mc;

import java.lang.reflect.Method;

/**
 * Talks to PisanKus Client on Android, which draws its own buttons over the game. They would lie on top of the menu, so
 * it is told when to take them away. Other launchers do not know the message, or do not have the class, and nothing
 * happens there.
 */
final class Phone {
    static final int MENU_CLOSED = 0;
    static final int MENU_OPEN = 1;
    static final int KEYBOARD_AWAY = 2;
    static final int KEYBOARD = 3;
    /** Lets the player pick a recording, and puts it into the folder pisankus-sounds. */
    static final int PICK_SOUND = 4;
    /** Kept in step with {@code NOTIF_TYPE_MOD_MENU} in the app's CallbackBridge. */
    private static final int MOD_MENU = 5075;

    private static Method notify;
    private static boolean missing = !GlassMod.TOUCH;

    static void tell(int action) {
        if (missing) return;
        try {
            if (notify == null) {
                notify = Class.forName("org.lwjgl.glfw.CallbackBridge").getMethod("nativeNotifyLauncher", int.class, int[].class);
            }
            notify.invoke(null, MOD_MENU, new int[]{action});
        } catch (Throwable absent) {
            missing = true;
            GlassMod.LOG.info("This launcher does not hide its buttons for the menu: {}", absent.toString());
        }
    }

    private Phone() {
    }
}
