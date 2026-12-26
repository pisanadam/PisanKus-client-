package com.pisankus.glass.model.sound;

/** A recording taken apart: one channel of 16 bits, which is what the game needs to place a sound somewhere in the world. */
public record Clip(short[] samples, int rate) {
    public float seconds() {
        return samples.length / (float) rate;
    }

    /** A part of it, {@code length} seconds long or up to the end for 0. Its end fades, so that it does not click. */
    public Clip part(double start, double length) {
        int from = (int) Math.min(samples.length, Math.max(0, start) * rate);
        int count = samples.length - from;
        if (length > 0) count = (int) Math.min(count, length * rate);
        // The game wants something to play, even if it starts behind the end.
        short[] part = new short[Math.max(1, count)];
        System.arraycopy(samples, from, part, 0, count);
        int fade = Math.min(count, rate / 60);
        for (int i = 0; i < fade; i++) part[count - 1 - i] = (short) (part[count - 1 - i] * i / fade);
        return new Clip(part, rate);
    }
}
