package net.kdt.pojavlaunch;

import android.content.res.AssetManager;
import android.util.Log;

import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;

import java.io.File;

/**
 * Tells whether the pack a profile was made from has moved on: a mod has a newer
 * build, or the launcher's list gained or lost one.
 */
public final class PisanKusPackUpdates {
    private static final String TAG = "PisanKusPackUpdates";
    private static final long INTERVAL = 6 * 60 * 60 * 1000L;
    /** The PvP pack that became part of Pisan Optimized; its profiles go on as that. */
    private static final String FORMER_PVP = "pisanpvp_optimized_";

    public interface Listener {
        /** On the main thread. {@code changes} is zero when the profile is up to date. */
        void onChecked(String profileKey, int changes);
    }

    private PisanKusPackUpdates() {}

    /** The pack a profile was installed from, or null when it is not one of ours. */
    public static PisanKusPacks.Pack packOf(PisanKusProfileTarget profile) {
        if (profile == null || !profile.loadsMods() || profile.gameVersion == null) return null;
        String folder = profile.gameDir.getName();
        if (folder.equals(FORMER_PVP + profile.gameVersion)) return PisanKusPacks.PISAN_OPTIMIZED;
        for (PisanKusPacks.Pack pack : PisanKusPacks.ALL) {
            if (new File(pack.gameDirFor(profile.gameVersion)).getName().equals(folder)) return pack;
        }
        return null;
    }

    /**
     * Looks for updates in the background. Modrinth is asked every six hours and
     * after the launcher itself was updated; in between the last answer stands.
     */
    public static void check(PisanKusProfileTarget profile, AssetManager assets, Listener listener) {
        PisanKusPacks.Pack pack = packOf(profile);
        if (pack == null) return;
        PojavApplication.sExecutorService.execute(() -> {
            int changes;
            try {
                PisanKusPackRecord record = new PisanKusPackRecord(profile.gameDir);
                boolean fresh = record.checkedBy == BuildConfig.VERSION_CODE
                        && Math.abs(System.currentTimeMillis() - record.checkedAt) < INTERVAL;
                // An install under way is writing the very files this would compare.
                if (!fresh && ProgressKeeper.hasOngoingTasks()) return;
                changes = fresh ? record.pending : PisanKusPackInstaller.check(
                        pack.forVersion(profile.gameVersion), profile.gameDir, profile.gameVersion, assets);
            } catch (Exception e) {
                // No connection, most likely. It is asked again the next time.
                Log.w(TAG, "Could not check " + profile.profileName, e);
                return;
            }
            Tools.runOnUiThread(() -> listener.onChecked(profile.profileKey, changes));
        });
    }
}
