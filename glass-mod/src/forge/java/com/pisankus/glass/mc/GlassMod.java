package com.pisankus.glass.mc;

import com.pisankus.glass.model.EffectCards;
import com.pisankus.glass.model.Effects;
import com.pisankus.glass.model.MenuLook;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.nio.file.Path;

@Mod(modid = GlassMod.ID, name = "PisanKus Glass", clientSideOnly = true, acceptableRemoteVersions = "*")
public final class GlassMod {
    public static final String ID = "pisankus_glass";
    public static final Logger LOG = LogManager.getLogger("PisanKus Glass");
    /** Launchers that run the game on a phone say so in the name of the system. */
    static final boolean TOUCH = System.getProperty("os.version", "").startsWith("Android") || System.getProperty("pojav.path.minecraft") != null;
    static MenuLook look;

    @Mod.EventHandler
    public void early(FMLPreInitializationEvent event) {
        Path folder = event.getModConfigurationDirectory().toPath();
        Effects.load(folder.resolve("pisankus-glass-effects.json"));
        look = new MenuLook(folder.resolve("pisankus-glass.json"));
        EffectCards.particleKnown = ParticleSwap::known;
        EffectCards.soundKnown = SoundSwap::known;
        EffectCards.play = SoundSwap::play;
        MinecraftForge.EVENT_BUS.register(new SoundSwap());
        // OneConfig comes with other mods and is not one itself, so Forge does not know whether it is there.
        if (getClass().getResource("/cc/polyfrost/oneconfig/config/Config.class") != null) {
            MinecraftForge.EVENT_BUS.register(new ScreenSwap());
            MinecraftForge.EVENT_BUS.register(new MenuKey());
            MenuKey.register();
        } else {
            LOG.info("OneConfig is not installed, so there is nothing for the menu to show");
        }
    }

    @Mod.EventHandler
    public void late(FMLLoadCompleteEvent event) {
        // After the other mods, some of which bring particles of their own.
        ParticleSwap.install();
    }
}
