package net.kdt.pojavlaunch;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Brings a recording the player picked into the folder PisanClient plays from.
 *
 * The mod waits for a file it has not seen there, so a name that is taken gets
 * a number, and the file only gets its name once it is whole.
 */
final class PisanKusSounds {
    /** Kept in step with the mod's `model/OwnSounds.java`. */
    private static final String FOLDER = "pisankus-sounds";
    private static final List<String> KINDS = Arrays.asList("mp3", "mp4", "m4a", "aac", "wav", "ogg", "m4v", "mov");
    private static final long BIGGEST = 200L << 20;

    static void add(Context context, Uri sound, File gameDir) throws IOException {
        File folder = new File(gameDir, FOLDER);
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("No folder " + folder);
        File temporary = new File(folder, "picked-" + System.nanoTime() + ".part");
        try {
            try (InputStream in = context.getContentResolver().openInputStream(sound); FileOutputStream out = new FileOutputStream(temporary)) {
                if (in == null) throw new IOException("Nothing to read in " + sound);
                byte[] buffer = new byte[64 * 1024];
                long all = 0;
                int count;
                while ((count = in.read(buffer)) != -1) {
                    if ((all += count) > BIGGEST) throw new IOException("Too big");
                    out.write(buffer, 0, count);
                }
            }
            if (!temporary.renameTo(freeName(folder, nameOf(context, sound)))) throw new IOException("Could not name it");
        } finally {
            temporary.delete();
        }
    }

    private static File freeName(File folder, String name) {
        int dot = name.lastIndexOf('.');
        File free = new File(folder, name);
        for (int i = 2; free.exists(); i++) free = new File(folder, name.substring(0, dot) + " " + i + name.substring(dot));
        return free;
    }

    /** Another app says what the file is called, so nothing of it may lead out of the folder. */
    private static String nameOf(Context context, Uri sound) {
        String name = null;
        try (Cursor cursor = context.getContentResolver().query(sound, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
        }
        name = name == null ? "" : name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        // The mod looks at what is in the file; the ending only has to be one it lists.
        int dot = name.lastIndexOf('.');
        String kind = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        String plain = KINDS.contains(kind) ? name.substring(0, dot) : name;
        if (plain.length() > 80) plain = plain.substring(0, 80);
        if (plain.isEmpty()) plain = "sound";
        return plain + "." + (KINDS.contains(kind) ? kind : "mp3");
    }

    private PisanKusSounds() {
    }
}
