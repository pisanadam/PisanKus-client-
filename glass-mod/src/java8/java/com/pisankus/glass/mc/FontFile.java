package com.pisankus.glass.mc;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads the shapes of letters out of a TrueType file and fills them in. Java has this built in, but it leans on the fonts
 * of the system for it, which a phone and many a Linux do not have.
 */
final class FontFile {
    private final ByteBuffer data;
    private final Map<String, Integer> tables = new HashMap<>();
    private final int unitsPerEm;
    private final boolean longOffsets;
    private final int advances;
    private final int characters;

    static FontFile load(String name) throws IOException {
        try (InputStream file = FontFile.class.getResourceAsStream(name)) {
            if (file == null) throw new IOException(name + " is not in the jar");
            return new FontFile(ByteBuffer.wrap(file.readAllBytes()));
        }
    }

    private FontFile(ByteBuffer data) throws IOException {
        this.data = data;
        for (int i = 0; i < u16(4); i++) {
            int at = 12 + i * 16;
            tables.put("" + (char) data.get(at) + (char) data.get(at + 1) + (char) data.get(at + 2) + (char) data.get(at + 3), data.getInt(at + 8));
        }
        unitsPerEm = u16(table("head") + 18);
        longOffsets = u16(table("head") + 50) == 1;
        advances = u16(table("hhea") + 34);
        int cmap = table("cmap");
        int found = -1;
        for (int i = 0; i < u16(cmap + 2); i++) {
            int at = cmap + data.getInt(cmap + 4 + i * 8 + 4);
            if (u16(at) == 4) found = at;
        }
        if (found < 0) throw new IOException("No list of characters this can read");
        characters = found;
    }

    private int table(String name) throws IOException {
        Integer at = tables.get(name);
        if (at == null) throw new IOException("The font has no " + name);
        return at;
    }

    private int u16(int at) {
        return data.getShort(at) & 0xFFFF;
    }

    /** Which drawing belongs to a character, 0 for none. */
    int glyph(int character) {
        if (character > 0xFFFF) return 0;
        int twice = u16(characters + 6);
        int ends = characters + 14;
        for (int i = 0; i < twice; i += 2) {
            if (u16(ends + i) < character) continue;
            int start = u16(ends + twice + 2 + i);
            if (start > character) return 0;
            int delta = u16(ends + twice * 2 + 2 + i);
            int rangeAt = ends + twice * 3 + 2 + i;
            int range = u16(rangeAt);
            if (range == 0) return character + delta & 0xFFFF;
            int glyph = u16(rangeAt + range + (character - start) * 2);
            return glyph == 0 ? 0 : glyph + delta & 0xFFFF;
        }
        return 0;
    }

    /** How far the next letter is away, for a font of this size. */
    float advance(int glyph, float size) {
        return u16(tables.get("hmtx") + Math.min(glyph, advances - 1) * 4) * size / unitsPerEm;
    }

    /** Adds the outline of a drawing to a picture, its origin at x and its baseline at y. */
    void draw(int glyph, float size, float x, float y, Picture picture) {
        float scale = size / unitsPerEm;
        outline(glyph, scale, 0, 0, scale, x, y, picture, 0);
    }

    private void outline(int glyph, float xx, float xy, float yx, float yy, float x, float y, Picture picture, int depth) {
        int loca = tables.get("loca");
        int from = longOffsets ? data.getInt(loca + glyph * 4) : u16(loca + glyph * 2) * 2;
        int to = longOffsets ? data.getInt(loca + glyph * 4 + 4) : u16(loca + glyph * 2 + 2) * 2;
        if (from == to || depth > 5) return;
        int at = tables.get("glyf") + from;
        int contours = data.getShort(at);
        at += 10;
        if (contours < 0) {
            parts(at, xx, xy, yx, yy, x, y, picture, depth);
            return;
        }
        int[] ends = new int[contours];
        for (int i = 0; i < contours; i++, at += 2) ends[i] = u16(at);
        int points = contours == 0 ? 0 : ends[contours - 1] + 1;
        at += 2 + u16(at);
        int[] flags = new int[points];
        for (int i = 0; i < points; i++) {
            flags[i] = data.get(at++) & 255;
            if ((flags[i] & 8) == 0) continue;
            for (int again = data.get(at++) & 255; again > 0; again--, i++) flags[i + 1] = flags[i];
        }
        int[] px = new int[points];
        int[] py = new int[points];
        at = numbers(at, flags, px, 2, 16);
        numbers(at, flags, py, 4, 32);

        int first = 0;
        for (int end : ends) {
            int count = end - first + 1;
            if (count > 1) contour(first, count, flags, px, py, xx, xy, yx, yy, x, y, picture);
            first = end + 1;
        }
    }

    private int numbers(int at, int[] flags, int[] target, int small, int same) {
        int value = 0;
        for (int i = 0; i < target.length; i++) {
            if ((flags[i] & small) != 0) {
                int step = data.get(at++) & 255;
                value += (flags[i] & same) != 0 ? step : -step;
            } else if ((flags[i] & same) == 0) {
                value += data.getShort(at);
                at += 2;
            }
            target[i] = value;
        }
        return at;
    }

    /** Points off the curve pull it towards them; between two of those lies one on it that is left out of the file. */
    private static void contour(int first, int count, int[] flags, int[] px, int[] py, float xx, float xy, float yx, float yy,
                                float x, float y, Picture picture) {
        float[] ax = new float[count];
        float[] ay = new float[count];
        for (int i = 0; i < count; i++) {
            ax[i] = x + px[first + i] * xx + py[first + i] * yx;
            ay[i] = y - px[first + i] * xy - py[first + i] * yy;
        }
        int start = 0;
        while (start < count && (flags[first + start] & 1) == 0) start++;
        boolean none = start == count;
        if (none) start = 0;
        float sx = none ? (ax[0] + ax[count - 1]) / 2 : ax[start];
        float sy = none ? (ay[0] + ay[count - 1]) / 2 : ay[start];
        float cx = sx;
        float cy = sy;
        for (int i = none ? 0 : 1; i <= (none ? count - 1 : count); i++) {
            int now = (start + i) % count;
            if ((flags[first + now] & 1) != 0) {
                picture.line(cx, cy, ax[now], ay[now]);
                cx = ax[now];
                cy = ay[now];
                continue;
            }
            int next = (now + 1) % count;
            boolean on = (flags[first + next] & 1) != 0;
            float ex = on ? ax[next] : (ax[now] + ax[next]) / 2;
            float ey = on ? ay[next] : (ay[now] + ay[next]) / 2;
            picture.curve(cx, cy, ax[now], ay[now], ex, ey);
            cx = ex;
            cy = ey;
            if (on) i++;
        }
        picture.line(cx, cy, sx, sy);
    }

    /** Letters with an accent are put together from others. */
    private void parts(int at, float xx, float xy, float yx, float yy, float x, float y, Picture picture, int depth) {
        int flags;
        do {
            flags = u16(at);
            int glyph = u16(at + 2);
            at += 4;
            float dx = 0;
            float dy = 0;
            boolean words = (flags & 1) != 0;
            if ((flags & 2) != 0) {
                dx = words ? data.getShort(at) : data.get(at);
                dy = words ? data.getShort(at + 2) : data.get(at + 1);
            }
            at += words ? 4 : 2;
            float a = 1;
            float b = 0;
            float c = 0;
            float d = 1;
            if ((flags & 8) != 0) {
                a = d = data.getShort(at) / 16384f;
                at += 2;
            } else if ((flags & 64) != 0) {
                a = data.getShort(at) / 16384f;
                d = data.getShort(at + 2) / 16384f;
                at += 4;
            } else if ((flags & 128) != 0) {
                a = data.getShort(at) / 16384f;
                b = data.getShort(at + 2) / 16384f;
                c = data.getShort(at + 4) / 16384f;
                d = data.getShort(at + 6) / 16384f;
                at += 8;
            }
            outline(glyph, a * xx + b * yx, a * xy + b * yy, c * xx + d * yx, c * xy + d * yy,
                    x + dx * xx + dy * yx, y - dx * xy - dy * yy, picture, depth + 1);
        } while ((flags & 32) != 0);
    }

    /**
     * How much of every pixel lies inside the outlines. Each edge notes by how much it changes that from its pixel on, and
     * adding those up along a row gives the answer.
     */
    static final class Picture {
        final int width;
        final int height;
        private final float[] change;

        Picture(int width, int height) {
            this.width = width;
            this.height = height;
            // Two more than are seen: an edge at the right border still notes something behind it.
            change = new float[(width + 2) * height];
        }

        void curve(float x0, float y0, float x1, float y1, float x2, float y2) {
            float bend = Math.abs(x0 - 2 * x1 + x2) + Math.abs(y0 - 2 * y1 + y2);
            int steps = Math.max(1, Math.min(24, (int) Math.ceil(Math.sqrt(bend * 4))));
            float px = x0;
            float py = y0;
            for (int i = 1; i <= steps; i++) {
                float t = i / (float) steps;
                float s = 1 - t;
                float x = s * s * x0 + 2 * s * t * x1 + t * t * x2;
                float y = s * s * y0 + 2 * s * t * y1 + t * t * y2;
                line(px, py, x, y);
                px = x;
                py = y;
            }
        }

        void line(float x0, float y0, float x1, float y1) {
            if (y0 == y1) return;
            float direction = 1;
            if (y0 > y1) {
                float x = x0;
                float y = y0;
                x0 = x1;
                y0 = y1;
                x1 = x;
                y1 = y;
                direction = -1;
            }
            float slope = (x1 - x0) / (y1 - y0);
            for (int row = Math.max(0, (int) Math.floor(y0)); row < height && row < y1; row++) {
                float top = Math.max(row, y0);
                float bottom = Math.min(row + 1, y1);
                if (bottom <= top) continue;
                float a = inside(x0 + (top - y0) * slope);
                float b = inside(x0 + (bottom - y0) * slope);
                edge(row * (width + 2), Math.min(a, b), Math.max(a, b), (bottom - top) * direction);
            }
        }

        private float inside(float x) {
            return Math.max(0, Math.min(width, x));
        }

        private void edge(int row, float left, float right, float amount) {
            int first = (int) left;
            int last = (int) right;
            if (first == last) {
                float middle = (left + right) / 2 - first;
                change[row + first] += amount * (1 - middle);
                change[row + first + 1] += amount * middle;
                return;
            }
            float each = amount / (right - left);
            for (int column = first; column <= last; column++) {
                float a = Math.max(left, column);
                float b = Math.min(right, column + 1);
                if (b <= a) continue;
                float part = (b - a) * each;
                float middle = (a + b) / 2 - column;
                change[row + column] += part * (1 - middle);
                change[row + column + 1] += part * middle;
            }
        }

        /** White, as clear as each pixel is outside the outlines. */
        int[] pixels() {
            int[] pixels = new int[width * height];
            for (int row = 0; row < height; row++) {
                float sum = 0;
                for (int column = 0; column < width; column++) {
                    sum += change[row * (width + 2) + column];
                    pixels[row * width + column] = Math.round(Math.min(1, Math.abs(sum)) * 255) << 24 | 0xFFFFFF;
                }
            }
            return pixels;
        }
    }
}
