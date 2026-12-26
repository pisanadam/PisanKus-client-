package com.pisankus.glass.mc;

import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.OwnSounds;
import net.minecraft.client.Minecraft;
//? >=26.3
import com.mojang.blaze3d.Blaze3D;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
//? or >=1.21.11
//~ import net.minecraft.util.Util;
//~ import org.lwjgl.util.tinyfd.TinyFileDialogs;
//? else
//~ import net.minecraft.Util;
//~ import org.lwjgl.util.tinyfd.TinyFileDialogs;
//? end
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.nio.file.Paths;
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
        try {
            show(path -> {
                open = false;
                then.accept(path);
            });
        } catch (Throwable missing) {
            open = false;
            GlassMod.LOG.warn("There is no window for picking a file here: {}", missing.toString());
            folder(OwnSounds.folder());
        }
    }

    //? >=26.3
    private static void show(Consumer<Path> then) {
        SDL_DialogFileFilter.Buffer filter = SDL_DialogFileFilter.calloc(1);
        ByteBuffer name = MemoryUtil.memUTF8(Lang.get("pisankus.glass.sound.file"));
        ByteBuffer kinds = MemoryUtil.memUTF8(String.join(";", OwnSounds.KINDS));
        filter.get(0).name(name).pattern(kinds);
        // Has to stay until the window is closed.
        SDL_DialogFileCallback[] callback = new SDL_DialogFileCallback[1];
        callback[0] = SDL_DialogFileCallback.create((data, files, chosen) -> {
            long first = files == 0 ? 0 : MemoryUtil.memGetAddress(files);
            String path = first == 0 ? null : MemoryUtil.memUTF8(first);
            if (files == 0) GlassMod.LOG.warn("The window for picking a file did not open: {}", org.lwjgl.sdl.SDLError.SDL_GetError());
            Minecraft.getInstance().execute(() -> {
                callback[0].free();
                MemoryUtil.memFree(name);
                MemoryUtil.memFree(kinds);
                filter.free();
                if (files == 0) folder(OwnSounds.folder());
            });
            then.accept(path == null ? null : Paths.get(path));
        });
        SDLDialog.SDL_ShowOpenFileDialog(callback[0], 0, Minecraft.getInstance().getWindow().handle(), filter, (ByteBuffer) null, false);
    }
    //? else
    //~ private static void show(Consumer<Path> then) {
    //~     // It waits until the player is done. The game goes on meanwhile.
    //~     Thread thread = new Thread(() -> {
    //~         String path = null;
    //~         try (MemoryStack stack = MemoryStack.stackPush()) {
    //~             PointerBuffer kinds = stack.mallocPointer(OwnSounds.KINDS.size());
    //~             for (String kind : OwnSounds.KINDS) kinds.put(stack.UTF8("*." + kind));
    //~             kinds.flip();
    //~             path = TinyFileDialogs.tinyfd_openFileDialog(plain(Lang.get("pisankus.glass.sound.file")), null, kinds, "MP3, MP4, WAV, OGG", false);
    //~         } catch (Throwable missing) {
    //~             GlassMod.LOG.warn("There is no window for picking a file here: {}", missing.toString());
    //~             Minecraft.getInstance().execute(() -> folder(OwnSounds.folder()));
    //~         }
    //~         then.accept(path == null ? null : Paths.get(path));
    //~     }, "PisanClient file window");
    //~     thread.setDaemon(true);
    //~     thread.start();
    //~ }
    //~
    //~ /** It hands the title to a command line, and turns down quotation marks. */
    //~ private static String plain(String title) {
    //~     return title.replace("'", "").replace("\"", "");
    //~ }
    //? end

    static void folder(Path folder) {
        //? >=26.3
        Blaze3D.openPath(folder);
        //? else
        //~ Util.getPlatform().openFile(folder.toFile());
        //? end
    }

    private FileWindow() {
    }
}
