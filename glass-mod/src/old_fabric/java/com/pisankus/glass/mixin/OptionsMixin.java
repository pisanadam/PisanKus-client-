package com.pisankus.glass.mixin;

import io.github.axolotlclient.AxolotlClientConfig.options.KeyBindOption;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;
import java.util.Map;

/**
 * Puts the key that opens the menu into the game's list of controls.
 *
 * This old AxolotlClient keeps its keys to its own settings. They are keys of the game all the same, so once the list has
 * it, the controls show and change it, and `options.txt` holds it, which is where the launcher sets it.
 */
@Mixin(Options.class)
abstract class OptionsMixin {
    @Shadow
    @Final
    @Mutable
    public KeyMapping[] keyMappings;

    @Inject(method = "load", at = @At("HEAD"))
    private void pisankusGlass$listKey(CallbackInfo info) {
        if (!FabricLoader.getInstance().isModLoaded("axolotlclient")) return;
        for (KeyMapping key : KeyBindOption.getBindings()) {
            if (!key.getName().equals("key.openHud") || Arrays.asList(keyMappings).contains(key)) continue;
            // The controls are sorted by category and stop the game at one they do not know.
            Map<String, Integer> categories = KeyMappingAccess.pisankusGlass$categories();
            categories.putIfAbsent(key.getCategory(), categories.size() + 1);
            keyMappings = Arrays.copyOf(keyMappings, keyMappings.length + 1);
            keyMappings[keyMappings.length - 1] = key;
        }
    }
}
