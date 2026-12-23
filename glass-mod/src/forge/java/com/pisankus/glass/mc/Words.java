package com.pisankus.glass.mc;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.pisankus.glass.model.Lang;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Reads the menu's translations, which are in the format of newer versions, in the language the game is set to. */
final class Words {
    private static final Map<String, String> WORDS = new HashMap<>();
    private static String loaded;

    static void load() {
        String language = Minecraft.getMinecraft().getLanguageManager().getCurrentLanguage().getLanguageCode().toLowerCase(Locale.ROOT);
        if (language.equals(loaded)) return;
        loaded = language;
        WORDS.clear();
        for (String file : new String[]{"en_us", "poly/en_us", language, "poly/" + language}) read(file);
        Lang.translate = key -> WORDS.getOrDefault(key, key);
        Lang.known = WORDS::containsKey;
    }

    /** The words of OneConfig's mods are in files of their own, which the other versions have no use for. */
    private static void read(String language) {
        try (InputStream file = Words.class.getResourceAsStream("/assets/" + GlassMod.ID + "/lang/" + language + ".json")) {
            if (file == null) return;
            Map<String, String> read = new Gson().fromJson(new InputStreamReader(file, StandardCharsets.UTF_8),
                    new TypeToken<Map<String, String>>() {
                    }.getType());
            WORDS.putAll(read);
        } catch (IOException broken) {
            GlassMod.LOG.error("Could not read the translations", broken);
        }
    }

    private Words() {
    }
}
