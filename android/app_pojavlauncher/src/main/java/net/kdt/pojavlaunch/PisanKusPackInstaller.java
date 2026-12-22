package net.kdt.pojavlaunch;

import android.content.res.AssetManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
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
        File modsDir = new File(gameDir, "mods");
        if (!modsDir.exists() && !modsDir.mkdirs()) {
            throw new IOException(PisanKusText.get(R.string.pisan_pack_mods_dir_failed, modsDir));
        }

        int skipped = 0;
        Set<String> present = new HashSet<>();
        Deque<String> wanted = new ArrayDeque<>();
        for (int i = 0; i < pack.mods.length; i++) {
            PisanKusPacks.Mod mod = pack.mods[i];
            listener.onModStarted(i + 1, pack.mods.length, mod);
            if (mod.breaks(gameVersion)) {
                listener.onModSkipped(mod, "breaks " + gameVersion);
                skipped++;
                continue;
            }
            JSONObject version;
            try {
                version = PisanKusModrinth.latestVersion(mod.slug, pack.loader, gameVersion);
            } catch (Exception e) {
                if (mod.essential) {
                    throw new IOException(PisanKusText.get(R.string.pisan_pack_mod_download_failed, mod.name), e);
                }
                listener.onModSkipped(mod, describe(e));
                skipped++;
                continue;
            }
            boolean resourcePack = false;
            if (version == null) {
                // Resource packs travel with the pack but are published for the
                // game itself, so this second ask is not a fallback — it is the
                // right question for them. Asking without any loader would also
                // find a mod's build for a loader this profile does not run.
                try {
                    version = PisanKusModrinth.latestVersion(mod.slug, "minecraft", gameVersion);
                    resourcePack = version != null;
                } catch (Exception ignored) {
                    version = null;
                }
            }
            if (version == null) {
                if (mod.essential) throw new EssentialMissingException(mod, gameVersion);
                listener.onModSkipped(mod, PisanKusText.get(R.string.pisan_pack_no_version_for, gameVersion));
                skipped++;
                continue;
            }
            try {
                File target = resourcePack ? new File(gameDir, "resourcepacks") : modsDir;
                String fileName = PisanKusModrinth.downloadPrimaryFile(version, target);
                // They used to land among the mods, where the game never looked.
                if (resourcePack) new File(modsDir, fileName).delete();
                present.add(version.optString("project_id"));
                addRequired(version, wanted);
                listener.onModInstalled(mod, fileName);
            } catch (Exception e) {
                if (mod.essential) {
                    throw new IOException(PisanKusText.get(R.string.pisan_pack_mod_download_failed, mod.name), e);
                }
                listener.onModSkipped(mod, describe(e));
                skipped++;
            }
        }
        installLibraries(wanted, present, pack.loader, gameVersion, modsDir);
        for (String id : pack.bundled) {
            // Without it the pack is still a pack, its features keep the menus
            // their own mods bring.
            if (PisanKusBundled.install(assets, modsDir, id, gameVersion) == null) skipped++;
        }
        return skipped;
    }

    /**
     * The libraries the mods ask for and the pack does not name.
     *
     * Fabric does not start at all while one is missing, so failing to fetch one
     * fails the install: a profile that cannot start is worse than no profile.
     */
    private static void installLibraries(Deque<String> wanted, Set<String> present, String loader,
                                         String gameVersion, File modsDir) throws IOException {
        while (!wanted.isEmpty()) {
            String project = wanted.poll();
            if (!present.add(project)) continue;
            JSONObject version = PisanKusModrinth.latestVersion(project, loader, gameVersion);
            // Named for another loader or version of the mod that asked for it.
            if (version == null) continue;
            PisanKusModrinth.downloadPrimaryFile(version, modsDir);
            addRequired(version, wanted);
        }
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
