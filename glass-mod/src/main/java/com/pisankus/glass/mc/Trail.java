//? >=1.21
//? or >=1.20
//~ package com.pisankus.glass.mc;
//~
//~ import com.mojang.blaze3d.pipeline.RenderTarget;
//~ import com.pisankus.glass.model.Features;
//~ import net.minecraft.client.Minecraft;
//~ import org.lwjgl.opengl.GL;
//~ import org.lwjgl.opengl.GL11;
//~ import org.lwjgl.opengl.GL12;
//~ import org.lwjgl.opengl.GL13;
//~ import org.lwjgl.opengl.GL14;
//~ import org.lwjgl.opengl.GL20;
//~ import org.lwjgl.opengl.GL30;
//~ import org.lwjgl.opengl.GL33;
//~
//~ import java.nio.ByteBuffer;
//~
//~ /** Motion blur for the one version the mod the pack has for it does not run on: every picture keeps some of the last one. */
//~ public final class Trail {
//~     private static final int[] SWITCHES = {GL11.GL_BLEND, GL11.GL_DEPTH_TEST, GL11.GL_CULL_FACE, GL11.GL_SCISSOR_TEST};
//~     private static final String VERTEX = """
//~             #version 150
//~             out vec2 at;
//~             void main() {
//~                 at = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
//~                 gl_Position = vec4(at * 2.0 - 1.0, 0.0, 1.0);
//~             }
//~             """;
//~     private static final String FRAGMENT = """
//~             #version 150
//~             in vec2 at;
//~             out vec4 color;
//~             uniform sampler2D Picture;
//~             uniform float Share;
//~             void main() {
//~                 color = vec4(texture(Picture, at).rgb, Share);
//~             }
//~             """;
//~     private static int program;
//~     private static int corners;
//~     /** The picture as the game drew it, and what is left of those before in finer steps than a screen has: in its own ones a faint trail would never go away. */
//~     private static int now;
//~     private static int trail;
//~     private static int frame;
//~     private static int width;
//~     private static int height;
//~     private static long time;
//~
//~     /** Behind the world and in front of the interface, which stays sharp. */
//~     public static void draw() {
//~         if (!Features.BLUR.on()) {
//~             time = 0;
//~             return;
//~         }
//~         RenderTarget screen = Minecraft.getInstance().getMainRenderTarget();
//~         long moment = System.nanoTime();
//~         // The same trail at every frame rate. After a break there is nothing to trail.
//~         float passed = (moment - time) / 1e9f;
//~         boolean fresh = time == 0 || passed > 0.25f;
//~         time = moment;
//~         float keep = (float) Math.pow(Features.BLUR.strength.get() * 0.9, passed * 60);
//~
//~         int old = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
//~         int array = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
//~         int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
//~         int[] blend = {GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB), GL11.glGetInteger(GL14.GL_BLEND_DST_RGB),
//~                 GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA), GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA)};
//~         boolean[] switches = new boolean[SWITCHES.length];
//~         for (int i = 0; i < SWITCHES.length; i++) switches[i] = GL11.glIsEnabled(SWITCHES[i]);
//~         screen.bindWrite(true);
//~         GL13.glActiveTexture(GL13.GL_TEXTURE0);
//~         int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
//~         boolean samplers = GL.getCapabilities().glBindSampler != 0;
//~         int sampler = samplers ? GL11.glGetInteger(GL33.GL_SAMPLER_BINDING) : 0;
//~         try {
//~             if (samplers) GL33.glBindSampler(0, 0);
//~             if (trail == 0 || width != screen.width || height != screen.height) {
//~                 prepare(screen.width, screen.height);
//~                 screen.bindWrite(true);
//~                 fresh = true;
//~             }
//~             GL11.glBindTexture(GL11.GL_TEXTURE_2D, now);
//~             GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
//~             for (int i = 1; i < SWITCHES.length; i++) GL11.glDisable(SWITCHES[i]);
//~             GL11.glEnable(GL11.GL_BLEND);
//~             GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
//~             GL20.glUseProgram(program);
//~             GL30.glBindVertexArray(corners);
//~             GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, frame);
//~             share(fresh ? 1 : 1 - keep);
//~             screen.bindWrite(true);
//~             if (!fresh) {
//~                 GL11.glBindTexture(GL11.GL_TEXTURE_2D, trail);
//~                 share(1);
//~             }
//~         } finally {
//~             GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
//~             if (samplers) GL33.glBindSampler(0, sampler);
//~             GL13.glActiveTexture(unit);
//~             GL14.glBlendFuncSeparate(blend[0], blend[1], blend[2], blend[3]);
//~             for (int i = 0; i < SWITCHES.length; i++) {
//~                 if (switches[i]) GL11.glEnable(SWITCHES[i]);
//~                 else GL11.glDisable(SWITCHES[i]);
//~             }
//~             GL30.glBindVertexArray(array);
//~             GL20.glUseProgram(old);
//~         }
//~     }
//~
//~     private static void share(float share) {
//~         GL20.glUniform1f(GL20.glGetUniformLocation(program, "Share"), share);
//~         GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
//~     }
//~
//~     private static int picture(int format) {
//~         int texture = GL11.glGenTextures();
//~         GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
//~         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
//~         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
//~         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
//~         GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
//~         GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, format, width, height, 0, GL11.GL_RGBA, format == GL11.GL_RGBA8 ? GL11.GL_UNSIGNED_BYTE : GL11.GL_FLOAT, (ByteBuffer) null);
//~         return texture;
//~     }
//~
//~     private static void prepare(int width, int height) {
//~         if (program == 0) {
//~             program = GL20.glCreateProgram();
//~             for (int kind : new int[]{GL20.GL_VERTEX_SHADER, GL20.GL_FRAGMENT_SHADER}) {
//~                 int shader = GL20.glCreateShader(kind);
//~                 GL20.glShaderSource(shader, kind == GL20.GL_VERTEX_SHADER ? VERTEX : FRAGMENT);
//~                 GL20.glCompileShader(shader);
//~                 GL20.glAttachShader(program, shader);
//~             }
//~             GL20.glLinkProgram(program);
//~             corners = GL30.glGenVertexArrays();
//~         }
//~         Trail.width = width;
//~         Trail.height = height;
//~         if (frame == 0) {
//~             frame = GL30.glGenFramebuffers();
//~         } else {
//~             GL11.glDeleteTextures(now);
//~             GL11.glDeleteTextures(trail);
//~         }
//~         now = picture(GL11.GL_RGBA8);
//~         GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, frame);
//~         for (int format : new int[]{GL30.GL_RGBA16F, GL11.GL_RGBA8}) {
//~             trail = picture(format);
//~             GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, trail, 0);
//~             // Not every phone can draw into the finer one.
//~             if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE || format == GL11.GL_RGBA8) break;
//~             GL11.glDeleteTextures(trail);
//~         }
//~     }
//~
//~     private Trail() {
//~     }
//~ }
//? end
