package com.pisankus.glass.mc;

import com.pisankus.glass.model.Effects;
import net.minecraft.client.Minecraft;
//? >=1.12
import net.minecraft.client.particle.IParticleFactory;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
//? else
//~ import net.minecraft.client.particle.EffectRenderer;
//~ import net.minecraft.client.particle.EntityFX;
//~ import net.minecraft.client.particle.IParticleFactory;
//? end
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Makes the particle a player chose in place of the one the game asked for. */
final class ParticleSwap {
    /** For these the three numbers that come along are a size, a colour or a distance, not a speed. */
    private static final Set<String> STILL = Set.of("sweep_attack", "explosion", "note", "portal", "entity_effect");
    private static final Random RANDOM = new Random();
    /** How much of its speed a particle loses in every tick. It is written into each one; most of them come near this. */
    private static final double LOSS = 0.08;

    private static Map<Integer, IParticleFactory> factories;

    private static EnumParticleTypes type(String id) {
        String name = OldNames.particle(id);
        for (EnumParticleTypes type : EnumParticleTypes.values()) if (type.name().equals(name)) return type;
        return null;
    }

    static boolean known(String id) {
        return type(id) != null;
    }

    /** Puts a maker of our own in front of the game's for every particle that can be changed. */
    static void install() {
        try {
            //? >=1.12
            factories = ReflectionHelper.getPrivateValue(ParticleManager.class, Minecraft.getMinecraft().effectRenderer, "particleTypes", "field_178932_g");
            //? else
            //~ factories = ReflectionHelper.getPrivateValue(EffectRenderer.class, Minecraft.getMinecraft().effectRenderer, "particleTypes", "field_178932_g");
            //? end
            for (String[] pair : OldNames.particles()) {
                EnumParticleTypes type = type(pair[0]);
                IParticleFactory own = type == null ? null : factories.get(type.getParticleID());
                if (own != null) Minecraft.getMinecraft().effectRenderer.registerParticle(type.getParticleID(), new Swapping(pair[0], own));
            }
        } catch (RuntimeException changed) {
            GlassMod.LOG.error("Particles cannot be changed here", changed);
        }
    }

    private static final class Swapping implements IParticleFactory {
        private final String id;
        private final IParticleFactory own;

        Swapping(String id, IParticleFactory own) {
            this.id = id;
            this.own = own;
        }

        //? >=1.12
        @Override
        public Particle createParticle(int number, World world, double x, double y, double z, double dx, double dy, double dz, int... more) {
            Particle other = swapped(world, x, y, z, dx, dy, dz);
            return other != null ? other : own.createParticle(number, world, x, y, z, dx, dy, dz, more);
        }

        private Particle make(EnumParticleTypes to, World world, double x, double y, double z) {
            IParticleFactory maker = factories.get(to.getParticleID());
            if (maker instanceof Swapping) maker = ((Swapping) maker).own;
            // A note takes its colour from the first number; nothing else offered here minds a small one.
            return maker == null ? null : maker.createParticle(to.getParticleID(), world, x, y, z, to == EnumParticleTypes.NOTE ? RANDOM.nextDouble() : 0, 0, 0);
        }

        private Particle swapped(World world, double x, double y, double z, double dx, double dy, double dz) {
        //? else
        //~ @Override
        //~ public EntityFX getEntityFX(int number, World world, double x, double y, double z, double dx, double dy, double dz, int... more) {
        //~     EntityFX other = swapped(world, x, y, z, dx, dy, dz);
        //~     return other != null ? other : own.getEntityFX(number, world, x, y, z, dx, dy, dz, more);
        //~ }
        //~
        //~ private EntityFX make(EnumParticleTypes to, World world, double x, double y, double z) {
        //~     IParticleFactory maker = factories.get(to.getParticleID());
        //~     if (maker instanceof Swapping) maker = ((Swapping) maker).own;
        //~     // A note takes its colour from the first number; nothing else offered here minds a small one.
        //~     return maker == null ? null : maker.getEntityFX(to.getParticleID(), world, x, y, z, to == EnumParticleTypes.NOTE ? RANDOM.nextDouble() : 0, 0, 0);
        //~ }
        //~
        //~ private EntityFX swapped(World world, double x, double y, double z, double dx, double dy, double dz) {
        //? end
            String with = Effects.swap(id);
            EnumParticleTypes to = with == null ? null : type(with);
            if (to == null) return null;
            var made = make(to, world, x, y, z);
            if (made == null) return null;
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double reach = STILL.contains(id) ? 0 : Math.min(length * travel(), 2);
            if (reach > 0.05) push(made, dx / length * reach, dy / length * reach, dz / length * reach);

            for (int more = more(); more > 1; more--) {
                double ax = RANDOM.nextGaussian() * 0.45;
                double ay = RANDOM.nextGaussian() * 0.3;
                double az = RANDOM.nextGaussian() * 0.45;
                var another = make(to, world, x + ax, y + ay, z + az);
                if (another == null) break;
                push(another, ax, ay, az);
                Minecraft.getMinecraft().effectRenderer.addEffect(another);
            }
            return made;
        }

        /** How many blocks a particle gets away from its start, for a speed of one. */
        private double travel() {
            return switch (id) {
                case "crit", "enchanted_hit", "damage_indicator" -> 1.33;
                case "totem_of_undying" -> 2.5;
                default -> 4;
            };
        }

        /** One large particle would become one small one, so a handful takes its place. */
        private int more() {
            return id.equals("sweep_attack") ? 9 : id.equals("explosion") ? 4 : 1;
        }
    }

    //? >=1.12
    private static Field across, up, along;

    private static void push(Particle particle, double x, double y, double z) {
        try {
            if (across == null) {
                across = ReflectionHelper.findField(Particle.class, "motionX", "field_187129_i");
                up = ReflectionHelper.findField(Particle.class, "motionY", "field_187130_j");
                along = ReflectionHelper.findField(Particle.class, "motionZ", "field_187131_k");
            }
            across.setDouble(particle, x * LOSS);
            up.setDouble(particle, y * LOSS);
            along.setDouble(particle, z * LOSS);
        } catch (IllegalAccessException never) {
            throw new IllegalStateException(never);
        }
    }
    //? else
    //~ private static void push(EntityFX particle, double x, double y, double z) {
    //~     particle.motionX = x * LOSS;
    //~     particle.motionY = y * LOSS;
    //~     particle.motionZ = z * LOSS;
    //~ }
    //? end

    private ParticleSwap() {
    }
}
