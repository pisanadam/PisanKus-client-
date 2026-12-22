package com.pisankus.glass.mixin;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Particle.class)
public interface ParticleAccess {
    @Accessor("friction")
    float pisankusGlass$friction();
}
