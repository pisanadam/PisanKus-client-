package com.pisankus.glass.polyfrost;

import com.pisankus.glass.model.Lang;

import java.util.Locale;

/** OneConfig's mods only speak English. Their words are looked up by themselves, so one translation serves all of them. */
final class Words {
    static String name(String english) {
        String plain = plain(english);
        return Lang.or("pisankus.glass.poly." + key(plain), plain);
    }

    /** The line under a name. */
    static String about(String name, String english) {
        if (english == null || english.isEmpty()) return "";
        return Lang.or("pisankus.glass.poly.about." + key(name), Lang.plain(plain(english)));
    }

    /** Without colour codes, and without the colon some names end with. */
    static String plain(String english) {
        String plain = english.replaceAll("§.", "").strip();
        return plain.endsWith(":") ? plain.substring(0, plain.length() - 1) : plain;
    }

    /** "X-Padding" becomes "x_padding". */
    static String key(String english) {
        return plain(english).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }

    private Words() {
    }
}
