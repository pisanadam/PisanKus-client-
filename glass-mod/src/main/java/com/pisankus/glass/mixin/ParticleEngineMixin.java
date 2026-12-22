package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pisankus.glass.mc.ParticleSwap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Applied before AxolotlClient's, which wraps the same call: its colours then still go by the original particle. */
@Mixin(value = ParticleEngine.class, priority = 500)
abstract class ParticleEngineMixin {
    @Shadow
    @Final
    private ParticleResources resourceManager;

    @WrapOperation(method = "makeParticle", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleProvider;createParticle(Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/client/multiplayer/ClientLevel;DDDDDDLnet/minecraft/util/RandomSource;)Lnet/minecraft/client/particle/Particle;"))
    private Particle pisankusGlass$swap(ParticleProvider<?> provider, ParticleOptions options, ClientLevel level, double x, double y,
                                        double z, double dx, double dy, double dz, RandomSource random, Operation<Particle> original) {
        Particle other = ParticleSwap.create(resourceManager.getProviders(), options, level, x, y, z, dx, dy, dz, random);
        return other != null ? other : original.call(provider, options, level, x, y, z, dx, dy, dz, random);
    }
}
