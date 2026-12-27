package com.pisankus.glass.mc;

import com.pisankus.glass.mixin.ParticleAccess;
import com.pisankus.glass.model.Effects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Makes the particle a player chose in place of the one the game asked for. */
public final class ParticleSwap {
    /** For these the three numbers that come along are a size, a colour or a distance, not a speed. */
    private static final Set<String> STILL = Set.of("sweep_attack", "explosion", "explosion_emitter", "gust", "small_gust",
            "sonic_boom", "flash", "note", "portal", "reverse_portal", "enchant", "nautilus", "shriek", "entity_effect", "vibration");
    /** One large particle would become one small one, so a handful takes its place. */
    private static final Map<String, Integer> LARGE = Map.of("sweep_attack", 9, "explosion", 4, "gust", 8, "small_gust", 4,
            "sonic_boom", 6, "flash", 6, "elder_guardian", 6);

    static boolean known(String id) {
        return BuiltInRegistries.PARTICLE_TYPE.containsKey(Identifier.withDefaultNamespace(id));
    }

    //? >=26.4
    //? else
    //~ /** Up to 26.3 the game keeps them by number. */
    //~ public static Function<SimpleParticleType, ParticleProvider<?>> in(Map<Integer, ParticleProvider<?>> providers) {
    //~     return type -> providers.get(BuiltInRegistries.PARTICLE_TYPE.getId(type));
    //~ }
    //? end

    /** The particle shown instead, already on its way, or null when the game should make its own. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Particle create(Function<SimpleParticleType, ParticleProvider<?>> providers, ParticleOptions from, ClientLevel level,
                                  double x, double y, double z, double dx, double dy, double dz, RandomSource random) {
        if (!Effects.swapping()) return null;
        Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(from.getType());
        if (id == null || !id.getNamespace().equals("minecraft")) return null;
        String name = id.getPath();
        String with = Effects.swap(name);
        if (with == null || !(BuiltInRegistries.PARTICLE_TYPE.getValue(Identifier.withDefaultNamespace(with)) instanceof SimpleParticleType to)) {
            return null;
        }
        ParticleProvider provider = providers.apply(to);
        if (provider == null) return null;

        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double reach = STILL.contains(name) ? 0 : Math.min(length * travel(name), 2);
        Particle made = make(provider, to, level, x, y, z, random);
        if (made == null) return null;
        if (reach > 0.05) push(made, dx / length * reach, dy / length * reach, dz / length * reach);
        // A note is gone after a third of a second, which nobody would see of a totem.
        if (name.equals("totem_of_undying") && made.getLifetime() < 40) made.setLifetime(40 + random.nextInt(15));

        for (int more = LARGE.getOrDefault(name, 1); more > 1; more--) {
            double ax = random.nextGaussian() * 0.45;
            double ay = random.nextGaussian() * 0.3;
            double az = random.nextGaussian() * 0.45;
            Particle another = make(provider, to, level, x + ax, y + ay, z + az, random);
            if (another == null) break;
            push(another, ax, ay, az);
            Minecraft.getInstance().particleEngine.add(another);
        }
        return made;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Particle make(ParticleProvider provider, SimpleParticleType to, ClientLevel level, double x, double y,
                                 double z, RandomSource random) {
        // A note takes its colour from the first number; nothing else offered here minds a small one.
        double colour = to == ParticleTypes.NOTE ? random.nextDouble() : 0;
        //? >=1.21.9
        return provider.createParticle(to, level, x, y, z, colour, 0, 0, random);
        //? else
        //~ return provider.createParticle(to, level, x, y, z, colour, 0, 0);
        //? end
    }

    /** How many blocks a particle gets away from its start, for a speed of one. */
    private static double travel(String name) {
        return switch (name) {
            case "crit", "enchanted_hit", "damage_indicator" -> 1.33;
            case "totem_of_undying" -> 2.5;
            default -> 4;
        };
    }

    /** Sends a particle as far as the original would have gone, however much the new one is slowed down on its way. */
    private static void push(Particle particle, double x, double y, double z) {
        //? >=1.17
        double loss = Math.max(0.05, Math.min(0.5, 1 - ((ParticleAccess) particle).pisankusGlass$friction()));
        particle.setParticleSpeed(x * loss, y * loss, z * loss);
        //? else
        //~ // Every particle slows itself down here, by an amount written into it. Most of them lose about this much.
        //~ double loss = 0.08;
        //~ ((ParticleAccess) particle).pisankusGlass$x(x * loss);
        //~ ((ParticleAccess) particle).pisankusGlass$y(y * loss);
        //~ ((ParticleAccess) particle).pisankusGlass$z(z * loss);
        //? end
    }

    private ParticleSwap() {
    }
}
