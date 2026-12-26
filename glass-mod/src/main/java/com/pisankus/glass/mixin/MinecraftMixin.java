package com.pisankus.glass.mixin;

import com.pisankus.glass.mc.GlassMod;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void pisankusGlass$before(CallbackInfo info) {
        GlassMod.before((Minecraft) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void pisankusGlass$tick(CallbackInfo info) {
        GlassMod.tick((Minecraft) (Object) this);
    }
}
