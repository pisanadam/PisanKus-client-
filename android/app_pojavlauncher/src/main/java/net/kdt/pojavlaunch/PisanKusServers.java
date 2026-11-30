package net.kdt.pojavlaunch;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The servers PisanKus suggests, and the profile's `servers.dat` they go into.
 *
 * The same list as the desktop launcher's `src/shared/recommendedServers.ts`,
 * and the same rule: a suggestion only, written when the player presses add,
 * matched by address so a server already on the list is not added twice.
 *
 * `servers.dat` is uncompressed NBT. The file is read and written back as a
 * whole tree rather than rebuilt, because Minecraft keeps each server's cached
 * icon and resource-pack choice next to its name and address — rebuilding the
 * file would throw those away.
 */
public final class PisanKusServers {
    private PisanKusServers() {}

    public static final class Server {
        public final String name;
        public final String address;

        Server(String name, String address) {
            this.name = name;
            this.address = address;
        }
    }

    public static final Server[] RECOMMENDED = {
            new Server("PisanKus SF League", "pisan-sf-league.exaroton.me"),
            new Server("PisanKus PvP", "pisanpvp.exaroton.me")
    };

    /** Case and surrounding space ignored, as on the desktop launcher. */
    public static boolean sameAddress(String one, String other) {
        return one.trim().toLowerCase(Locale.ROOT).equals(other.trim().toLowerCase(Locale.ROOT));
    }

    /** The addresses already on a profile's list. */
    public static List<String> addresses(File gameDir) throws IOException {
        List<String> addresses = new ArrayList<>();
        for (Object item : servers(load(gameDir))) {
            if (item instanceof Compound) {
                Object ip = ((Compound) item).values.get("ip");
                if (ip instanceof String) addresses.add((String) ip);
            }
        }
        return addresses;
    }

    /** Appends a server unless the list already holds its address. */
    public static boolean add(File gameDir, Server server) throws IOException {
        Compound root = load(gameDir);
        List<Object> list = servers(root);
        for (Object item : list) {
            if (item instanceof Compound) {
                Object ip = ((Compound) item).values.get("ip");
                if (ip instanceof String && sameAddress((String) ip, server.address)) return false;
            }
        }
        Compound entry = new Compound();
        entry.put("name", TAG_STRING, server.name);
        entry.put("ip", TAG_STRING, server.address);
        list.add(entry);

        if (!gameDir.exists() && !gameDir.mkdirs()) throw new IOException("mkdirs " + gameDir);
        File target = new File(gameDir, "servers.dat");
        File temp = new File(gameDir, "servers.dat.tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write(write(root));
        }
        if (!temp.renameTo(target)) {
            //noinspection ResultOfMethodCallIgnored
            target.delete();
            if (!temp.renameTo(target)) throw new IOException("rename " + temp);
        }
        return true;
    }

    private static Compound load(File gameDir) throws IOException {
        File file = new File(gameDir, "servers.dat");
        if (!file.exists() || file.length() == 0) return emptyRoot();
        byte[] raw = new byte[(int) file.length()];
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            in.readFully(raw);
        }
        // Unreadable rather than missing: refusing beats silently replacing a
        // list the player spent time building.
        Compound root = read(raw);
        if (!(root.values.get("servers") instanceof TagList)) root.put("servers", TAG_LIST, new TagList(TAG_COMPOUND));
        return root;
    }

    private static Compound emptyRoot() {
        Compound root = new Compound();
        root.put("servers", TAG_LIST, new TagList(TAG_COMPOUND));
        return root;
    }

    private static List<Object> servers(Compound root) {
        Object list = root.values.get("servers");
        return list instanceof TagList ? ((TagList) list).items : new ArrayList<>();
    }

    // ------------------------------------------------------------------ NBT

    private static final byte TAG_END = 0, TAG_BYTE = 1, TAG_SHORT = 2, TAG_INT = 3, TAG_LONG = 4, TAG_FLOAT = 5,
            TAG_DOUBLE = 6, TAG_BYTE_ARRAY = 7, TAG_STRING = 8, TAG_LIST = 9, TAG_COMPOUND = 10,
            TAG_INT_ARRAY = 11, TAG_LONG_ARRAY = 12;

    static final class Compound {
        final Map<String, Object> values = new LinkedHashMap<>();
        final Map<String, Byte> types = new LinkedHashMap<>();

        void put(String key, byte type, Object value) {
            values.put(key, value);
            types.put(key, type);
        }
    }

    static final class TagList {
        byte itemType;
        final List<Object> items = new ArrayList<>();

        TagList(byte itemType) {
            this.itemType = itemType;
        }
    }

    static Compound read(byte[] raw) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw));
        if (in.readByte() != TAG_COMPOUND) throw new IOException("servers.dat");
        in.readUTF();
        return (Compound) readPayload(in, TAG_COMPOUND);
    }

    static byte[] write(Compound root) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeByte(TAG_COMPOUND);
        out.writeUTF("");
        writePayload(out, TAG_COMPOUND, root);
        out.flush();
        return bytes.toByteArray();
    }

    private static Object readPayload(DataInputStream in, byte type) throws IOException {
        switch (type) {
            case TAG_BYTE: return in.readByte();
            case TAG_SHORT: return in.readShort();
            case TAG_INT: return in.readInt();
            case TAG_LONG: return in.readLong();
            case TAG_FLOAT: return in.readFloat();
            case TAG_DOUBLE: return in.readDouble();
            case TAG_BYTE_ARRAY: {
                byte[] value = new byte[in.readInt()];
                in.readFully(value);
                return value;
            }
            case TAG_STRING: return in.readUTF();
            case TAG_LIST: {
                TagList list = new TagList(in.readByte());
                int length = in.readInt();
                for (int i = 0; i < length; i++) list.items.add(readPayload(in, list.itemType));
                return list;
            }
            case TAG_COMPOUND: {
                Compound compound = new Compound();
                while (true) {
                    byte child = in.readByte();
                    if (child == TAG_END) break;
                    String name = in.readUTF();
                    compound.put(name, child, readPayload(in, child));
                }
                return compound;
            }
            case TAG_INT_ARRAY: {
                int[] value = new int[in.readInt()];
                for (int i = 0; i < value.length; i++) value[i] = in.readInt();
                return value;
            }
            case TAG_LONG_ARRAY: {
                long[] value = new long[in.readInt()];
                for (int i = 0; i < value.length; i++) value[i] = in.readLong();
                return value;
            }
            default: throw new IOException("NBT tag " + type);
        }
    }

    private static void writePayload(DataOutputStream out, byte type, Object value) throws IOException {
        switch (type) {
            case TAG_BYTE: out.writeByte((Byte) value); break;
            case TAG_SHORT: out.writeShort((Short) value); break;
            case TAG_INT: out.writeInt((Integer) value); break;
            case TAG_LONG: out.writeLong((Long) value); break;
            case TAG_FLOAT: out.writeFloat((Float) value); break;
            case TAG_DOUBLE: out.writeDouble((Double) value); break;
            case TAG_BYTE_ARRAY: {
                byte[] array = (byte[]) value;
                out.writeInt(array.length);
                out.write(array);
                break;
            }
            case TAG_STRING: out.writeUTF((String) value); break;
            case TAG_LIST: {
                TagList list = (TagList) value;
                // An empty list may be stored as a list of TAG_End; adding to it
                // needs a real item type.
                byte itemType = list.items.isEmpty() ? list.itemType
                        : list.itemType == TAG_END ? TAG_COMPOUND : list.itemType;
                out.writeByte(itemType);
                out.writeInt(list.items.size());
                for (Object item : list.items) writePayload(out, itemType, item);
                break;
            }
            case TAG_COMPOUND: {
                Compound compound = (Compound) value;
                for (Map.Entry<String, Object> entry : compound.values.entrySet()) {
                    byte child = compound.types.get(entry.getKey());
                    out.writeByte(child);
                    out.writeUTF(entry.getKey());
                    writePayload(out, child, entry.getValue());
                }
                out.writeByte(TAG_END);
                break;
            }
            case TAG_INT_ARRAY: {
                int[] array = (int[]) value;
                out.writeInt(array.length);
                for (int item : array) out.writeInt(item);
                break;
            }
            case TAG_LONG_ARRAY: {
                long[] array = (long[]) value;
                out.writeInt(array.length);
                for (long item : array) out.writeLong(item);
                break;
            }
            default: throw new IOException("NBT tag " + type);
        }
    }
}
