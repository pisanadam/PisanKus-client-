package com.pisankus.glass.mc;

import com.mojang.blaze3d.audio.SoundBuffer;
import com.pisankus.glass.model.OwnSounds;
import com.pisankus.glass.model.sound.Clip;
import com.pisankus.glass.model.sound.Tape;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
//? >=1.19
import net.minecraft.util.valueproviders.ConstantFloat;
//? end
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** The player's own recordings, dressed up as sounds of the game. */
public final class OwnSound {
    private static final String FOLDER = "own/";
    private static final Map<String, OwnSounds.Cut> CUTS = new ConcurrentHashMap<>();

    /** An event with nothing but this recording in it, which is written about like the one it stands in for. */
    public static WeighedSoundEvents events(OwnSounds.Cut cut, WeighedSoundEvents instead) {
        CUTS.put(cut.id(), cut);
        Identifier id = Identifier.fromNamespaceAndPath(GlassMod.ID, FOLDER + cut.id());
        WeighedSoundEvents events = new WeighedSoundEvents(id, null) {
            @Override
            public Component getSubtitle() {
                return instead == null ? null : instead.getSubtitle();
            }
        };
        //? >=1.21
        events.addSound(new Sound(id, ConstantFloat.of(1), ConstantFloat.of(1), 1, Sound.Type.FILE, false, false, 16));
        //? or >=1.19
        //~ events.addSound(new Sound(id.toString(), ConstantFloat.of(1), ConstantFloat.of(1), 1, Sound.Type.FILE, false, false, 16));
        //? else
        //~ events.addSound(new Sound(id.toString(), 1, 1, 1, Sound.Type.FILE, false, false, 16));
        //? end
        return events;
    }

    /** Whether the game asks for the file of such a sound. */
    public static boolean is(Identifier file) {
        return file.getNamespace().equals(GlassMod.ID) && file.getPath().startsWith("sounds/" + FOLDER);
    }

    public static CompletableFuture<SoundBuffer> buffer(Identifier file) {
        String id = file.getPath().substring(("sounds/" + FOLDER).length()).replace(".ogg", "");
        return CompletableFuture.supplyAsync(() -> {
            OwnSounds.Cut cut = CUTS.get(id);
            Clip clip = cut == null ? null : cut.clip();
            // A sound without anything in it is over at once; one that never comes would keep its place for ever.
            if (clip == null) clip = new Clip(new short[64], 44100);
            ByteBuffer bytes = ByteBuffer.allocateDirect(clip.samples().length * 2).order(ByteOrder.nativeOrder());
            bytes.asShortBuffer().put(clip.samples());
            return new SoundBuffer(bytes, new AudioFormat(clip.rate(), 16, 1, true, false));
        });
    }

    static void vorbis(Path file, Tape tape) throws IOException {
        byte[] read = Files.readAllBytes(file);
        ByteBuffer bytes = MemoryUtil.memAlloc(read.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            bytes.put(read);
            bytes.position(0);
            IntBuffer error = stack.mallocInt(1);
            long decoder = STBVorbis.stb_vorbis_open_memory(bytes, error, null);
            if (decoder == 0) throw new IOException("OGG of another kind than Vorbis, " + error.get(0));
            ShortBuffer part = MemoryUtil.memAllocShort(8192);
            try {
                int channels = 2;
                org.lwjgl.stb.STBVorbisInfo about = org.lwjgl.stb.STBVorbisInfo.malloc();
                int rate;
                try {
                    rate = STBVorbis.stb_vorbis_get_info(decoder, about).sample_rate();
                } finally {
                    about.free();
                }
                short[] values = new short[part.capacity()];
                while (!tape.full()) {
                    int count = STBVorbis.stb_vorbis_get_samples_short_interleaved(decoder, channels, part);
                    if (count <= 0) return;
                    for (int i = 0; i < count * channels; i++) values[i] = part.get(i);
                    tape.add(values, count * channels, channels, rate);
                }
            } finally {
                MemoryUtil.memFree(part);
                STBVorbis.stb_vorbis_close(decoder);
            }
        } finally {
            MemoryUtil.memFree(bytes);
        }
    }

    private OwnSound() {
    }
}
