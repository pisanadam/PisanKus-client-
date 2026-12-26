package com.pisankus.glass.mc;

import com.pisankus.glass.ui.Canvas;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * The canvas up to 1.16.5, where the menu brings everything it draws with. The menu only knows its shapes once it has gone
 * through all of its text, so the text is kept back and drawn after the glass.
 */
final class GameCanvas implements Canvas {
    private static int logo;
    private static int logoSize;

    private final List<Runnable> waiting = new ArrayList<>();

    /** The newer versions hand over what to draw with; here it is always the window. */
    GameCanvas on(Object ignored) {
        return this;
    }

    /** Nothing to announce: the glass is drawn over what is there. */
    void glassHere() {
    }

    void above() {
    }

    /** Where the pointer is, in window pixels. */
    float pointerX() {
        return Game.pointerX();
    }

    float pointerY() {
        return Game.pointerY();
    }

    void begin() {
        waiting.clear();
    }

    void end() {
        if (waiting.isEmpty()) return;
        Paint2D.begin(width(), height());
        try {
            for (Runnable step : waiting) step.run();
        } finally {
            waiting.clear();
            Paint2D.end();
        }
    }

    @Override
    public int width() {
        return Game.width();
    }

    @Override
    public int height() {
        return Game.height();
    }

    /** Whether the fonts have every letter; they cover Latin, Greek and Cyrillic. */
    private static boolean covered(String text) {
        return text.codePoints().allMatch(c -> c < 0x180 || c == 0x259 || c >= 0x218 && c < 0x21C || c >= 0x384 && c < 0x3CF
                || c >= 0x400 && c < 0x460 || c >= 0x1EA0 && c < 0x1EFA || c == 0x2013 || c == 0x2014 || c == 0x2018 || c == 0x2019
                || c == 0x201C || c == 0x201D || c == 0x2022 || c == 0x2026 || c == 0x20AC || c == 0x20BA);
    }

    /** How large the game's own font is drawn to go with a size of ours. */
    private static float plain(int size) {
        return Math.max(1, Math.round(size / 9f * 2) / 2f);
    }

    @Override
    public float measure(String text, Face face, int size) {
        if (text.isEmpty()) return 0;
        return face == Face.ICON || covered(text) ? Letters.measure(text, face, size) : Game.measure(text) * plain(size);
    }

    @Override
    public void text(String text, Face face, int size, float x, float baseline, int argb) {
        if (argb >>> 24 < 4 || text.isEmpty()) return;
        int left = Math.round(x);
        int down = Math.round(baseline);
        if (face == Face.ICON || covered(text)) {
            waiting.add(() -> Letters.draw(text, face, size, left, down, argb));
            return;
        }
        waiting.add(() -> {
            // The game draws this one, so for a moment it gets its own state back.
            Paint2D.end();
            float scale = plain(size);
            Game.text(text, left, down - 7 * scale, scale, argb);
            Paint2D.begin(width(), height());
        });
    }

    @Override
    public void rect(float x0, float y0, float x1, float y1, int argb) {
        waiting.add(() -> Paint2D.rect(Math.round(x0), Math.round(y0), Math.round(x1), Math.round(y1), argb));
    }

    @Override
    public void logo(float x, float y, float size, float opacity) {
        int wanted = Math.round(size);
        waiting.add(() -> {
            if (logoSize != wanted) {
                if (logo != 0) GL11.glDeleteTextures(logo);
                logo = Paint2D.texture(logo(wanted), wanted, wanted, GL11.GL_NEAREST);
                logoSize = wanted;
            }
            Paint2D.picture(logo, Math.round(x), Math.round(y), wanted, wanted, 1, 1, Math.round(opacity * 255) << 24 | 0xFFFFFF);
        });
    }

    /** The logo in the size it is shown in. Left to the graphics card, a picture this much larger would lose every other line. */
    private static int[] logo(int size) {
        BufferedImage image;
        try (InputStream file = GameCanvas.class.getResourceAsStream("/assets/pisankus_glass/textures/gui/logo.png")) {
            if (file == null) throw new IOException("The logo is not in the jar");
            image = ImageIO.read(file);
        } catch (IOException missing) {
            throw new IllegalStateException(missing);
        }
        int[] pixels = new int[size * size];
        int fine = 4;
        for (int i = 0; i < pixels.length; i++) {
            float alpha = 0, red = 0, green = 0, blue = 0;
            for (int j = 0; j < fine * fine; j++) {
                float x = (i % size + (j % fine + 0.5f) / fine) / size * image.getWidth();
                float y = (i / size + (j / fine + 0.5f) / fine) / size * image.getHeight();
                int pixel = image.getRGB((int) x, (int) y);
                float part = pixel >>> 24;
                alpha += part;
                red += part * (pixel >> 16 & 255);
                green += part * (pixel >> 8 & 255);
                blue += part * (pixel & 255);
            }
            if (alpha == 0) continue;
            pixels[i] = Math.round(alpha / (fine * fine)) << 24 | Math.round(red / alpha) << 16 | Math.round(green / alpha) << 8 | Math.round(blue / alpha);
        }
        return pixels;
    }

    @Override
    public void clip(float x0, float y0, float x1, float y1) {
        waiting.add(() -> {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(Math.round(x0), height() - Math.round(y1), Math.max(0, Math.round(x1) - Math.round(x0)),
                    Math.max(0, Math.round(y1) - Math.round(y0)));
        });
    }

    @Override
    public void unclip() {
        waiting.add(() -> GL11.glDisable(GL11.GL_SCISSOR_TEST));
    }
}
