package com.pisankus.glass.ui;

import java.nio.ByteBuffer;

/**
 * Everything the glass shader draws in one frame. Laid out exactly like the {@code GlassFrame} uniform block in
 * {@code glass.fsh}: five header entries, then four entries per shape, sixteen bytes each.
 */
public final class Shapes {
    public static final int MAX = 128;
    public static final int BYTES = (5 + MAX * 4) * 16;

    public static final int GLASS = 0;
    public static final int CARD = 1;
    public static final int FILL = 2;
    public static final int KNOB = 3;
    public static final int WELL = 4;
    public static final int SHADES = 5;
    public static final int HUES = 6;
    public static final int OPACITIES = 7;
    public static final int SWATCH = 8;

    private final float[] header = new float[20];
    private final float[] data = new float[MAX * 16];
    private int count;

    public void begin(int width, int height, float seconds) {
        count = 0;
        entry(0, width, height, seconds, 0);
        entry(1, 0, 0, width, height);
        entry(2, -9999, -9999, 1, 0);
        entry(3, 0, 1, 0, 0);
        entry(4, 1, 1, 1, 0);
    }

    public void clip(float x0, float y0, float x1, float y1) {
        entry(1, x0, y0, x1, y1);
    }

    public void pointer(float x, float y, float unit, float fade) {
        entry(2, x, y, unit, fade);
    }

    public void look(float blur, float refraction, float dim) {
        entry(3, blur, refraction, dim, 0);
    }

    public void accent(int rgb) {
        entry(4, red(rgb), green(rgb), blue(rgb), 1);
    }

    /** A shape past the last slot is dropped: a missing highlight is better than a missing menu. */
    public void add(int kind, float x, float y, float w, float h, float radius, int argb, float opacity,
                    float a, float b, float hover, boolean clipped) {
        if (count >= MAX || opacity <= 0.002f || w <= 0 || h <= 0) return;
        int at = count++ * 16;
        put(at, x, y, w, h);
        put(at + 4, radius, kind, hover, clipped ? 1 : 0);
        put(at + 8, red(argb), green(argb), blue(argb), (argb >>> 24) / 255f);
        put(at + 12, opacity, a, b, 0);
        header[3] = count;
    }

    public int count() {
        return count;
    }

    public void write(ByteBuffer target, boolean topDown) {
        header[15] = topDown ? 1 : 0;
        for (float value : header) target.putFloat(value);
        for (int i = 0; i < count * 16; i++) target.putFloat(data[i]);
        // The rest of the block is never read, but the upload always covers all of it.
        while (target.hasRemaining()) target.putFloat(0);
        target.flip();
    }

    private void entry(int index, float a, float b, float c, float d) {
        header[index * 4] = a;
        header[index * 4 + 1] = b;
        header[index * 4 + 2] = c;
        header[index * 4 + 3] = d;
    }

    private void put(int at, float a, float b, float c, float d) {
        data[at] = a;
        data[at + 1] = b;
        data[at + 2] = c;
        data[at + 3] = d;
    }

    private static float red(int rgb) {
        return (rgb >> 16 & 255) / 255f;
    }

    private static float green(int rgb) {
        return (rgb >> 8 & 255) / 255f;
    }

    private static float blue(int rgb) {
        return (rgb & 255) / 255f;
    }
}
