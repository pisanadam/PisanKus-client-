package com.pisankus.glass.mc;

import com.pisankus.glass.ui.Shapes;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Draws the glass before 1.21.6, where the game cannot hand a shader the block the shapes are in. The shaders are the
 * same files; only the way they are run is this mod's own. Everything touched is put back, because the game remembers
 * what it set and does not set it again.
 */
public final class GlassRenderer {
    private static final int WIDTH = 640;
    private static final int HEIGHT = 360;
    /** Far from the first few, which other mods use. */
    private static final int BLOCK = 11;
    private static final int[] SWITCHES = {GL11.GL_BLEND, GL11.GL_DEPTH_TEST, GL11.GL_CULL_FACE, GL11.GL_SCISSOR_TEST, GL11.GL_STENCIL_TEST};
    private static final String VERTEX = """
            #version 150
            out vec2 texCoord;
            void main() {
                texCoord = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
                gl_Position = vec4(texCoord * 2.0 - 1.0, 0.0, 1.0);
            }
            """;

    private static boolean tried;
    private static boolean works;
    private static int shrink, across, down, glass;
    private static int frames, corners, block;
    private static int scene, soft, swap;
    private static int sceneWidth, sceneHeight;
    private static ByteBuffer bytes;

    /** Whether the shaders compiled on this machine. */
    public static boolean ready() {
        if (tried) return works;
        tried = true;
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        try {
            shrink = program("shrink");
            across = program("blur_h");
            down = program("blur_v");
            glass = program("glass");
            works = true;
        } catch (IOException | RuntimeException refused) {
            GlassMod.LOG.error("This graphics driver does not take the glass, so AxolotlClient's own menu stays", refused);
        } finally {
            GL20.glUseProgram(program);
        }
        return works;
    }

    private static int program(String name) throws IOException {
        String source;
        try (InputStream file = GlassRenderer.class.getResourceAsStream("/assets/" + GlassMod.ID + "/shaders/post/" + name + ".fsh")) {
            if (file == null) throw new IOException(name + " is not in the jar");
            source = new String(file.readAllBytes(), StandardCharsets.UTF_8);
        }
        // The sizes come from the game in newer versions, in a block of their own.
        int start = source.indexOf("layout(std140) uniform SamplerInfo {");
        int end = source.indexOf("};", start);
        String sizes = source.substring(source.indexOf('{', start) + 1, end).replace("vec2 ", "uniform vec2 ");
        source = source.substring(0, start) + sizes + source.substring(end + 2);

        int program = GL20.glCreateProgram();
        int vertex = shader(GL20.GL_VERTEX_SHADER, VERTEX);
        int fragment = shader(GL20.GL_FRAGMENT_SHADER, source);
        GL20.glAttachShader(program, vertex);
        GL20.glAttachShader(program, fragment);
        GL30.glBindFragDataLocation(program, 0, "fragColor");
        GL20.glLinkProgram(program);
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) throw new IOException(name + ": " + GL20.glGetProgramInfoLog(program));

        GL20.glUseProgram(program);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "InSampler"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "MainSampler"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "SoftSampler"), 1);
        int frame = GL31.glGetUniformBlockIndex(program, "GlassFrame");
        if (frame != GL31.GL_INVALID_INDEX) GL31.glUniformBlockBinding(program, frame, BLOCK);
        return program;
    }

    private static int shader(int kind, String source) throws IOException {
        int shader = GL20.glCreateShader(kind);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) throw new IOException(GL20.glGetShaderInfoLog(shader));
        return shader;
    }

    /** Draws the shapes over what is on screen now. The canvas holds back its text until this is done. */
    static void queue(Shapes shapes) {
        if (!ready()) throw new IllegalStateException("The glass shaders are gone");
        int width = Minecraft.getInstance().getWindow().getWidth();
        int height = Minecraft.getInstance().getWindow().getHeight();
        if (width <= 0 || height <= 0) return;

        int target = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int source = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int array = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int uniforms = GL11.glGetInteger(GL31.GL_UNIFORM_BUFFER_BINDING);
        int unpack = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        int[] mask = new int[4];
        GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, mask);
        boolean[] switches = new boolean[SWITCHES.length];
        for (int i = 0; i < SWITCHES.length; i++) {
            switches[i] = GL11.glIsEnabled(SWITCHES[i]);
            GL11.glDisable(SWITCHES[i]);
        }
        boolean samplers = GL.getCapabilities().glBindSampler != 0;
        int[] textures = new int[2];
        int[] sampler = new int[2];
        for (int i = 0; i < 2; i++) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
            textures[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            if (!samplers) continue;
            sampler[i] = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
            GL33.glBindSampler(i, 0);
        }
        try {
            GL11.glColorMask(true, true, true, true);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
            prepare(width, height);

            GL11.glBindTexture(GL11.GL_TEXTURE_2D, scene);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);

            bytes.clear();
            shapes.write(bytes, false);
            GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, block);
            GL15.glBufferData(GL31.GL_UNIFORM_BUFFER, bytes, GL15.GL_STREAM_DRAW);
            GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, BLOCK, block);

            GL30.glBindVertexArray(corners);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, frames);
            GL11.glViewport(0, 0, WIDTH, HEIGHT);
            pass(shrink, scene, width, height, soft);
            pass(across, soft, WIDTH, HEIGHT, swap);
            pass(down, swap, WIDTH, HEIGHT, soft);

            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, target);
            GL11.glViewport(0, 0, width, height);
            GL20.glUseProgram(glass);
            size(glass, "OutSize", width, height);
            size(glass, "MainSize", width, height);
            size(glass, "SoftSize", WIDTH, HEIGHT);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, scene);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, soft);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        } finally {
            for (int i = 0; i < 2; i++) {
                GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[i]);
                if (samplers) GL33.glBindSampler(i, sampler[i]);
            }
            GL13.glActiveTexture(unit);
            for (int i = 0; i < SWITCHES.length; i++) {
                if (switches[i]) GL11.glEnable(SWITCHES[i]);
            }
            GL11.glColorMask(mask[0] != 0, mask[1] != 0, mask[2] != 0, mask[3] != 0);
            GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, unpack);
            GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, uniforms);
            GL30.glBindVertexArray(array);
            GL20.glUseProgram(program);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, target);
        }
    }

    private static void pass(int program, int from, int width, int height, int to) {
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, to, 0);
        GL20.glUseProgram(program);
        size(program, "OutSize", WIDTH, HEIGHT);
        size(program, "InSize", width, height);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, from);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
    }

    private static void size(int program, String name, int width, int height) {
        // Left out by the compiler where the shader does not read it.
        int at = GL20.glGetUniformLocation(program, name);
        if (at >= 0) GL20.glUniform2f(at, width, height);
    }

    private static void prepare(int width, int height) {
        if (frames == 0) {
            frames = GL30.glGenFramebuffers();
            corners = GL30.glGenVertexArrays();
            block = GL15.glGenBuffers();
            bytes = MemoryUtil.memAlloc(Shapes.BYTES);
            soft = texture(WIDTH, HEIGHT);
            swap = texture(WIDTH, HEIGHT);
        }
        if (scene != 0 && sceneWidth == width && sceneHeight == height) return;
        if (scene != 0) GL11.glDeleteTextures(scene);
        scene = texture(width, height);
        sceneWidth = width;
        sceneHeight = height;
    }

    private static int texture(int width, int height) {
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        return texture;
    }

    private GlassRenderer() {
    }
}
