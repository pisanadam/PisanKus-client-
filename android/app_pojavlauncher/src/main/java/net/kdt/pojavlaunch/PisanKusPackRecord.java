package net.kdt.pojavlaunch;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a pack has put into a profile, kept beside the profile's files.
 *
 * It is what tells a mod the pack gained from one the player deleted, and an
 * old build of a mod from a file the player added: the first of each pair is
 * the pack's business, the second never is.
 */
public final class PisanKusPackRecord {
    private static final String FILE_NAME = ".pisankus-pack.json";

    static final class Entry {
        final String projectId;
        final String versionId;
        /** The name the pack's list has it under; empty for a library. */
        final String slug;
        /** Folder and file name inside the profile, without `.disabled`. */
        final String folder;
        final String file;

        Entry(String projectId, String versionId, String slug, String folder, String file) {
            this.projectId = projectId;
            this.versionId = versionId;
            this.slug = slug;
            this.folder = folder;
            this.file = file;
        }

        /** The file as it is on disk, switched off or not; null when the player deleted it. */
        File find(File gameDir) {
            File directory = new File(gameDir, folder);
            File active = new File(directory, file);
            if (active.isFile()) return active;
            File disabled = new File(directory, file + ".disabled");
            return disabled.isFile() ? disabled : null;
        }
    }

    private final File file;
    final Map<String, Entry> entries = new LinkedHashMap<>();
    /** False until a pack was installed by a launcher that keeps this record. */
    private boolean installed;
    /** What the last check found, and when. */
    public int pending;
    public long checkedAt;
    /** App version that did the check: another one can carry another list. */
    public int checkedBy;

    PisanKusPackRecord(File gameDir) {
        file = new File(gameDir, FILE_NAME);
        try {
            JSONObject document = new JSONObject(Tools.read(file));
            installed = document.optBoolean("installed");
            JSONArray stored = document.getJSONArray("entries");
            for (int i = 0; i < stored.length(); i++) {
                JSONObject value = stored.getJSONObject(i);
                // The names lead to files that get deleted, so they must not lead out of the profile.
                put(new Entry(value.getString("project"), value.getString("version"),
                        value.optString("slug"),
                        "resourcepacks".equals(value.getString("folder")) ? "resourcepacks" : "mods",
                        new File(value.getString("file")).getName()));
            }
            pending = document.optInt("pending");
            checkedAt = document.optLong("checkedAt");
            checkedBy = document.optInt("checkedBy");
        } catch (Exception missing) {
            // No record or a damaged one: what is there is recognised by its hash instead.
            entries.clear();
            installed = false;
        }
    }

    boolean known() {
        return installed;
    }

    void markInstalled() {
        installed = true;
    }

    void put(Entry entry) {
        entries.put(entry.projectId, entry);
    }

    void save() throws IOException {
        try {
            JSONArray stored = new JSONArray();
            for (Entry entry : entries.values()) {
                stored.put(new JSONObject().put("project", entry.projectId).put("version", entry.versionId)
                        .put("slug", entry.slug).put("folder", entry.folder).put("file", entry.file));
            }
            JSONObject document = new JSONObject().put("installed", installed).put("entries", stored).put("pending", pending)
                    .put("checkedAt", checkedAt).put("checkedBy", checkedBy);
            File temporary = new File(file.getParentFile(), FILE_NAME + ".tmp");
            Tools.write(temporary.getAbsolutePath(), document.toString());
            if (!temporary.renameTo(file)) throw new IOException(file.getAbsolutePath());
        } catch (JSONException impossible) {
            throw new IOException(impossible);
        }
    }

    /**
     * Finds out from Modrinth what the files are that the record does not have.
     *
     * Everything there, for a profile from an older launcher. For the others only
     * the pack's own mods that were renewed from the mod browser and so carry
     * another file name now; the rest is the player's.
     */
    void recognise(File gameDir) throws IOException {
        boolean astray = false;
        Set<File> recorded = new HashSet<>();
        for (Entry entry : entries.values()) {
            File present = entry.find(gameDir);
            if (present == null) astray = true;
            else recorded.add(present);
        }
        if (installed && !astray) return;
        Map<String, File> byHash = new LinkedHashMap<>();
        for (String folder : new String[]{"mods", "resourcepacks"}) {
            File[] files = new File(gameDir, folder).listFiles();
            if (files == null) continue;
            for (File found : files) {
                if (found.isFile() && !recorded.contains(found) && found.getName().matches("(?i).*\\.(jar|zip)(\\.disabled)?")) byHash.put(sha1(found), found);
            }
        }
        if (byHash.isEmpty()) return;
        JSONObject versions = PisanKusModrinth.versionsByHash(new ArrayList<>(byHash.keySet()));
        for (Map.Entry<String, File> found : byHash.entrySet()) {
            JSONObject version = versions.optJSONObject(found.getKey());
            if (version == null) continue;
            Entry before = entries.get(version.optString("project_id"));
            if (installed && (before == null || before.find(gameDir) != null)) continue;
            put(new Entry(version.optString("project_id"), version.optString("id"), before == null ? "" : before.slug,
                    found.getValue().getParentFile().getName(),
                    found.getValue().getName().replaceAll("(?i)\\.disabled$", "")));
        }
    }

    List<Entry> all() {
        return Collections.unmodifiableList(new ArrayList<>(entries.values()));
    }

    private static String sha1(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = in.read(buffer)) != -1) digest.update(buffer, 0, count);
            StringBuilder text = new StringBuilder();
            for (byte part : digest.digest()) text.append(Character.forDigit((part >> 4) & 15, 16)).append(Character.forDigit(part & 15, 16));
            return text.toString();
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IOException(impossible);
        }
    }
}
