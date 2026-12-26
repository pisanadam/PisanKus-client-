//? >=1.21.6
package com.pisankus.glass.mixin;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(PostPass.class)
public interface PostPassAccess {
    @Accessor("customUniforms")
    Map<String, GpuBuffer> pisankusGlass$uniforms();
}
//? end
