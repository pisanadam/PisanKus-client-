package com.pisankus.glass.mc;

import com.pisankus.glass.model.EffectCards;
import com.pisankus.glass.model.Effects;
import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.MenuLook;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class GlassMod implements ClientModInitializer {
    public static final String ID = "pisankus_glass";
    public static final Logger LOG = LoggerFactory.getLogger("PisanKus Glass");
    /** Launchers that run the game on a phone say so in the name of the system. */
    static final boolean TOUCH = System.getProperty("os.version", "").startsWith("Android") || System.getProperty("pojav.path.minecraft") != null;
    static MenuLook look;

    @Override
    public void onInitializeClient() {
        Lang.translate = I18n::get;
        Lang.known = key -> Language.getInstance().has(key);
        Effects.load(FabricLoader.getInstance().getConfigDir().resolve("pisankus-glass-effects.json"));
        EffectCards.particleKnown = ParticleSwap::known;
        EffectCards.soundKnown = SoundPreview::known;
        EffectCards.play = SoundPreview::play;
        look = new MenuLook(FabricLoader.getInstance().getConfigDir().resolve("pisankus-glass.json"));
        ScreenSwap.enabled = FabricLoader.getInstance().isModLoaded("axolotlclient");
        if (!ScreenSwap.enabled) LOG.info("AxolotlClient is not installed, so there is nothing for the menu to show");
    }
}
