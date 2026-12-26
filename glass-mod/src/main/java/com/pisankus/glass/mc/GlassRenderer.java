package com.pisankus.glass.mc;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.pisankus.glass.mixin.PostChainAccess;
import com.pisankus.glass.mixin.PostPassAccess;
import com.pisankus.glass.ui.Shapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Map;

/**
 * Draws the glass in the spot where the game would blur the world behind a menu: everything below is already on screen,
 * and the text above is not there yet.
 */
public final class GlassRenderer {
    private static final Identifier CHAIN = Identifier.fromNamespaceAndPath(GlassMod.ID, "liquid_glass");
    private static final String BLOCK = "GlassFrame";
    private static ByteBuffer bytes;
    private static Shapes waiting;
    private static boolean loading;

    /** Whether the shaders compiled on this machine. */
    public static boolean ready() {
        return chain() != null;
    }

    private static PostChain chain() {
        loading = true;
        try {
            return Minecraft.getInstance().getShaderManager().getPostChain(CHAIN, LevelTargetBundle.MAIN_TARGETS);
        } finally {
            loading = false;
        }
    }

    /** True while the game is compiling the glass, see {@code ShaderManagerMixin}. */
    public static boolean loading() {
        return loading;
    }

    /** Hands over what the next blur of the background is to be replaced with. */
    static void queue(Shapes shapes) {
        waiting = shapes;
    }

    /** Returns false when the game should go on and blur as usual. */
    public static boolean draw(RenderTarget target, GraphicsResourceAllocator pool) {
        Shapes shapes = waiting;
        waiting = null;
        if (shapes == null) return false;
        try {
            PostChain chain = chain();
            if (chain == null) throw new IllegalStateException("The glass shaders are gone");
            if (bytes == null) bytes = MemoryUtil.memAlloc(Shapes.BYTES);
            bytes.clear();
            shapes.write(bytes, false);
            for (PostPass pass : ((PostChainAccess) chain).pisankusGlass$passes()) {
                Map<String, GpuBuffer> uniforms = ((PostPassAccess) pass).pisankusGlass$uniforms();
                GpuBuffer buffer = uniforms.get(BLOCK);
                if (buffer == null) continue;
                if (buffer.size() < Shapes.BYTES) {
                    // The definition file only reserves the name; the real block is far too big to spell out there.
                    buffer.close();
                    buffer = RenderSystem.getDevice().createBuffer(() -> "PisanKus glass", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, Shapes.BYTES);
                    uniforms.put(BLOCK, buffer);
                }
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), bytes.duplicate().order(bytes.order()));
            }
            chain.process(target, pool);
            return true;
        } catch (Throwable failure) {
            ScreenSwap.disable(failure);
            return false;
        }
    }

    private GlassRenderer() {
    }
}
