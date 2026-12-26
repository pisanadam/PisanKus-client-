package com.pisankus.glass.model.hud;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Counts what the game does not: clicks, hits, distances and the pace of the server. */
public final class Meter {
    private static final Deque<Long> LEFT = new ArrayDeque<>();
    private static final Deque<Long> RIGHT = new ArrayDeque<>();
    private static final long STARTED = System.currentTimeMillis();

    private static double reach;
    private static long reachAt;
    private static int combo;
    private static long comboAt;
    private static int target;
    private static double speed;
    private static double flat;
    private static double lastX = Double.NaN;
    private static double lastY;
    private static double lastZ;
    private static double tps = 20;
    private static long timeAt;
    private static long watchStarted;
    private static long watchKept;
    private static Map<String, Integer> carried;
    static float turnX;
    static float turnY;

    /** Items that came and went, the newest first. */
    static final Deque<Change> CHANGES = new ArrayDeque<>();

    record Change(String name, int amount, long at) {
    }

    // --- Clicks ---

    public static void click(boolean left) {
        (left ? LEFT : RIGHT).add(System.currentTimeMillis());
    }

    static int cps(boolean left) {
        Deque<Long> clicks = left ? LEFT : RIGHT;
        long since = System.currentTimeMillis() - 1000;
        while (!clicks.isEmpty() && clicks.peek() < since) clicks.poll();
        return clicks.size();
    }

    // --- Fights ---

    /** The player hits something {@code distance} blocks away. */
    public static void hit(int entity, double distance) {
        long now = System.currentTimeMillis();
        reach = distance;
        reachAt = now;
        combo = entity == target && now - comboAt < 2500 ? combo + 1 : 1;
        target = entity;
        comboAt = now;
    }

    /** The player was hit. */
    public static void hurt() {
        combo = 0;
    }

    static double reach() {
        return System.currentTimeMillis() - reachAt < 3000 ? reach : 0;
    }

    static int combo() {
        if (System.currentTimeMillis() - comboAt > 2500) combo = 0;
        return combo;
    }

    // --- The world ---

    /** Twenty times a second while there is a world. */
    public static void tick(double x, double y, double z) {
        double dx = x - lastX;
        double dy = y - lastY;
        double dz = z - lastZ;
        double way = Math.sqrt(dx * dx + dy * dy + dz * dz);
        // Teleporting is not moving.
        if (way < 20) {
            speed = speed * 0.6 + way * 20 * 0.4;
            flat = flat * 0.6 + Math.sqrt(dx * dx + dz * dz) * 20 * 0.4;
        } else {
            speed = 0;
            flat = 0;
        }
        lastX = x;
        lastY = y;
        lastZ = z;
        turnX *= 0.6f;
        turnY *= 0.6f;
    }

    /** The player left the world. */
    public static void leave() {
        lastX = Double.NaN;
        speed = 0;
        flat = 0;
        combo = 0;
        reachAt = 0;
        tps = 20;
        timeAt = 0;
        carried = null;
        CHANGES.clear();
    }

    static double speed(boolean level) {
        return level ? flat : speed;
    }

    /** The server tells the time once every twenty of its ticks. */
    public static void serverTime() {
        long now = System.nanoTime();
        if (timeAt != 0) {
            double seconds = (now - timeAt) / 1e9;
            // Two at once happen after joining, and say nothing.
            if (seconds > 0.3) tps = tps * 0.6 + Math.min(20, 20 / seconds) * 0.4;
        }
        timeAt = now;
    }

    static double tps() {
        // A server that stands still sends nothing at all.
        double silent = timeAt == 0 ? 0 : (System.nanoTime() - timeAt) / 1e9;
        return silent > 2.5 ? Math.min(tps, 20 / silent) : tps;
    }

    public static void turned(double x, double y) {
        turnX = Math.max(-1, Math.min(1, turnX + (float) x / 60));
        turnY = Math.max(-1, Math.min(1, turnY + (float) y / 60));
    }

    /** What the player carries now, by name. */
    public static void carries(Map<String, Integer> now) {
        if (carried != null) {
            Map<String, Integer> names = new LinkedHashMap<>(carried);
            names.putAll(now);
            for (String name : names.keySet()) {
                int more = now.getOrDefault(name, 0) - carried.getOrDefault(name, 0);
                if (more != 0) changed(name, more);
            }
        }
        carried = now;
    }

    private static void changed(String name, int amount) {
        long at = System.currentTimeMillis();
        List<Change> kept = new ArrayList<>(CHANGES);
        CHANGES.clear();
        for (Change old : kept) {
            // Picking up a heap gives one line that counts, not one for each.
            if (old.name.equals(name) && at - old.at < 1500 && old.amount > 0 == amount > 0) amount += old.amount;
            else CHANGES.add(old);
        }
        CHANGES.addFirst(new Change(name, amount, at));
        while (CHANGES.size() > 8) CHANGES.removeLast();
    }

    // --- Clocks ---

    static long session() {
        return System.currentTimeMillis() - STARTED;
    }

    /** Starts the stopwatch, or stops it. */
    public static void watch() {
        long now = System.currentTimeMillis();
        if (watchStarted == 0) {
            watchStarted = now;
        } else {
            watchKept += now - watchStarted;
            watchStarted = 0;
        }
    }

    public static void watchReset() {
        watchKept = 0;
        if (watchStarted != 0) watchStarted = System.currentTimeMillis();
    }

    static long watched() {
        return watchKept + (watchStarted == 0 ? 0 : System.currentTimeMillis() - watchStarted);
    }

    static String clock(long milliseconds, boolean tenths) {
        long seconds = milliseconds / 1000;
        String text = seconds >= 3600 ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format("%d:%02d", seconds / 60, seconds % 60);
        return tenths ? text + "." + milliseconds / 100 % 10 : text;
    }

    private Meter() {
    }
}
