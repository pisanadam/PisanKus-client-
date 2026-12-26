package com.pisankus.glass.model;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** What the player set, by name, in {@code config/pisanclient.json}. Only what differs from the start is in there. */
public final class Store {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path file;
    private static JsonObject values = new JsonObject();
    private static boolean dirty;

    public static void load(Path from) {
        file = from;
        values = new JsonObject();
        dirty = false;
        try {
            if (Files.exists(from)) {
                JsonObject read = GSON.fromJson(new String(Files.readAllBytes(from), java.nio.charset.StandardCharsets.UTF_8), JsonObject.class);
                if (read != null) values = read;
            }
        } catch (Exception broken) {
            // Kept beside the new one: somebody may have spent an evening on what is in it.
            try {
                Files.copy(from, from.resolveSibling(from.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException ignored) {
                // Then it is lost, and the game starts with everything as new.
            }
        }
    }

    public static void save() {
        if (file == null || !dirty) return;
        try {
            Files.createDirectories(file.getParent());
            // Written aside first, so that a crash in the middle does not cost the player everything.
            Path aside = file.resolveSibling(file.getFileName() + ".new");
            Files.write(aside, GSON.toJson(values).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Files.move(aside, file, StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (java.io.IOException ignored) {
            // Read-only folder: the choices simply last until the game closes.
        }
    }

    private static JsonPrimitive read(String id) {
        JsonElement value = values.get(id);
        return value instanceof JsonPrimitive ? (JsonPrimitive) value : null;
    }

    static boolean flag(String id, boolean standard) {
        JsonPrimitive value = read(id);
        return value != null && value.isBoolean() ? value.getAsBoolean() : standard;
    }

    static double number(String id, double standard) {
        JsonPrimitive value = read(id);
        return value != null && value.isNumber() ? value.getAsDouble() : standard;
    }

    static String text(String id, String standard) {
        JsonPrimitive value = read(id);
        return value != null && value.isString() ? value.getAsString() : standard;
    }

    static int[] numbers(String id) {
        if (!(values.get(id) instanceof JsonArray array)) return null;
        int[] read = new int[array.size()];
        try {
            for (int i = 0; i < read.length; i++) read[i] = array.get(i).getAsInt();
        } catch (RuntimeException broken) {
            return null;
        }
        return read;
    }

    /** Null takes the entry away again. */
    static void put(String id, Object value) {
        dirty = true;
        if (value == null) values.remove(id);
        else values.add(id, GSON.toJsonTree(value));
    }

    private Store() {
    }
}
