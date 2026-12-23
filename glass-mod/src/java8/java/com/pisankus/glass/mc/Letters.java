package com.pisankus.glass.mc;

import com.pisankus.glass.ui.Canvas.Face;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The menu's text in versions whose own font is made of pictures. A line of text is drawn once, letters spaced as finely
 * as they should be, and is a texture from then on.
 */
final class Letters {
    /** Room around a line for what sticks out of its letters. */
    private static final int MARGIN = 2;

    private record Key(String text, Face face, int size) {
    }

    private static final class Line {
        final float width;
        int texture;
        int pixelsWide;
        int pixelsHigh;
        int ascent;

        Line(float width) {
            this.width = width;
        }
    }

    private static final Map<Face, FontFile> FONTS = new EnumMap<>(Face.class);
    private static final Map<Key, Line> LINES = new LinkedHashMap<>(512, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Line> eldest) {
            if (size() <= 700) return false;
            if (eldest.getValue().texture != 0) GL11.glDeleteTextures(eldest.getValue().texture);
            return true;
        }
    };

    static void load() throws IOException {
        for (Face face : Face.values()) {
            String name = switch (face) {
                case MEDIUM -> "inter_medium";
                case SEMIBOLD -> "inter_semibold";
                case ICON -> "lucide";
            };
            if (!FONTS.containsKey(face)) FONTS.put(face, FontFile.load("/assets/pisankus_glass/font/" + name + ".ttf"));
        }
    }

    private static Line line(String text, Face face, int size) {
        return LINES.computeIfAbsent(new Key(text, face, size), key -> {
            FontFile font = FONTS.get(face);
            return new Line((float) text.codePoints().mapToDouble(c -> font.advance(font.glyph(c), size)).sum());
        });
    }

    static float measure(String text, Face face, int size) {
        return line(text, face, size).width;
    }

    /** Between {@link Paint2D#begin} and {@link Paint2D#end}. */
    static void draw(String text, Face face, int size, int x, int baseline, int argb) {
        Line line = line(text, face, size);
        if (line.texture == 0) paint(line, text, FONTS.get(face), size);
        Paint2D.picture(line.texture, x - MARGIN, baseline - line.ascent, line.pixelsWide, line.pixelsHigh, 1, 1, argb);
    }

    private static void paint(Line line, String text, FontFile font, int size) {
        line.ascent = Math.round(size * 1.05f) + MARGIN;
        line.pixelsWide = (int) Math.ceil(line.width) + MARGIN * 2;
        line.pixelsHigh = line.ascent + Math.round(size * 0.35f) + MARGIN;
        FontFile.Picture picture = new FontFile.Picture(line.pixelsWide, line.pixelsHigh);
        float x = MARGIN;
        for (int character : text.codePoints().toArray()) {
            int glyph = font.glyph(character);
            font.draw(glyph, size, x, line.ascent, picture);
            x += font.advance(glyph, size);
        }
        line.texture = Paint2D.texture(picture.pixels(), picture.width, picture.height, GL11.GL_NEAREST);
    }

    private Letters() {
    }
}
