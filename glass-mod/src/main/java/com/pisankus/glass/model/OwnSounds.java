package com.pisankus.glass.model;

import com.pisankus.glass.model.sound.Clip;
import com.pisankus.glass.model.sound.Recordings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Recordings of the player's own, in a folder next to the game's others. Whatever is put in there can be chosen. */
public final class OwnSounds {
    /** In front of the name of a file, where otherwise the id of one of the game's sounds stands. */
    static final String MARK = "own:";
    public static final List<String> KINDS = List.of("mp3", "mp4", "m4a", "aac", "wav", "ogg", "m4v", "mov");
    private static final long BIGGEST = 200L << 20;

    /** Lets the player point at a file. Answers on any thread, with null if they changed their mind. */
    public interface Chooser {
        void open(Consumer<Path> then);
    }

    /** What is played: a file as it was when it was opened, and which part of it. */
    public record Cut(String name, long stamp, double start, double length) {
        /** The same for the same recording, and fit for a name inside the game. */
        public String id() {
            return Integer.toHexString(name.hashCode()) + "_" + Long.toHexString(stamp) + "_" + Math.round(start * 100) + "_" + Math.round(length * 100);
        }

        /** Null if it cannot be opened any more. Takes a moment the first time. */
        public Clip clip() {
            CompletableFuture<Clip> whole = CLIPS.get(name + stamp);
            Clip clip = whole == null ? null : whole.join();
            return clip == null ? null : clip.part(start, length);
        }

        /** So long that two of them at once would only be noise. */
        public boolean lasting() {
            CompletableFuture<Clip> whole = CLIPS.get(name + stamp);
            Clip clip = whole == null ? null : whole.getNow(null);
            return clip != null && (length > 0 ? Math.min(length, clip.seconds() - start) : clip.seconds() - start) > 1.5;
        }
    }

    private static final Executor WORKER = Executors.newSingleThreadExecutor(work -> {
        Thread thread = new Thread(work, "PisanClient sounds");
        thread.setDaemon(true);
        return thread;
    });
    private static final Map<String, CompletableFuture<Clip>> CLIPS = new ConcurrentHashMap<>();
    /** What was last looked up in the folder: sounds are asked for far more often than files change. */
    private static final Map<String, long[]> STAMPS = new ConcurrentHashMap<>();
    private static Path folder;

    public static void init(Path at) {
        folder = at;
    }

    /** Made when it is first asked for. */
    public static Path folder() {
        try {
            Files.createDirectories(folder);
        } catch (IOException ignored) {
            // Opening it or writing into it will say so.
        }
        return folder;
    }

    /** The files that can be chosen, by name. */
    public static List<String> files() {
        if (folder == null || !Files.isDirectory(folder)) return List.of();
        try (Stream<Path> all = Files.list(folder)) {
            return all.filter(Files::isRegularFile).map(file -> file.getFileName().toString()).filter(OwnSounds::known)
                    .sorted(String.CASE_INSENSITIVE_ORDER).toList();
        } catch (IOException | java.io.UncheckedIOException unreadable) {
            return List.of();
        }
    }

    private static boolean known(String name) {
        return KINDS.contains(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT));
    }

    /** How a file is shown: its name without what kind it is. */
    static String label(String name) {
        int dot = name.lastIndexOf('.');
        String plain = dot > 0 ? name.substring(0, dot) : name;
        return plain.length() > 28 ? plain.substring(0, 27).trim() + "…" : plain;
    }

    /** The part of a file to play, or null if the file is gone. Starts to open it if that has not happened yet. */
    static Cut cut(String name, double start, double length) {
        long stamp = stamp(name);
        if (stamp == 0) return null;
        CLIPS.computeIfAbsent(name + stamp, key -> CompletableFuture.supplyAsync(() -> {
            try {
                return Recordings.read(folder.resolve(name));
            } catch (IOException broken) {
                return null;
            }
        }, WORKER));
        return new Cut(name, stamp, start, length);
    }

    private static long stamp(String name) {
        long now = System.nanoTime() / 1_000_000;
        long[] last = STAMPS.get(name);
        if (last != null && now - last[1] < 2000) return last[0];
        long stamp = 0;
        try {
            Path file = folder == null ? null : folder.resolve(name);
            // Out of a file of settings, which could have come from somebody else.
            if (file != null && file.normalize().getParent().equals(folder.normalize()) && Files.isRegularFile(file)) {
                stamp = Math.max(1, Files.getLastModifiedTime(file).toMillis() * 31 + Files.size(file));
            }
        } catch (IOException | RuntimeException unreadable) {
            stamp = 0;
        }
        STAMPS.put(name, new long[]{stamp, now});
        return stamp;
    }

    /** Opens a file and, if there is something to hear in it, copies it into the folder. Answers with its name there, or null. */
    static void add(Path from, Consumer<String> then) {
        WORKER.execute(() -> {
            String name = null;
            try {
                if (Files.size(from) <= BIGGEST) {
                    Clip clip = Recordings.read(from);
                    name = keep(from);
                    STAMPS.remove(name);
                    CLIPS.put(name + stamp(name), CompletableFuture.completedFuture(clip));
                }
            } catch (IOException | RuntimeException broken) {
                System.err.println("[PisanClient] Could not open " + from.getFileName() + " as a sound: " + broken.getMessage());
                name = null;
            }
            then.accept(name);
        });
    }

    private static String keep(Path from) throws IOException {
        Path home = folder();
        if (home.toAbsolutePath().normalize().equals(from.toAbsolutePath().normalize().getParent())) return from.getFileName().toString();
        String name = from.getFileName().toString();
        // A file picked by its contents and not by its name still has to show up in the list.
        if (!known(name)) name += ".mp3";
        String start = name.substring(0, name.lastIndexOf('.'));
        String kind = name.substring(name.lastIndexOf('.'));
        for (int i = 2; Files.exists(home.resolve(name)); i++) {
            if (Files.size(home.resolve(name)) == Files.size(from)) return name;
            name = start + " " + i + kind;
        }
        Files.copy(from, home.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        return name;
    }

    // --- Where somebody else brings the file ---

    /** What lay in the folder before, whom to tell, and until when to look. */
    private static List<String> before;
    private static Consumer<Path> waiting;
    private static long until;
    private static long next;

    /** On a phone the launcher lets the player pick a file and puts it into the folder. Answers once it is there. */
    public static void await(Consumer<Path> then) {
        folder();
        before = files();
        waiting = then;
        until = System.currentTimeMillis() + 300_000;
    }

    /** Once a tick, or as often as there is something to do. */
    public static void look() {
        if (waiting == null || System.currentTimeMillis() < next) return;
        next = System.currentTimeMillis() + 400;
        for (String name : files()) {
            if (before.contains(name)) continue;
            Consumer<Path> then = waiting;
            waiting = null;
            then.accept(folder.resolve(name));
            return;
        }
        if (System.currentTimeMillis() > until) waiting = null;
    }

    private OwnSounds() {
    }
}
