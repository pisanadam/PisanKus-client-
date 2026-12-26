package com.pisankus.glass.mc;

import com.pisankus.glass.axolotl.AxolotlSource;
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory;
//? axolotl>=3.1
import io.github.axolotlclient.AxolotlClientConfig.api.ui.ConfigUI;
//? end
import io.github.axolotlclient.AxolotlClientConfig.api.ui.screen.ConfigScreen;
import io.github.axolotlclient.modules.hud.HudEditScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Field;

/**
 * Puts the glass menu where AxolotlClient opens its own screens. Whenever anything about that fails, for instance after
 * an update of AxolotlClient, the original screen is shown and the swap stays off for the rest of the session.
 */
public final class ScreenSwap {
    static boolean enabled;
    private static boolean original;

    public static Screen swap(Screen next) {
        if (!enabled || original || next == null) return next;
        try {
            return Inner.swap(next);
        } catch (Throwable failure) {
            disable(failure);
            return next;
        }
    }

    /** Whether a phone needs a button for the menu: there is no Right Shift on a touch screen. */
    public static boolean needsButton() {
        return enabled && GlassMod.TOUCH;
    }

    /** What Right Shift does. */
    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new HudEditScreen(minecraft.gui.screen()));
    }

    static void disable(Throwable reason) {
        if (enabled) GlassMod.LOG.error("The glass menu is off until the next start, AxolotlClient's own screens take over", reason);
        enabled = false;
    }

    /** AxolotlClient's own screen for some of its options. */
    static Screen original(OptionCategory category, Screen back) {
        //? axolotl>=3.1
        return ConfigUI.getInstance().getScreen(HudEditScreen.class.getClassLoader(), category, back);
        //? else
        //~ return new ConfigScreen(back, (io.github.axolotlclient.AxolotlClientConfig.options.OptionCategory) category,
        //~         io.github.axolotlclient.AxolotlClient.modid);
        //? end
    }

    /** Shows a screen as it is. */
    static void show(Screen screen) {
        original = true;
        try {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.gui.setScreen(screen);
        } finally {
            original = false;
        }
    }

    /** Apart, so that this class can be loaded without AxolotlClient. */
    private static final class Inner {
        static Screen swap(Screen next) throws IllegalAccessException {
            Minecraft minecraft = Minecraft.getInstance();
            Screen current = minecraft.gui.screen();
            // Inside AxolotlClient's own screens the player asked for them; its sub pages stay its own.
            if (current instanceof ConfigScreen) return next;
            if (next.getClass() == HudEditScreen.class) return GlassRenderer.ready() ? new GlassScreen(current) : next;
            if (next instanceof ConfigScreen && GlassRenderer.ready()) {
                //? axolotl>=3.1
                //? else
                //~ // Other mods show their options with the same screen.
                //~ if (!io.github.axolotlclient.AxolotlClient.modid.equals(((ConfigScreen) next).modid)) return next;
                //? end
                OptionCategory category = AxolotlSource.known(category(next));
                GlassScreen screen = new GlassScreen(current);
                if (category == null) return next;
                return screen.show(category) || category.getName().equals("root") || current != null && !(current instanceof HudEditScreen)
                        ? screen : next;
            }
            return next;
        }

        /** The screens keep the category they show in a field, whose name differs between the looks AxolotlClient offers. */
        private static OptionCategory category(Object screen) throws IllegalAccessException {
            for (Class<?> type = screen.getClass(); type != null && type != Screen.class; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (OptionCategory.class.isAssignableFrom(field.getType())) {
                        field.setAccessible(true);
                        return (OptionCategory) field.get(screen);
                    }
                }
            }
            return null;
        }
    }

    private ScreenSwap() {
    }
}
