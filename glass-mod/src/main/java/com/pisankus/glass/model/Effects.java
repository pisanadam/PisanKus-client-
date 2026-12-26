package com.pisankus.glass.model;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

/** Which particles turn into others and what is done to sounds, kept in {@code config/pisankus-glass-effects.json}. */
public final class Effects {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** What the player made of one group of sounds. */
    static final class Sound {
        boolean on;
        /** The sound played instead, or empty for the group's own. A file of the player's own starts with {@link OwnSounds#MARK}. */
        String event = "";
        /** Of such a file: where it starts and how much of it is played, in seconds. 0 is all of it. */
        double start;
        double length;
        double volume = 100;
        double pitch = 1;

        boolean neutral() {
            return (event == null || event.isEmpty()) && volume == 100 && pitch == 1;
        }
    }

    private static final class Values {
        boolean particles;
        Map<String, String> swaps = new TreeMap<>();
        Map<String, Sound> sounds = new TreeMap<>();
    }

    private static Path file;
    private static Values values = new Values();

    public static void load(Path from) {
        file = from;
        try {
            if (Files.exists(from)) {
                Values read = GSON.fromJson(Files.readString(from), Values.class);
                if (read != null) {
                    if (read.swaps == null) read.swaps = new TreeMap<>();
                    if (read.sounds == null) read.sounds = new TreeMap<>();
                    read.sounds.values().removeIf(sound -> sound == null);
                    values = read;
                }
            }
        } catch (Exception broken) {
            // A damaged file only costs the player these choices, and is replaced on the next save.
            values = new Values();
        }
    }

    public static void save() {
        if (file == null) return;
        try {
            // Every group the menu has shown is in memory; only those the player touched are worth writing down.
            Values kept = new Values();
            kept.particles = values.particles;
            kept.swaps = values.swaps;
            values.sounds.forEach((group, sound) -> {
                if (sound.on || !sound.neutral()) kept.sounds.put(group, sound);
            });
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(kept));
        } catch (java.io.IOException ignored) {
            // Read-only folder: the choices simply last until the game closes.
        }
    }

    // --- Particles ---

    public static boolean swapping() {
        return values.particles;
    }

    static void swapping(boolean on) {
        values.particles = on;
    }

    /** The particle shown instead of {@code particle}, or null for itself. Both are ids without a namespace. */
    public static String swap(String particle) {
        return values.particles ? values.swaps.get(particle) : null;
    }

    static String chosenSwap(String particle) {
        return values.swaps.get(particle);
    }

    static void swap(String particle, String with) {
        if (with == null) values.swaps.remove(particle);
        else values.swaps.put(particle, with);
    }

    // --- Sounds ---

    /** The stored choices of a group, made on first use. */
    static Sound sound(String group) {
        return values.sounds.computeIfAbsent(group, id -> new Sound());
    }

    private static Sound active(String event) {
        SoundGroup group = SoundGroup.of(event);
        if (group == null) return null;
        Sound sound = values.sounds.get(group.id());
        return sound != null && sound.on ? sound : null;
    }

    /** The sound played instead of {@code event}, or null for itself. Both are ids without a namespace. */
    public static String replacement(String event) {
        Sound sound = active(event);
        return sound == null || sound.event == null || sound.event.isEmpty() || own(sound) ? null : sound.event;
    }

    /** The part of a player's own file played instead of {@code event}, or null. */
    public static OwnSounds.Cut own(String event) {
        Sound sound = active(event);
        return sound == null || !own(sound) ? null : OwnSounds.cut(sound.event.substring(OwnSounds.MARK.length()), sound.start, sound.length);
    }

    static boolean own(Sound sound) {
        return sound.event != null && sound.event.startsWith(OwnSounds.MARK);
    }

    /** Opens the files that are in use, so that the first hit does not have to wait for one. */
    public static void warm() {
        for (Sound sound : values.sounds.values()) {
            if (sound.on && own(sound)) OwnSounds.cut(sound.event.substring(OwnSounds.MARK.length()), sound.start, sound.length);
        }
    }

    public static float volume(String event) {
        Sound sound = active(event);
        return sound == null ? 1 : (float) Math.max(0, Math.min(4, sound.volume / 100));
    }

    public static float pitch(String event) {
        Sound sound = active(event);
        return sound == null ? 1 : (float) Math.max(0.25, Math.min(4, sound.pitch));
    }

    private Effects() {
    }
}
