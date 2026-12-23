package com.pisankus.glass.mixin;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Particle.class)
public interface ParticleAccess {
    //? >=1.17
    @Accessor("friction")
    float pisankusGlass$friction();
    //? else
    //~ @Accessor("xd")
    //~ void pisankusGlass$x(double speed);
    //~
    //~ @Accessor("yd")
    //~ void pisankusGlass$y(double speed);
    //~
    //~ @Accessor("zd")
    //~ void pisankusGlass$z(double speed);
    //? end
}
