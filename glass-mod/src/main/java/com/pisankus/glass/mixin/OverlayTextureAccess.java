package com.pisankus.glass.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(net.minecraft.client.renderer.texture.OverlayTexture.class)
public interface OverlayTextureAccess {
    @Accessor("texture")
    net.minecraft.client.renderer.texture.DynamicTexture pisankusGlass$texture();
}
