package com.pisankus.glass.mc;

import com.pisankus.glass.model.OwnSounds;
import com.pisankus.glass.model.sound.Clip;
import com.pisankus.glass.model.sound.Tape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.util.ResourceLocation;
//? >=1.12
import net.minecraft.client.audio.Sound;
import net.minecraft.client.audio.SoundEventAccessor;
//? else
//~ import net.minecraft.client.audio.ISoundEventAccessor;
//~ import net.minecraft.client.audio.SoundEventAccessorComposite;
//~ import net.minecraft.client.audio.SoundPoolEntry;
//~ import net.minecraft.client.audio.SoundRegistry;
//~ import net.minecraftforge.fml.relauncher.ReflectionHelper;
//? end
import paulscode.sound.ICodec;
import paulscode.sound.SoundBuffer;
import paulscode.sound.SoundSystemConfig;
import paulscode.sound.codecs.CodecJOrbis;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The player's own recordings, dressed up as sounds of the game. Its sound system picks a decoder by the end of a file's
 * name, so these have an end of their own, and a decoder that already has what they stand for.
 */
public final class OwnSound {
    private static final String KIND = "pisansound";
    private static final Map<String, OwnSounds.Cut> CUTS = new ConcurrentHashMap<>();

    static void install() {
        try {
            SoundSystemConfig.setCodec(KIND, Ready.class);
        } catch (Exception | LinkageError missing) {
            GlassMod.LOG.error("Sounds of one's own will not play", missing);
        }
    }

    private static ResourceLocation file(OwnSounds.Cut cut) {
        CUTS.put(cut.id(), cut);
        return new ResourceLocation(GlassMod.ID, "own/" + cut.id() + "." + KIND);
    }

    //? >=1.12
    static Sound sound(OwnSounds.Cut cut) {
        ResourceLocation file = file(cut);
        return new Sound(file.toString(), 1, 1, 1, Sound.Type.FILE, false) {
            @Override
            public ResourceLocation getSoundAsOggLocation() {
                return file;
            }
        };
    }
    //? else
    //~ /** The game only plays what is on its list, which is made anew whenever a resource pack is switched. */
    //~ static ResourceLocation listed(OwnSounds.Cut cut, ResourceLocation instead) {
    //~     ResourceLocation file = file(cut);
    //~     SoundHandler handler = Minecraft.getMinecraft().getSoundHandler();
    //~     if (handler.getSound(file) != null) return file;
    //~     SoundEventAccessorComposite original = handler.getSound(instead);
    //~     if (original == null) return null;
    //~     SoundEventAccessorComposite own = new SoundEventAccessorComposite(file, 1, 1, original.getSoundCategory());
    //~     own.addSoundToEventPool(new ISoundEventAccessor<SoundPoolEntry>() {
    //~         @Override
    //~         public int getWeight() {
    //~             return 1;
    //~         }
    //~
    //~         @Override
    //~         public SoundPoolEntry cloneEntry() {
    //~             return new SoundPoolEntry(file, 1, 1, false);
    //~         }
    //~     });
    //~     SoundRegistry list = ReflectionHelper.getPrivateValue(SoundHandler.class, handler, "sndRegistry", "field_147697_e");
    //~     list.registerSound(own);
    //~     return file;
    //~ }
    //? end

    static void vorbis(Path file, Tape tape) throws IOException {
        CodecJOrbis codec = new CodecJOrbis();
        try {
            if (!codec.initialize(file.toUri().toURL())) throw new IOException("OGG of another kind than Vorbis");
            while (!tape.full() && !codec.endOfStream()) {
                SoundBuffer part = codec.read();
                if (part == null || part.audioData == null) return;
                short[] values = new short[part.audioData.length / 2];
                java.nio.ByteBuffer.wrap(part.audioData).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(values);
                tape.add(values, values.length, part.audioFormat.getChannels(), (int) part.audioFormat.getSampleRate());
            }
        } finally {
            codec.cleanup();
        }
    }

    /** Made by the sound system, one for every file it opens. */
    public static final class Ready implements ICodec {
        private Clip clip;
        private boolean done;

        @Override
        public void reverseByteOrder(boolean reverse) {
        }

        @Override
        public boolean initialize(URL url) {
            String name = url.getPath();
            int start = name.lastIndexOf('/') + 1;
            int end = name.lastIndexOf('.');
            OwnSounds.Cut cut = end < start ? null : CUTS.get(name.substring(start, end));
            clip = cut == null ? null : cut.clip();
            if (clip == null) clip = new Clip(new short[64], 44100);
            return true;
        }

        @Override
        public boolean initialized() {
            return clip != null;
        }

        @Override
        public SoundBuffer read() {
            return readAll();
        }

        @Override
        public SoundBuffer readAll() {
            if (clip == null || done) return null;
            done = true;
            byte[] bytes = new byte[clip.samples().length * 2];
            java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.nativeOrder()).asShortBuffer().put(clip.samples());
            return new SoundBuffer(bytes, getAudioFormat());
        }

        @Override
        public boolean endOfStream() {
            return done;
        }

        @Override
        public void cleanup() {
            clip = null;
        }

        @Override
        public AudioFormat getAudioFormat() {
            return clip == null ? null : new AudioFormat(clip.rate(), 16, 1, true, false);
        }
    }

    private OwnSound() {
    }
}
