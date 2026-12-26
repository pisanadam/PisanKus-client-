package com.pisankus.glass.mc;

import com.mojang.blaze3d.platform.InputConstants;
import com.pisankus.glass.model.Features;
import com.pisankus.glass.model.Waypoints;
import com.pisankus.glass.model.hud.Meter;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** The client's own keys, in the game's list of controls. */
public final class Keys {
    //? >=1.21.9
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(GlassMod.ID, "keys"));
    //? else
    //~ private static final String CATEGORY = "key.category.pisankus_glass.keys";
    //? end
    private static final int NONE = InputConstants.UNKNOWN.getValue();
    //? >=1.17
    private static final int RIGHT_SHIFT = InputConstants.KEY_RSHIFT;
    private static final int LEFT_ALT = InputConstants.KEY_LALT;
    //? else
    //~ private static final int RIGHT_SHIFT = org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT;
    //~ private static final int LEFT_ALT = org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT;
    //? end

    /** The launcher writes and reads this one by its name, see MENU_KEY in src/shared/keys.ts. */
    static final Own MENU = new Own("key.openHud", RIGHT_SHIFT);
    static final Own ZOOM = new Own("key.pisan.zoom", InputConstants.KEY_C);
    static final Own FREELOOK = new Own("key.pisan.freelook", LEFT_ALT);
    private static final Own MARK = new Own("key.pisan.mark", InputConstants.KEY_B);
    private static final Own WATCH = new Own("key.pisan.stopwatch", NONE);
    private static final Own BRIGHT = new Own("key.pisan.fullbright", NONE);
    private static final Own FIRST = new Own("key.pisan.quick.first", NONE);
    private static final Own SECOND = new Own("key.pisan.quick.second", NONE);
    private static final Own THIRD = new Own("key.pisan.quick.third", NONE);
    private static final List<Own> OURS = List.of(MENU, ZOOM, FREELOOK, MARK, WATCH, BRIGHT, FIRST, SECOND, THIRD);

    /**
     * One of our keys. The game gives a press to only one of the controls that share a key, up to 1.21.8 to any of them,
     * and C is also that for saved hotbars. So these are told of theirs in any case, see {@link #clicked} and {@link #held}.
     */
    static final class Own {
        final KeyMapping mapping;
        private int clicks;
        private boolean held;

        Own(String name, int key) {
            mapping = new KeyMapping(name, key, CATEGORY);
        }

        /** How often it was pressed since this was asked last. */
        int clicks() {
            int count = clicks;
            clicks = 0;
            return count;
        }

        boolean held() {
            return held;
        }

        private boolean is(InputConstants.Key key) {
            return !mapping.isUnbound() && mapping.saveString().equals(key.getName());
        }
    }

    /** The controls of the game with ours at the end. */
    public static KeyMapping[] with(KeyMapping[] keys) {
        if (Arrays.asList(keys).contains(MENU.mapping)) return keys;
        //? >=1.21.9
        //? else
        //~ // The controls are sorted by category and stop the game at one they do not know.
        //~ Map<String, Integer> categories = com.pisankus.glass.mixin.KeyMappingAccess.pisankusGlass$categories();
        //~ categories.putIfAbsent(CATEGORY, categories.size() + 1);
        //? end
        KeyMapping[] all = Arrays.copyOf(keys, keys.length + OURS.size());
        for (int i = 0; i < OURS.size(); i++) all[keys.length + i] = OURS.get(i).mapping;
        return all;
    }

    /** Once a tick, while there is a world. */
    static void tick(Minecraft minecraft) {
        if (MENU.clicks() > 0 && minecraft.gui.screen() == null) Screens.open();
        if (WATCH.clicks() > 0) Meter.watch();
        if (BRIGHT.clicks() > 0) Features.BRIGHT.set(!Features.BRIGHT.on());
        if (MARK.clicks() > 0 && Features.MARKS.on()) {
            Waypoints.add(null, minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ());
        }
        say(minecraft, FIRST, Features.QUICK.first.get());
        say(minecraft, SECOND, Features.QUICK.second.get());
        say(minecraft, THIRD, Features.QUICK.third.get());
    }

    private static void say(Minecraft minecraft, Own key, String text) {
        if (key.clicks() > 0 && Features.QUICK.on()) Talk.send(minecraft, text);
    }

    /** A key of the game was pressed. */
    public static void clicked(InputConstants.Key key) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options == null) return;
        if (minecraft.options.keyAttack.saveString().equals(key.getName())) Meter.click(true);
        if (minecraft.options.keyUse.saveString().equals(key.getName())) Meter.click(false);
        for (Own own : OURS) if (own.is(key)) own.clicks++;
    }

    /** A key of the game is down now, or no longer. */
    public static void held(InputConstants.Key key, boolean down) {
        for (Own own : OURS) if (own.is(key)) own.held = down;
    }

    /** A screen was opened, or the window left. */
    public static void released() {
        for (Own own : OURS) own.held = false;
    }

    private Keys() {
    }
}
