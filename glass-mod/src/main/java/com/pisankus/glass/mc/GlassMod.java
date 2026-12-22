package com.pisankus.glass.mc;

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
    static MenuLook look;

    @Override
    public void onInitializeClient() {
        Lang.translate = I18n::get;
        Lang.known = key -> Language.getInstance().has(key);
        look = new MenuLook(FabricLoader.getInstance().getConfigDir().resolve("pisankus-glass.json"));
        ScreenSwap.enabled = FabricLoader.getInstance().isModLoaded("axolotlclient");
        if (!ScreenSwap.enabled) LOG.info("AxolotlClient is not installed, so there is nothing for the menu to show");
    }
}
