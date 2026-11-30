package net.kdt.pojavlaunch;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Offline accounts, as the desktop launcher makes them (`src/main/auth/offline.ts`). */
public final class PisanKusOffline {
    private PisanKusOffline() {}

    /**
     * The UUID vanilla gives an offline player: a version-3 UUID of
     * `OfflinePlayer:<name>`, which is exactly what `nameUUIDFromBytes` builds.
     */
    public static String uuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)).toString();
    }
}
