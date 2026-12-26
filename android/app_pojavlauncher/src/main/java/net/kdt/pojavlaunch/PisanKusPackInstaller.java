package net.kdt.pojavlaunch;

import android.content.res.AssetManager;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Downloads a pack's mods, and its resource packs, into a profile's own folder.
 *
 * The list is resolved per game version rather than pinned: a mod's file for
 * 1.20.1 is not the file for 26.2, and Modrinth is the only thing that knows
 * which is which. Asking it per version is also what keeps a pack working when
 * a new Minecraft release lands, without anyone editing a list of file names.
 */
public class PisanKusPackInstaller {

    public interface Listener {
        /** {@code index} is 1-based; {@code total} is the whole set, including any that fail. */
        void onModStarted(int index, int total, PisanKusPacks.Mod mod);
        void onModInstalled(PisanKusPacks.Mod mod, String fileName);
        /** A mod with no build for this version is skipped, not fatal. */
        void onModSkipped(PisanKusPacks.Mod mod, String reason);
    }

    /** Raised when a mod the pack cannot do without has no build for the chosen version. */
    public static class EssentialMissingException extends IOException {
        public final PisanKusPacks.Mod mod;

        EssentialMissingException(PisanKusPacks.Mod mod, String gameVersion) {
            super(PisanKusText.get(R.string.pisan_pack_mod_unpublished, mod.name, gameVersion));
            this.mod = mod;
        }
    }

    /** Which part of the work a call is for. */
    private enum Mode {
        /** The player asked for the pack: everything on the list, also what was deleted since. */
        INSTALL,
        /** All of the changes or none of them, and what the player deleted stays deleted. */
        UPDATE,
        /** Only counts what an update would change. */
        CHECK
    }

    /**
     * Downloads every mod that has a build for this loader and game version, and
     * returns how many were skipped.
     *
     * A missing mod is skipped rather than aborting the run: a pack spans dozens
     * of projects that update on their own schedules, and on the day a new
     * Minecraft version lands most of them will be ready while a few are not.
     * Stopping at the first gap would mean nothing installs at all. The
     * essential entries are the exception — without those the profile is not the
     * pack the player asked for.
     *
     * Blocking; call it off the main thread.
     */
    public static int install(PisanKusPacks.Pack pack, File gameDir, String gameVersion, AssetManager assets,
                              Listener listener) throws IOException {
        return new PisanKusPackInstaller(pack, gameDir, gameVersion, assets, listener, Mode.INSTALL).run();
    }

    /**
     * Brings a profile up to the pack as it is today.
     *
     * Nothing is touched before every file has arrived: Sodium at its new build
     * and an add-on of it at the old one is a game that does not start.
     */
    public static void update(PisanKusPacks.Pack pack, File gameDir, String gameVersion, AssetManager assets,
                              Listener listener) throws IOException {
        new PisanKusPackInstaller(pack, gameDir, gameVersion, assets, listener, Mode.UPDATE).run();
    }

    /** How many mods an update would add, renew or take out. The answer is kept in the profile's record. */
    public static int check(PisanKusPacks.Pack pack, File gameDir, String gameVersion, AssetManager assets) throws IOException {
        return new PisanKusPackInstaller(pack, gameDir, gameVersion, assets, null, Mode.CHECK).run();
    }

    private final PisanKusPacks.Pack pack;
    private final File gameDir;
    private final String gameVersion;
    private final AssetManager assets;
    private final Listener listener;
    private final Mode mode;
    private final PisanKusPackRecord record;
    /** Downloads wait here until all of them are complete. */
    private final File waiting;
    private final List<PisanKusPackRecord.Entry> arrived = new ArrayList<>();
    /** Listed mods without an answer about their build for this version. */
    private final Set<String> unanswered = new HashSet<>();
    private boolean incomplete;
    private int changes;
    private int skipped;

    private PisanKusPackInstaller(PisanKusPacks.Pack pack, File gameDir, String gameVersion, AssetManager assets,
                                  Listener listener, Mode mode) {
        this.pack = pack;
        this.gameDir = gameDir;
        this.gameVersion = gameVersion;
        this.assets = assets;
        this.listener = listener;
        this.mode = mode;
        this.record = new PisanKusPackRecord(gameDir);
        this.waiting = new File(gameDir, ".pisankus-pack-new");
    }

    private int run() throws IOException {
        // A check and an install would clear each other's downloads.
        synchronized (PisanKusPackInstaller.class) {
            return runAlone();
        }
    }

    private int runAlone() throws IOException {
        File modsDir = new File(gameDir, "mods");
        if (!modsDir.exists() && !modsDir.mkdirs()) {
            throw new IOException(PisanKusText.get(R.string.pisan_pack_mods_dir_failed, modsDir));
        }
        record.recognise(gameDir);
        clear(waiting);
        try {
            Set<String> named = new HashSet<>();
            Deque<String> wanted = new ArrayDeque<>();
            modsOfPack(named, wanted);
            libraries(wanted, named);
            List<PisanKusPackRecord.Entry> dropped = dropped(named);
            changes += dropped.size();

            for (String id : pack.bundled) {
                boolean missing = !PisanKusBundled.present(modsDir, id) && PisanKusBundled.has(assets, id, gameVersion);
                if (missing && !record.known()) changes++;
            }
            if (mode == Mode.CHECK) {
                record.pending = changes;
            } else {
                apply(dropped);
                for (String id : pack.bundled) {
                    // One the player deleted stays deleted; one that is there is renewed when the game starts.
                    if (mode == Mode.UPDATE && record.known() && !PisanKusBundled.present(modsDir, id)) continue;
                    // Without it the pack is still a pack, its features keep the menus
                    // their own mods bring.
                    if (PisanKusBundled.install(assets, modsDir, id, gameVersion) == null) skipped++;
                }
                record.pending = 0;
                // What is left of an old profile's files and is not of the pack is the player's.
                if (!record.known()) record.entries.keySet().retainAll(named);
                record.markInstalled();
            }
            record.checkedAt = System.currentTimeMillis();
            record.checkedBy = BuildConfig.VERSION_CODE;
            record.save();
            return mode == Mode.CHECK ? changes : skipped;
        } finally {
            clear(waiting);
        }
    }

    /** Fetches what the list asks for, and notes in {@code wanted} the libraries it needs. */
    private void modsOfPack(Set<String> named, Deque<String> wanted) throws IOException {
        for (int i = 0; i < pack.mods.length; i++) {
            PisanKusPacks.Mod mod = pack.mods[i];
            if (listener != null) listener.onModStarted(i + 1, pack.mods.length, mod);
            if (mod.breaks(gameVersion)) {
                skip(mod, "breaks " + gameVersion);
                continue;
            }
            JSONObject version;
            boolean resourcePack = false;
            try {
                version = PisanKusModrinth.latestVersion(mod.slug, pack.loader, gameVersion);
                if (version == null) {
                    // Resource packs travel with the pack but are published for the
                    // game itself, so this second ask is not a fallback — it is the
                    // right question for them. Asking without any loader would also
                    // find a mod's build for a loader this profile does not run.
                    version = PisanKusModrinth.latestVersion(mod.slug, "minecraft", gameVersion);
                    resourcePack = version != null;
                }
            } catch (IOException e) {
                if (mode != Mode.INSTALL) throw e;
                if (mod.essential) {
                    throw new IOException(PisanKusText.get(R.string.pisan_pack_mod_download_failed, mod.name), e);
                }
                skip(mod, describe(e));
                unanswered.add(mod.slug);
                incomplete = true;
                continue;
            }
            if (version == null) {
                if (mod.essential) throw new EssentialMissingException(mod, gameVersion);
                skip(mod, PisanKusText.get(R.string.pisan_pack_no_version_for, gameVersion));
                // It may have had a build once. That one stays.
                unanswered.add(mod.slug);
                continue;
            }
            named.add(version.optString("project_id"));
            addRequired(version, wanted);
            try {
                String fileName = fetch(version, mod.slug, resourcePack ? "resourcepacks" : "mods", false);
                if (listener != null && fileName != null) listener.onModInstalled(mod, fileName);
            } catch (IOException e) {
                if (mode != Mode.INSTALL) throw e;
                if (mod.essential) {
                    throw new IOException(PisanKusText.get(R.string.pisan_pack_mod_download_failed, mod.name), e);
                }
                skip(mod, describe(e));
            }
        }
    }

    private void skip(PisanKusPacks.Mod mod, String reason) {
        if (listener != null) listener.onModSkipped(mod, reason);
        skipped++;
    }

    /**
     * The libraries the mods ask for and the pack does not name.
     *
     * Fabric does not start at all while one is missing, so failing to fetch one
     * fails the install: a profile that cannot start is worse than no profile.
     */
    private void libraries(Deque<String> wanted, Set<String> named) throws IOException {
        while (!wanted.isEmpty()) {
            String project = wanted.poll();
            if (!named.add(project)) continue;
            JSONObject version = PisanKusModrinth.latestVersion(project, pack.loader, gameVersion);
            // Named for another loader or version of the mod that asked for it.
            if (version == null) continue;
            fetch(version, "", "mods", true);
            addRequired(version, wanted);
        }
    }

    /**
     * Downloads one file to where it waits, unless the profile has it already.
     * Returns its name, or null when there was nothing to do.
     */
    private String fetch(JSONObject version, String slug, String folder, boolean needed) throws IOException {
        String project = version.optString("project_id");
        PisanKusPackRecord.Entry before = record.entries.get(project);
        File present = before == null ? null : before.find(gameDir);
        if (present != null && before.versionId.equals(version.optString("id")) && before.folder.equals(folder)) return null;
        // On the record but not in the folder: the player took it out.
        if (before != null && present == null && mode != Mode.INSTALL && !needed) return null;
        changes++;
        if (mode == Mode.CHECK) return null;
        String fileName = PisanKusModrinth.downloadPrimaryFile(version, new File(waiting, folder));
        arrived.add(new PisanKusPackRecord.Entry(project, version.optString("id"), slug, folder, fileName));
        return fileName;
    }

    /** Mods the pack put here once and does not have any more. */
    private List<PisanKusPackRecord.Entry> dropped(Set<String> named) {
        List<PisanKusPackRecord.Entry> dropped = new ArrayList<>();
        // The libraries of a mod nobody could be asked about are not known either.
        if (incomplete) return dropped;
        for (PisanKusPackRecord.Entry entry : record.all()) {
            if (unanswered.contains(entry.slug)) continue;
            if (named.contains(entry.projectId) || entry.find(gameDir) == null) continue;
            // Without a record it can be the player's own, unless an older list is known to have had it.
            if (!record.known() && !Arrays.asList(PisanKusPacks.WITHDRAWN).contains(entry.projectId)) continue;
            dropped.add(entry);
        }
        return dropped;
    }

    private void apply(List<PisanKusPackRecord.Entry> dropped) throws IOException {
        for (PisanKusPackRecord.Entry entry : dropped) {
            File present = entry.find(gameDir);
            if (present != null) present.delete();
            record.entries.remove(entry.projectId);
        }
        for (PisanKusPackRecord.Entry entry : arrived) {
            PisanKusPackRecord.Entry before = record.entries.get(entry.projectId);
            File old = before == null ? null : before.find(gameDir);
            boolean disabled = old != null && old.getName().endsWith(".disabled");
            File directory = new File(gameDir, entry.folder);
            if (!directory.exists() && !directory.mkdirs()) {
                throw new IOException(PisanKusText.get(R.string.pisan_pack_mods_dir_failed, directory));
            }
            File target = new File(directory, disabled ? entry.file + ".disabled" : entry.file);
            if (!new File(new File(waiting, entry.folder), entry.file).renameTo(target)) {
                throw new IOException(PisanKusText.get(R.string.pisan_modrinth_replace_failed));
            }
            if (old != null && !old.equals(target)) old.delete();
            if (before != null && "resourcepacks".equals(entry.folder)) followRename(before.file, entry.file);
            // Resource packs used to land among the mods, where the game never looked.
            if ("resourcepacks".equals(entry.folder)) new File(new File(gameDir, "mods"), entry.file).delete();
            record.put(entry);
        }
    }

    /** The texture pack that was switched on stays on under its new file name. */
    private void followRename(String from, String to) throws IOException {
        File options = new File(gameDir, "options.txt");
        if (from.equals(to) || !options.isFile()) return;
        String[] lines = Tools.read(options).split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (!lines[i].startsWith("resourcePacks:") && !lines[i].startsWith("incompatibleResourcePacks:")) continue;
            lines[i] = lines[i].replace("\"file/" + from + "\"", "\"file/" + to + "\"")
                    .replace("\"" + from + "\"", "\"" + to + "\"");
        }
        Tools.write(options.getAbsolutePath(), TextUtils.join("\n", lines));
    }

    private static void clear(File directory) {
        File[] files = directory.listFiles();
        if (files != null) for (File file : files) clear(file);
        directory.delete();
    }

    private static void addRequired(JSONObject version, Deque<String> wanted) {
        JSONArray dependencies = version.optJSONArray("dependencies");
        if (dependencies == null) return;
        for (int i = 0; i < dependencies.length(); i++) {
            JSONObject dependency = dependencies.optJSONObject(i);
            if (dependency == null || !"required".equals(dependency.optString("dependency_type"))) continue;
            if (!dependency.isNull("project_id")) wanted.add(dependency.optString("project_id"));
        }
    }

    private static String describe(Exception e) {
        return e.getMessage() == null ? e.toString() : e.getMessage();
    }
}
