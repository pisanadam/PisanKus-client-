package net.kdt.pojavlaunch;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Every skin the launcher put on an account, newest first — the desktop
 * launcher's skin history (`recordSkinHistory` in `src/main/skins.ts`).
 *
 * Each entry is the texture downloaded from Mojang right after the change, so
 * a skin applied from a link or reset to the default is kept exactly as the
 * game shows it, even after the account has moved on.
 */
public final class PisanKusSkinHistory {
    private PisanKusSkinHistory() {}

    private static final String INDEX = "history.json";
    /** Enough to scroll back through months of changes without growing forever. */
    private static final int LIMIT = 60;

    public static final String SOURCE_FILE = "file";
    public static final String SOURCE_LIBRARY = "library";
    public static final String SOURCE_EDITOR = "editor";
    public static final String SOURCE_HISTORY = "history";
    public static final String SOURCE_RESET = "reset";

    public static final class Entry {
        public final String id;
        public final String accountName;
        public final String variant;
        public final String source;
        public final long appliedAt;

        Entry(String id, String accountName, String variant, String source, long appliedAt) {
            this.id = id;
            this.accountName = accountName;
            this.variant = variant;
            this.source = source;
            this.appliedAt = appliedAt;
        }
    }

    private static File dir(Context context) {
        return new File(context.getFilesDir(), "skin-history");
    }

    private static File file(Context context, String id) {
        return new File(dir(context), id + ".png");
    }

    public static List<Entry> list(Context context) {
        List<Entry> entries = new ArrayList<>();
        File index = new File(dir(context), INDEX);
        if (!index.exists()) return entries;
        try {
            JSONArray array = new JSONArray(Tools.read(index));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;
                String id = item.optString("id");
                if (!file(context, id).exists()) continue;
                entries.add(new Entry(id, item.optString("accountName"),
                        item.optString("variant", PisanKusSkins.CLASSIC),
                        item.optString("source", SOURCE_FILE), item.optLong("appliedAt")));
            }
        } catch (Exception ignored) {
            // A damaged index starts the history over; it is a convenience.
        }
        return entries;
    }

    /**
     * Records the skin now on the account. Runs on a worker thread; a history
     * that cannot be written must not turn a skin change that worked into an
     * error, so failures are swallowed.
     */
    public static void record(Context context, String accessToken, String accountName, String source) {
        try {
            PisanKusSkins.SkinInfo info = PisanKusSkins.current(accessToken);
            if (info.skinUrl == null) return;
            byte[] png = PisanKusSkins.download(info.skinUrl);
            File dir = dir(context);
            if (!dir.exists() && !dir.mkdirs()) return;

            Entry entry = new Entry(UUID.randomUUID().toString(), accountName, info.variant, source,
                    System.currentTimeMillis());
            try (FileOutputStream out = new FileOutputStream(file(context, entry.id))) {
                out.write(png);
            }
            List<Entry> entries = list(context);
            entries.add(0, entry);
            while (entries.size() > LIMIT) {
                Entry dropped = entries.remove(entries.size() - 1);
                //noinspection ResultOfMethodCallIgnored
                file(context, dropped.id).delete();
            }
            write(context, entries);
        } catch (Exception ignored) {
            // See above.
        }
    }

    public static byte[] bytes(Context context, Entry entry) throws IOException {
        File file = file(context, entry.id);
        byte[] data = new byte[(int) file.length()];
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            in.readFully(data);
        }
        return data;
    }

    public static void remove(Context context, Entry entry) {
        //noinspection ResultOfMethodCallIgnored
        file(context, entry.id).delete();
        List<Entry> entries = list(context);
        entries.removeIf(candidate -> candidate.id.equals(entry.id));
        write(context, entries);
    }

    /** Forgets every recorded skin and deletes the copies. */
    public static void clear(Context context) {
        File[] files = dir(context).listFiles();
        if (files != null) {
            //noinspection ResultOfMethodCallIgnored
            for (File f : files) f.delete();
        }
    }

    private static void write(Context context, List<Entry> entries) {
        JSONArray array = new JSONArray();
        try {
            for (Entry entry : entries) {
                JSONObject item = new JSONObject();
                item.put("id", entry.id);
                item.put("accountName", entry.accountName);
                item.put("variant", entry.variant);
                item.put("source", entry.source);
                item.put("appliedAt", entry.appliedAt);
                array.put(item);
            }
            Tools.write(new File(dir(context), INDEX).getAbsolutePath(), array.toString());
        } catch (Exception ignored) {
            // A convenience, as above.
        }
    }
}
