package com.pisankus.glass.model.sound;

import com.pisankus.glass.lib.jl.decoder.Bitstream;
import com.pisankus.glass.lib.jl.decoder.Header;
import com.pisankus.glass.lib.jl.decoder.SampleBuffer;
import com.pisankus.glass.lib.jaad.aac.Decoder;
import com.pisankus.glass.lib.jaad.adts.ADTSDemultiplexer;
import com.pisankus.glass.lib.jaad.mp4.MP4Container;
import com.pisankus.glass.lib.jaad.mp4.api.AudioTrack;
import com.pisankus.glass.lib.jaad.mp4.api.Track;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Opens a player's own file. What kind it is, is read from its first bytes: names are wrong often enough. */
public final class Recordings {
    /** The game brings its own decoder for OGG, a different one in every age. */
    public interface Vorbis {
        void read(Path file, Tape tape) throws IOException;
    }

    public static Vorbis vorbis = (file, tape) -> {
        throw new IOException("Nothing here reads OGG");
    };

    /** Throws if it is no recording, or one of a kind that is not known. */
    public static Clip read(Path file) throws IOException {
        byte[] head = new byte[12];
        try (InputStream in = Files.newInputStream(file)) {
            int read = 0;
            for (int more; read < head.length && (more = in.read(head, read, head.length - read)) > 0; ) read += more;
        }
        Tape tape = new Tape();
        try {
            if (says(head, 0, "RIFF") && says(head, 8, "WAVE")) wav(file, tape);
            else if (says(head, 0, "OggS")) vorbis.read(file, tape);
            else if (says(head, 4, "ftyp") || says(head, 4, "moov") || says(head, 4, "mdat") || says(head, 4, "wide") || says(head, 4, "free")) mp4(file, tape);
            else if ((head[0] & 0xFF) == 0xFF && (head[1] & 0xF6) == 0xF0) aac(file, tape);
            else if (says(head, 0, "ID3") || (head[0] & 0xFF) == 0xFF && (head[1] & 0xE0) == 0xE0 || named(file, ".mp3")) mp3(file, tape);
            else throw new IOException("Not a recording this can open");
        } catch (Exception | LinkageError broken) {
            // The decoders answer a damaged file with anything from a missing index to a null. What came before is good.
            Clip heard = tape.clip();
            if (heard != null && heard.seconds() > 0.2f) return heard;
            if (broken instanceof IOException known) throw known;
            throw new IOException("Damaged or of an unknown kind: " + broken, broken);
        }
        Clip clip = tape.clip();
        if (clip == null) throw new IOException("There is nothing to hear in it");
        return clip;
    }

    private static boolean says(byte[] head, int at, String word) {
        return new String(head, at, word.length(), StandardCharsets.ISO_8859_1).equals(word);
    }

    private static boolean named(Path file, String end) {
        return file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(end);
    }

    private static void mp3(Path file, Tape tape) throws Exception {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(file), 1 << 16)) {
            Bitstream stream = new Bitstream(in);
            com.pisankus.glass.lib.jl.decoder.Decoder decoder = new com.pisankus.glass.lib.jl.decoder.Decoder();
            int broken = 0;
            while (!tape.full()) {
                Header header = stream.readFrame();
                if (header == null) return;
                try {
                    SampleBuffer out = (SampleBuffer) decoder.decodeFrame(header, stream);
                    tape.add(out.getBuffer(), out.getBufferLength(), out.getChannelCount(), out.getSampleFrequency());
                } catch (com.pisankus.glass.lib.jl.decoder.DecoderException | ArrayIndexOutOfBoundsException frame) {
                    // Files cut out of longer ones start with frames that lean on what is not there any more.
                    if (++broken > 50) throw frame;
                }
                stream.closeFrame();
            }
        }
    }

    private static void mp4(Path file, Tape tape) throws Exception {
        try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
            for (Track track : new MP4Container(new Whole(in)).getMovie().getTracks()) {
                if (!(track instanceof AudioTrack) || track.getDecoderSpecificInfo() == null) continue;
                Decoder decoder = Decoder.create(track.getDecoderSpecificInfo().getData());
                while (track.hasMoreFrames() && !tape.full()) frame(decoder, track.readNextFrame().getData(), tape);
                return;
            }
        }
        throw new IOException("There is no sound in this video that can be opened");
    }

    private static void aac(Path file, Tape tape) throws Exception {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(file), 1 << 16)) {
            ADTSDemultiplexer frames = new ADTSDemultiplexer(in);
            Decoder decoder = Decoder.create(frames.getDecoderInfo());
            while (!tape.full()) {
                byte[] frame;
                try {
                    frame = frames.readNextFrame();
                } catch (java.io.EOFException end) {
                    return;
                }
                if (frame == null) return;
                frame(decoder, frame, tape);
            }
        }
    }

    private static void frame(Decoder decoder, byte[] frame, Tape tape) {
        decoder.decodeFrame(frame, (channels, length, rate) -> {
            tape.start(rate);
            for (int i = 0; i < length; i++) {
                float sum = 0;
                for (float[] channel : channels) sum += channel[i];
                tape.put(Math.round(sum / channels.size()));
            }
        });
    }

    private static void wav(Path file, Tape tape) throws IOException {
        try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
            int kind = 0;
            int channels = 0;
            int rate = 0;
            int bits = 0;
            byte[] name = new byte[8];
            for (long at = 12; at + 8 <= in.length(); ) {
                in.seek(at);
                in.readFully(name);
                long size = ByteBuffer.wrap(name).order(ByteOrder.LITTLE_ENDIAN).getInt(4) & 0xFFFFFFFFL;
                if (says(name, 0, "fmt ")) {
                    byte[] format = new byte[(int) Math.min(size, 40)];
                    in.readFully(format);
                    ByteBuffer read = ByteBuffer.wrap(format).order(ByteOrder.LITTLE_ENDIAN);
                    kind = read.getShort(0) & 0xFFFF;
                    channels = read.getShort(2);
                    rate = read.getInt(4);
                    bits = read.getShort(14);
                    // The long form says what it really is in its last part.
                    if (kind == 0xFFFE && format.length >= 26) kind = read.getShort(24) & 0xFFFF;
                } else if (says(name, 0, "data")) {
                    int bytes = bits / 8;
                    if (channels < 1 || bytes < 1 || bytes > 4 || rate < 1 || kind != 1 && !(kind == 3 && bytes == 4)) {
                        throw new IOException("WAV of kind " + kind + " with " + bits + " bits");
                    }
                    int step = channels * bytes;
                    long length = Math.min(Math.min(size, in.length() - at - 8), (Tape.LONGEST + 5L) * rate * step);
                    byte[] data = new byte[(int) (length / step * step)];
                    in.readFully(data);
                    values(ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN), bytes, kind == 3, channels, rate, tape);
                    return;
                }
                at += 8 + size + (size & 1);
            }
        }
        throw new IOException("There is no sound in this file");
    }

    private static void values(ByteBuffer data, int bytes, boolean real, int channels, int rate, Tape tape) {
        tape.start(rate);
        while (data.hasRemaining()) {
            float sum = 0;
            for (int channel = 0; channel < channels; channel++) {
                if (real) sum += data.getFloat() * 32767;
                else if (bytes == 1) sum += ((data.get() & 0xFF) - 128) << 8;
                else {
                    // Only the two highest bytes are heard.
                    data.position(data.position() + bytes - 2);
                    sum += data.getShort();
                }
            }
            tape.put(Math.round(sum / channels));
        }
    }

    private Recordings() {
    }
}
