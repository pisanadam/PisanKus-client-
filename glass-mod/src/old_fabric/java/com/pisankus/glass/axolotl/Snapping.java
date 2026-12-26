package com.pisankus.glass.axolotl;

import io.github.axolotlclient.AxolotlClient;
import io.github.axolotlclient.AxolotlClientConfig.common.options.OptionCategory;
import io.github.axolotlclient.AxolotlClientConfig.options.BooleanOption;

/** Whether elements in the HUD editor line up with each other. Its editor keeps that to itself, but saves it with the rest. */
public final class Snapping {
    private static final BooleanOption SWITCH = find();

    private static BooleanOption find() {
        for (OptionCategory category : AxolotlClient.config.getSubCategories()) {
            if (!category.getName().equals("hudEditScreen")) continue;
            for (var option : category.getOptions()) {
                if (option instanceof BooleanOption found && option.getName().equals("snapping")) return found;
            }
        }
        return null;
    }

    public static boolean on() {
        return SWITCH != null && SWITCH.get();
    }

    public static void flip() {
        if (SWITCH != null) SWITCH.toggle();
    }

    private Snapping() {
    }
}
