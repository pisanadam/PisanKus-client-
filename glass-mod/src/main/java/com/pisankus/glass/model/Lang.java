package com.pisankus.glass.model;

import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/** The game's translations, handed in so that the menu itself does not depend on the game. */
public final class Lang {
    public static UnaryOperator<String> translate = key -> key;
    public static Predicate<String> known = key -> false;

    public static String get(String key) {
        return translate.apply(key);
    }

    public static String or(String key, String fallback) {
        return known.test(key) ? translate.apply(key) : fallback;
    }

    /** Tooltips written for AxolotlClient's own screens carry line breaks. */
    public static String plain(String text) {
        return text.replaceAll("\\s*(<br>|\\n)\\s*", " ").strip();
    }

    private Lang() {
    }
}
