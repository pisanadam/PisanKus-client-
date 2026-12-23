package com.pisankus.glass.mc;

import com.pisankus.glass.ui.Shapes;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ARBFramebufferObject;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Draws the glass up to 1.16.5, where OpenGL 2.1 is all a Mac or a phone gives the game. The shaders are the ones of the
 * newer versions, rewritten by port.gradle to draw one shape at a time.
 */
public final class GlassRenderer {
    private static final int WIDTH = 640;
    private static final int HEIGHT = 360;
    /** The same in all three ways OpenGL offers drawing into a texture, unlike the functions. */
    private static final int BOUND = GL30.GL_FRAMEBUFFER_BINDING;
    private static final String VERTEX = """
            #version 120
            varying vec2 texCoord;
            void main() {
                texCoord = gl_Vertex.xy * 0.5 + 0.5;
                gl_Position = vec4(gl_Vertex.xy, 0.0, 1.0);
            }
            """;

    private enum Frames { CORE, ARB, EXT }

    private static boolean tried;
    private static boolean works;
    private static Frames kind;
    private static Program shrink, across, down, glass;
    private static int frames;
    private static int scene, soft, swap;
    private static int sceneWidth, sceneHeight;
    private static ByteBuffer bytes;

    /** Whether the shaders compiled on this machine. */
    public static boolean ready() {
        if (tried) return works;
        tried = true;
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        try {
            Letters.load();
            kind = frames();
            shrink = new Program("shrink");
            across = new Program("blur_h");
            down = new Program("blur_v");
            glass = new Program("glass");
            works = true;
        } catch (Exception | LinkageError refused) {
            GlassMod.LOG.error("This computer does not take the glass, so the original menu stays", refused);
        } finally {
            GL20.glUseProgram(program);
        }
        return works;
    }

    private static Frames frames() throws IOException {
        String version = GL11.glGetString(GL11.GL_VERSION);
        if (version != null && version.matches("[3-9]\\..*")) return Frames.CORE;
        String known = " " + GL11.glGetString(GL11.GL_EXTENSIONS) + " ";
        if (known.contains(" GL_ARB_framebuffer_object ")) return Frames.ARB;
        if (known.contains(" GL_EXT_framebuffer_object ")) return Frames.EXT;
        throw new IOException("OpenGL " + version + " cannot draw into a texture");
    }

    private static final class Program {
        final int id = GL20.glCreateProgram();
        private final Map<String, Integer> places = new HashMap<>();

        Program(String name) throws IOException {
            String source;
            try (InputStream file = GlassRenderer.class.getResourceAsStream("/assets/" + GlassMod.ID + "/shaders/post/" + name + ".fsh")) {
                if (file == null) throw new IOException(name + " is not in the jar");
                source = new String(file.readAllBytes(), StandardCharsets.UTF_8);
            }
            int vertex = shader(GL20.GL_VERTEX_SHADER, VERTEX);
            int fragment = shader(GL20.GL_FRAGMENT_SHADER, source);
            GL20.glAttachShader(id, vertex);
            GL20.glAttachShader(id, fragment);
            GL20.glLinkProgram(id);
            GL20.glDeleteShader(vertex);
            GL20.glDeleteShader(fragment);
            if (GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == 0) throw new IOException(name + ": " + GL20.glGetProgramInfoLog(id, 4000));
            GL20.glUseProgram(id);
            for (String sampler : new String[]{"InSampler", "MainSampler", "SoftSampler"}) {
                int at = GL20.glGetUniformLocation(id, sampler);
                if (at >= 0) GL20.glUniform1i(at, sampler.equals("SoftSampler") ? 1 : 0);
            }
        }

        private int place(String name) {
            return places.computeIfAbsent(name, wanted -> GL20.glGetUniformLocation(id, wanted));
        }

        void set(String name, float x, float y) {
            // Left out by the compiler where the shader does not read it.
            int at = place(name);
            if (at >= 0) GL20.glUniform2f(at, x, y);
        }

        void set(String name, FloatBuffer values, int from) {
            int at = place(name);
            if (at >= 0) GL20.glUniform4f(at, values.get(from), values.get(from + 1), values.get(from + 2), values.get(from + 3));
        }
    }

    private static int shader(int kind, String source) throws IOException {
        int shader = GL20.glCreateShader(kind);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) throw new IOException(GL20.glGetShaderInfoLog(shader, 4000));
        return shader;
    }

    /** Draws the shapes over what is on screen now. The canvas holds back its text until this is done. */
    static void queue(Shapes shapes) {
        if (!ready()) throw new IllegalStateException("The glass shaders are gone");
        int width = Game.width();
        int height = Game.height();
        if (width <= 0 || height <= 0) return;

        int target = GL11.glGetInteger(BOUND);
        Paint2D.begin(width, height);
        try {
            GL11.glColor4f(1, 1, 1, 1);
            prepare(width, height);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, scene);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);

            ((java.nio.Buffer) bytes).clear();
            shapes.write(bytes, false);
            FloatBuffer values = bytes.asFloatBuffer();

            GL11.glDisable(GL11.GL_BLEND);
            GL11.glColorMask(true, true, true, true);
            GL11.glViewport(0, 0, WIDTH, HEIGHT);
            bind(frames);
            pass(shrink, scene, width, height, soft, values);
            pass(across, soft, WIDTH, HEIGHT, swap, values);
            pass(down, swap, WIDTH, HEIGHT, soft, values);

            bind(target);
            GL11.glColorMask(true, true, true, false);
            GL11.glViewport(0, 0, width, height);
            GL11.glEnable(GL11.GL_BLEND);
            GL20.glUseProgram(0);
            Paint2D.rect(0, 0, width, height, Math.round(values.get(14) * 255) << 24);

            GL20.glUseProgram(glass.id);
            glass.set("OutSize", width, height);
            glass.set("Clip", values, 4);
            glass.set("Pointer", values, 8);
            glass.set("Look", values, 12);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, scene);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, soft);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_SRC_ALPHA);
            for (int i = 0; i < shapes.count(); i++) shape(values, 20 + i * 16, width, height);
        } finally {
            bind(target);
            Paint2D.end();
        }
    }

    private static void shape(FloatBuffer values, int at, int width, int height) {
        float x = values.get(at);
        float y = values.get(at + 1);
        float unit = values.get(10);
        int kind = Math.round(values.get(at + 5));
        // As far as the shadows in glass.fsh reach.
        float margin = kind == Shapes.GLASS ? 46 * unit * values.get(at + 13) + 2 : kind == Shapes.KNOB ? 7 * unit : 2;
        for (int i = 0; i < 4; i++) glass.set("Shapes[" + i + "]", values, at + i * 4);
        quad(2 * (x - margin) / width - 1, 1 - 2 * (y + values.get(at + 3) + margin) / height,
                2 * (x + values.get(at + 2) + margin) / width - 1, 1 - 2 * (y - margin) / height);
    }

    private static void pass(Program program, int from, int width, int height, int to, FloatBuffer values) {
        attach(to);
        GL20.glUseProgram(program.id);
        program.set("OutSize", WIDTH, HEIGHT);
        program.set("InSize", width, height);
        program.set("Screen", values, 0);
        program.set("Look", values, 12);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, from);
        quad(-1, -1, 1, 1);
    }

    private static void quad(float x0, float y0, float x1, float y1) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x0, y0);
        GL11.glVertex2f(x1, y0);
        GL11.glVertex2f(x1, y1);
        GL11.glVertex2f(x0, y1);
        GL11.glEnd();
    }

    private static void prepare(int width, int height) {
        if (frames == 0) {
            frames = switch (kind) {
                case CORE -> GL30.glGenFramebuffers();
                case ARB -> ARBFramebufferObject.glGenFramebuffers();
                case EXT -> EXTFramebufferObject.glGenFramebuffersEXT();
            };
            bytes = BufferUtils.createByteBuffer(Shapes.BYTES);
            soft = Paint2D.texture(WIDTH, HEIGHT, GL11.GL_LINEAR);
            swap = Paint2D.texture(WIDTH, HEIGHT, GL11.GL_LINEAR);
        }
        if (scene != 0 && sceneWidth == width && sceneHeight == height) return;
        if (scene != 0) GL11.glDeleteTextures(scene);
        scene = Paint2D.texture(width, height, GL11.GL_LINEAR);
        sceneWidth = width;
        sceneHeight = height;
    }

    private static void bind(int framebuffer) {
        switch (kind) {
            case CORE -> GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
            case ARB -> ARBFramebufferObject.glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
            case EXT -> EXTFramebufferObject.glBindFramebufferEXT(GL30.GL_FRAMEBUFFER, framebuffer);
        }
    }

    private static void attach(int texture) {
        switch (kind) {
            case CORE -> GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
            case ARB -> ARBFramebufferObject.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
            case EXT -> EXTFramebufferObject.glFramebufferTexture2DEXT(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, 0);
        }
    }

    private GlassRenderer() {
    }
}
