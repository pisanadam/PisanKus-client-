package com.pisankus.glass.model.sound;

import java.util.Arrays;

/** Collects what a decoder gives out, mixes its channels into one, and stops where nobody would listen any longer. */
public final class Tape {
    /** In seconds. Behind it a recording is cut off. */
    public static final int LONGEST = 60;
    /** Anything quieter at the start is the silence that MP3 and AAC put in front of every recording. */
    private static final int SILENCE = 120;

    private short[] samples = new short[1 << 15];
    private int count;
    private int rate;

    /** Whether there is enough. */
    public boolean full() {
        return rate > 0 && count >= (long) LONGEST * rate;
    }

    /** {@code length} values, the channels taking turns. */
    public void add(short[] values, int length, int channels, int rate) {
        start(rate);
        for (int i = 0; i + channels <= length; i += channels) {
            int sum = 0;
            for (int channel = 0; channel < channels; channel++) sum += values[i + channel];
            put(sum / channels);
        }
    }

    void start(int rate) {
        // Nothing real changes its rate in the middle.
        if (this.rate == 0) this.rate = rate;
    }

    void put(int sample) {
        if (count == samples.length) samples = Arrays.copyOf(samples, count * 2);
        samples[count++] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sample));
    }

    /** Null if there is nothing to hear. */
    public Clip clip() {
        int from = 0;
        while (from < count && Math.abs(samples[from]) < SILENCE) from++;
        if (rate < 1000 || from == count) return null;
        int to = Math.min(count, from + LONGEST * rate);
        return new Clip(Arrays.copyOfRange(samples, from, to), rate);
    }
}
