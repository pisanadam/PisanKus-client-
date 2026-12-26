package com.pisankus.glass.mc;

import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.OwnSounds;
import net.minecraft.client.Minecraft;

import java.awt.Desktop;
import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.nio.file.Path;
import java.util.function.Consumer;

/** The system's own window for picking a file. On a phone the launcher opens it, and the file simply turns up. */
final class FileWindow {
    private static boolean open;

    static void open(Consumer<Path> then) {
        if (GlassMod.TOUCH) {
            OwnSounds.await(then);
            Phone.tell(Phone.PICK_SOUND);
            return;
        }
        // A second window would only hide behind the first.
        if (open) return;
        open = true;
        apart(() -> {
            File[] chosen = {};
            try {
                FileDialog window = new FileDialog((Frame) null, Lang.get("pisankus.glass.sound.file"), FileDialog.LOAD);
                window.setAlwaysOnTop(true);
                // Windows takes this for the kinds to show, the others go by the filter.
                if (System.getProperty("os.name", "").startsWith("Windows")) window.setFile("*." + String.join(";*.", OwnSounds.KINDS));
                window.setFilenameFilter((folder, name) -> OwnSounds.KINDS.stream().anyMatch(kind -> name.toLowerCase(java.util.Locale.ROOT).endsWith("." + kind)));
                window.setVisible(true);
                chosen = window.getFiles();
                window.dispose();
            } catch (Throwable missing) {
                GlassMod.LOG.warn("There is no window for picking a file here: {}", missing.toString());
                show(OwnSounds.folder());
            }
            open = false;
            then.accept(chosen.length == 0 ? null : chosen[0].toPath());
        });
    }

    static void folder(Path folder) {
        apart(() -> show(folder));
    }

    private static void show(Path folder) {
        try {
            Desktop.getDesktop().open(folder.toFile());
        } catch (Throwable missing) {
            GlassMod.LOG.warn("The folder cannot be shown here: {}", missing.toString());
        }
    }

    /** These wait until the player is done. The game goes on meanwhile. */
    private static void apart(Runnable work) {
        Thread thread = new Thread(work, "PisanClient file window");
        thread.setDaemon(true);
        thread.start();
    }

    private FileWindow() {
    }
}
