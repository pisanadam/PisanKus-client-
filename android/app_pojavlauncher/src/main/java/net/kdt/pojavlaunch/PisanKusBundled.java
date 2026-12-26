package net.kdt.pojavlaunch;

import android.content.res.AssetManager;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The mods this launcher ships itself, rather than fetching from Modrinth.
 *
 * They are the same jars the desktop launcher carries, built from `glass-mod/`
 * and packed out of `resources/mods` at build time. A jar is named
 * {@code <id>-<version>+mc<minecraft>.jar}, one per Minecraft version.
 *
 * Kept in step with the desktop launcher's `src/main/content/bundledFiles.ts`.
 */
public class PisanKusBundled {
    private static final String TAG = "PisanKusBundled";
    private static final String ASSETS = "pisankus_mods";
    private static final String DISABLED = ".disabled";

    /** The mod menu: PisanClient. */
    public static final String GLASS = "pisankus-glass";

    /** The mod it took the place of, and the version that did. With both, a zoom acts twice. */
    private static final String REPLACED = "axolotlclient-";
    private static final int[] REPLACED_SINCE = {1, 2};

    /**
     * Puts the shipped jar into a mods folder. Returns its file name, or null
     * when there is no build for that Minecraft version.
     */
    public static String install(AssetManager assets, File modsDir, String id, String gameVersion) throws IOException {
        String name = find(assets, id, gameVersion);
        if (name == null) return null;
        place(assets, modsDir, id, name, true);
        return name;
    }

    /**
     * Before a launch: brings a copy already in the folder up to the one shipped
     * now.
     *
     * Nothing on Modrinth would ever offer an update for these, so an update of
     * the launcher is how they get one. A jar the player removed stays removed,
     * and one they switched off is renewed but stays off.
     */
    public static void refresh(AssetManager assets, File gameDir) {
        File modsDir = new File(gameDir, "mods");
        List<String> present = copiesOf(modsDir, GLASS);
        if (present.isEmpty()) return;
        String current = present.get(0);
        for (String name : present) {
            if (!name.endsWith(DISABLED)) current = name;
        }
        try {
            // The folder belongs to one Minecraft version, and the jar in it says which.
            String name = find(assets, GLASS, gameVersionOf(current));
            if (name == null) return;
            boolean same = present.size() == 1 && enabledName(current).equals(name)
                    && Arrays.equals(read(new FileInputStream(new File(modsDir, current))), read(assets.open(ASSETS + "/" + name)));
            if (same) return;
            place(assets, modsDir, GLASS, name, !current.endsWith(DISABLED));
            if (!current.endsWith(DISABLED) && isBefore(current, REPLACED_SINCE)) retireReplaced(modsDir);
            Log.i(TAG, "Renewed " + current + " to " + name);
        } catch (IOException e) {
            // The old copy is still there and still works.
            Log.w(TAG, "Could not renew " + current, e);
        }
    }

    /**
     * Only that once, and off rather than away: a player who switches it on
     * again has decided that for themselves.
     */
    private static void retireReplaced(File modsDir) {
        String[] names = modsDir.list();
        if (names == null) return;
        for (String name : names) {
            if (!name.toLowerCase(Locale.ROOT).startsWith(REPLACED) || !name.endsWith(".jar")) continue;
            if (!new File(modsDir, name).renameTo(new File(modsDir, name + DISABLED))) Log.w(TAG, "Could not switch off " + name);
        }
    }

    private static boolean isBefore(String name, int[] since) {
        String[] version = name.substring(GLASS.length() + 1).split("\\+")[0].split("\\.");
        for (int i = 0; i < since.length; i++) {
            int part = i < version.length && version[i].matches("\\d{1,6}") ? Integer.parseInt(version[i]) : 0;
            if (part != since[i]) return part < since[i];
        }
        return false;
    }

    /** Whether a mods folder has a copy, switched off or not. */
    public static boolean present(File modsDir, String id) {
        return !copiesOf(modsDir, id).isEmpty();
    }

    /** Whether the launcher carries a build for that version. */
    public static boolean has(AssetManager assets, String id, String gameVersion) {
        try {
            return find(assets, id, gameVersion) != null;
        } catch (IOException e) {
            return false;
        }
    }

    private static String find(AssetManager assets, String id, String gameVersion) throws IOException {
        String[] names = assets.list(ASSETS);
        if (names == null) return null;
        for (String name : names) {
            if (name.startsWith(id + "-") && name.endsWith("+mc" + gameVersion + ".jar")) return name;
        }
        return null;
    }

    /**
     * Two builds of the same mod is a game that does not start, so the older
     * ones go — but only once the new one is in place.
     */
    private static void place(AssetManager assets, File modsDir, String id, String name, boolean enabled) throws IOException {
        if (!modsDir.exists() && !modsDir.mkdirs()) {
            throw new IOException(PisanKusText.get(R.string.pisan_pack_mods_dir_failed, modsDir));
        }
        String target = enabled ? name : name + DISABLED;
        File temporary = new File(modsDir, name + ".pisankus-download");
        try (FileOutputStream out = new FileOutputStream(temporary)) {
            out.write(read(assets.open(ASSETS + "/" + name)));
            out.getFD().sync();
        }
        if (!temporary.renameTo(new File(modsDir, target))) {
            temporary.delete();
            throw new IOException(PisanKusText.get(R.string.pisan_modrinth_replace_failed));
        }
        for (String old : copiesOf(modsDir, id)) {
            if (!old.equals(target)) new File(modsDir, old).delete();
        }
    }

    /** Every copy in a mods folder, switched off or not. */
    private static List<String> copiesOf(File modsDir, String id) {
        List<String> copies = new ArrayList<>();
        String[] names = modsDir.list();
        if (names == null) return copies;
        for (String name : names) {
            if (name.startsWith(id + "-") && enabledName(name).matches(".*\\+mc[0-9.]+\\.jar")) copies.add(name);
        }
        return copies;
    }

    private static String enabledName(String name) {
        return name.endsWith(DISABLED) ? name.substring(0, name.length() - DISABLED.length()) : name;
    }

    private static String gameVersionOf(String name) {
        String jar = enabledName(name);
        return jar.substring(jar.lastIndexOf("+mc") + 3, jar.length() - ".jar".length());
    }

    private static byte[] read(InputStream stream) throws IOException {
        try (InputStream in = stream) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toByteArray();
        }
    }
}
