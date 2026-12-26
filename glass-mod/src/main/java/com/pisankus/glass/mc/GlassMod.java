package com.pisankus.glass.mc;

import com.pisankus.glass.model.EffectCards;
import com.pisankus.glass.model.Effects;
//? >=1.21
//? or >=1.20
//~ import com.pisankus.glass.model.Features;
//? end
import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.MenuLook;
import com.pisankus.glass.model.MotionBlur;
import com.pisankus.glass.model.OwnSounds;
import com.pisankus.glass.model.Store;
//? >=1.21
//? else
//~ import com.pisankus.glass.model.hud.Hud;
//? end
import com.pisankus.glass.model.hud.Meter;
import com.pisankus.glass.model.sound.Recordings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public final class GlassMod implements ClientModInitializer {
    /** From before the mod was called PisanClient; saved keys, files and other versions of the launcher know it by this. */
    public static final String ID = "pisankus_glass";
    public static final Logger LOG = LoggerFactory.getLogger("PisanClient");
    /** Launchers that run the game on a phone say so in the name of the system. */
    static final boolean TOUCH = System.getProperty("os.version", "").startsWith("Android") || System.getProperty("pojav.path.minecraft") != null;
    static MenuLook look;
    private static boolean playing;

    @Override
    public void onInitializeClient() {
        Path folder = FabricLoader.getInstance().getConfigDir();
        Lang.translate = I18n::get;
        Lang.known = key -> Language.getInstance().has(key);
        // Before anything asks for a feature: they read their settings when they are made.
        Store.load(folder.resolve("pisanclient.json"));
        Effects.load(folder.resolve("pisankus-glass-effects.json"));
        EffectCards.particleKnown = ParticleSwap::known;
        EffectCards.soundKnown = SoundPreview::known;
        EffectCards.play = SoundPreview::play;
        EffectCards.game = work -> Minecraft.getInstance().execute(work);
        EffectCards.chooser = FileWindow::open;
        EffectCards.openFolder = TOUCH ? EffectCards.NO_FOLDER : FileWindow::folder;
        Recordings.vorbis = OwnSound::vorbis;
        OwnSounds.init(FabricLoader.getInstance().getGameDir().resolve("pisankus-sounds"));
        Effects.warm();
        //? >=1.21
        //? else
        //~ // The game draws these together with everything else there.
        //~ Hud.ALL.remove(Hud.TITLE);
        //~ Hud.ALL.remove(Hud.ACTIONBAR);
        //? end
        //? >=1.21
        //? or >=1.20
        //~ Features.ownBlur = true;
        //? end
        look = new MenuLook(folder.resolve("pisankus-glass.json"));
    }

    /** Once a tick, whether there is a world or not. */
    public static void tick(Minecraft minecraft) {
        OwnSounds.look();
        boolean now = minecraft.level != null && minecraft.player != null;
        if (now) {
            Meter.tick(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ());
            GameHud.tick();
            Keys.tick(minecraft);
            View.tick(minecraft);
            Extras.tick(minecraft);
            Talk.tick(minecraft);
        } else if (playing) {
            Meter.leave();
            View.leave(minecraft);
        }
        playing = now;
    }

    /** Before the game looks at its keys, once a tick. */
    public static void before(Minecraft minecraft) {
        if (minecraft.level != null && minecraft.player != null) Extras.keys(minecraft);
    }

    static void save() {
        try {
            Store.save();
            look.save();
            Effects.save();
            MotionBlur.save();
        } catch (RuntimeException failure) {
            LOG.error("Could not save the settings", failure);
        }
    }
}
