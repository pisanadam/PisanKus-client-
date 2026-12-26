package com.pisankus.glass.mc;

import cc.polyfrost.oneconfig.config.core.OneKeyBind;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.util.List;

/**
 * The key that opens the menu, in the game's own list of controls.
 *
 * OneConfig listens for the key and keeps it among its own settings, where nobody looks for a key. This one only
 * shows it in the usual place: whichever of the two the player changes, the other follows.
 */
public final class MenuKey {
    private static final KeyBinding KEY = new KeyBinding("pisankus.glass.key", Keyboard.KEY_RSHIFT, "PisanKus");
    /** What both were at last; null until the game has read its options. */
    private static Integer known;

    static void register() {
        ClientRegistry.registerKeyBinding(KEY);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        OneKeyBind theirs = Preferences.oneConfigKeyBind;
        // OneConfig knows combinations of keys and the list of controls does not, so those are left alone.
        if (theirs == null || theirs.getSize() > 1) return;
        List<Integer> keys = theirs.getKeyBinds();
        int there = keys.isEmpty() ? Keyboard.KEY_NONE : keys.get(0);
        int here = KEY.getKeyCode();
        if (here == there) {
            known = here;
            return;
        }
        // At the start the one the player has changed counts, and after that the one that has just changed.
        boolean follow = known == null ? here == KEY.getKeyCodeDefault() : here == known;
        if (follow) {
            GameSettings options = Minecraft.getMinecraft().gameSettings;
            options.setOptionKeyBinding(KEY, there);
            KeyBinding.resetKeyBindingArrayAndHash();
            known = there;
        } else {
            theirs.clearKeys();
            if (here != Keyboard.KEY_NONE) theirs.addKey(here);
            known = here;
        }
    }
}
