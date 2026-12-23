package com.pisankus.glass.mc;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;

import java.nio.ByteBuffer;

/**
 * Drawing in window pixels with nothing but OpenGL 2.1. Between {@link #begin} and {@link #end} the game's own state is
 * put aside: it remembers what it set and does not set it again, so all of it has to be back afterwards.
 */
final class Paint2D {
    private static int program;
    private static int unit;
    private static boolean open;

    static void begin(int width, int height) {
        if (open) throw new IllegalStateException("Already drawing");
        open = true;
        program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL20.glUseProgram(0);
        // The game lights its blocks through these, which would tint the text as well.
        for (int other = 2; other > 0; other--) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + other);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
        }
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glDisable(GL11.GL_COLOR_LOGIC_OP);
        GL11.glDepthMask(false);
        GL11.glColorMask(true, true, true, false);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
        GL11.glViewport(0, 0, width, height);
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(0, width, height, 0, -1, 1);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        plain();
    }

    static void end() {
        if (!open) return;
        open = false;
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_TEXTURE);
        GL11.glPopMatrix();
        GL11.glPopAttrib();
        GL13.glActiveTexture(unit);
        GL20.glUseProgram(program);
    }

    /** The usual way of laying something half clear over what is there. */
    static void plain() {
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    static void colour(int argb) {
        GL11.glColor4f((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
    }

    static void rect(float x0, float y0, float x1, float y1, int argb) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        colour(argb);
        corners(x0, y0, x1, y1, 1, 1);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    static void picture(int texture, float x, float y, float width, float height, float u, float v, int argb) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        colour(argb);
        corners(x, y, x + width, y + height, u, v);
    }

    private static void corners(float x0, float y0, float x1, float y1, float u, float v) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0);
        GL11.glVertex2f(x0, y0);
        GL11.glTexCoord2f(0, v);
        GL11.glVertex2f(x0, y1);
        GL11.glTexCoord2f(u, v);
        GL11.glVertex2f(x1, y1);
        GL11.glTexCoord2f(u, 0);
        GL11.glVertex2f(x1, y0);
        GL11.glEnd();
    }

    /** A texture without a picture yet. */
    static int texture(int width, int height, int filter) {
        return texture(width, height, filter, null);
    }

    /** From colours the way Java writes them, alpha first. */
    static int texture(int[] pixels, int width, int height, int filter) {
        ByteBuffer bytes = BufferUtils.createByteBuffer(pixels.length * 4);
        for (int pixel : pixels) {
            bytes.put((byte) (pixel >> 16)).put((byte) (pixel >> 8)).put((byte) pixel).put((byte) (pixel >>> 24));
        }
        // As a plain buffer: Java 8 does not know this method on the byte buffer itself.
        ((java.nio.Buffer) bytes).flip();
        return texture(width, height, filter, bytes);
    }

    private static int texture(int width, int height, int filter, ByteBuffer bytes) {
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        // The game leaves these as its last upload needed them.
        int[] names = {GL11.GL_UNPACK_ROW_LENGTH, GL11.GL_UNPACK_SKIP_ROWS, GL11.GL_UNPACK_SKIP_PIXELS, GL11.GL_UNPACK_ALIGNMENT};
        int[] before = new int[names.length];
        for (int i = 0; i < names.length; i++) {
            before[i] = GL11.glGetInteger(names[i]);
            GL11.glPixelStorei(names[i], i == 3 ? 4 : 0);
        }
        int buffer = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
        if (buffer != 0) GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, bytes);
        if (buffer != 0) GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, buffer);
        for (int i = 0; i < names.length; i++) GL11.glPixelStorei(names[i], before[i]);
        return texture;
    }

    private Paint2D() {
    }
}
