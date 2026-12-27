package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pisankus.glass.mc.ParticleSwap;
import com.pisankus.glass.model.Features;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleProvider;
//? >=1.21.9
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.util.RandomSource;
//? end
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
abstract class ParticleEngineMixin {
    //? >=1.21.9
    @Shadow
    @Final
    private ParticleResources resourceManager;

    @WrapOperation(method = "makeParticle", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleProvider;createParticle(Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/client/multiplayer/ClientLevel;DDDDDDLnet/minecraft/util/RandomSource;)Lnet/minecraft/client/particle/Particle;"))
    private Particle pisankusGlass$swap(ParticleProvider<?> provider, ParticleOptions options, ClientLevel level, double x, double y,
                                        double z, double dx, double dy, double dz, RandomSource random, Operation<Particle> original) {
        //? >=26.4
        Particle other = ParticleSwap.create(resourceManager::getProvider, options, level, x, y, z, dx, dy, dz, random);
        //? else
        //~ Particle other = ParticleSwap.create(ParticleSwap.in(resourceManager.getProviders()), options, level, x, y, z, dx, dy, dz, random);
        //? end
        return other != null ? other : original.call(provider, options, level, x, y, z, dx, dy, dz, random);
    }
    //? else
    //~ @Shadow
    //~ @Final
    //~ private it.unimi.dsi.fastutil.ints.Int2ObjectMap<ParticleProvider<?>> providers;
    //~
    //~ @WrapOperation(method = "makeParticle", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleProvider;createParticle(Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/client/multiplayer/ClientLevel;DDDDDD)Lnet/minecraft/client/particle/Particle;"))
    //~ private Particle pisankusGlass$swap(ParticleProvider<?> provider, ParticleOptions options, ClientLevel level, double x, double y,
    //~                                     double z, double dx, double dy, double dz, Operation<Particle> original) {
    //~     Particle other = ParticleSwap.create(ParticleSwap.in(providers), options, level, x, y, z, dx, dy, dz, level.getRandom());
    //~     return other != null ? other : original.call(provider, options, level, x, y, z, dx, dy, dz);
    //~ }
    //? end

    /** Fewer of them, whatever makes them. */
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void pisankusGlass$fewer(Particle particle, CallbackInfo info) {
        if (Features.PARTICLES.on() && Math.random() >= Features.PARTICLES.share.get()) info.cancel();
    }
}
