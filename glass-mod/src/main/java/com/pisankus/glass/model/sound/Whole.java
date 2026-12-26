package com.pisankus.glass.model.sound;

import com.pisankus.glass.lib.jaad.mp4.MP4InputStream;

import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;

/** A file for the MP4 decoder. Its own way of reading one waits for ever behind the end of a file that was cut off. */
final class Whole extends MP4InputStream {
    private final RandomAccessFile file;
    private final long length;
    /** No file needs this many steps, unless its parts lead in a circle. */
    private long steps = 20_000_000;

    Whole(RandomAccessFile file) throws IOException {
        this.file = file;
        length = file.length();
    }

    private void step() throws IOException {
        if (--steps < 0) throw new IOException("Leads in a circle");
    }

    @Override
    public int read() throws IOException {
        step();
        int read = file.read();
        if (read < 0) throw new EOFException("Cut off");
        return read;
    }

    @Override
    public int read(byte[] into, int from, int count) throws IOException {
        step();
        if (count == 0) return 0;
        int read = file.read(into, from, count);
        if (read < 0) throw new EOFException("Cut off");
        return read;
    }

    @Override
    public long skip(long count) throws IOException {
        step();
        seek(file.getFilePointer() + count);
        return count;
    }

    @Override
    public int available() throws IOException {
        return (int) Math.min(Integer.MAX_VALUE, length - file.getFilePointer());
    }

    @Override
    public long getOffset() throws IOException {
        return file.getFilePointer();
    }

    @Override
    public void seek(long to) throws IOException {
        if (to < 0 || to > length) throw new EOFException("Cut off");
        file.seek(to);
    }

    @Override
    public boolean seekSupported() {
        return true;
    }

    @Override
    public boolean hasLeft() throws IOException {
        return file.getFilePointer() < length;
    }

    @Override
    public void close() throws IOException {
        file.close();
    }
}
