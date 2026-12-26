package com.pisankus.glass.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A game that is started for a server ({@code --server}) connects before it has loaded its textures. When the server
 * answers sooner than they are there, Sodium 0.2 fails, the world stays without a player and the game crashes. Newer
 * versions wait for the loading themselves; here the connection does.
 */
@Mixin(ConnectScreen.class)
abstract class ConnectScreenMixin {
    @Unique private String pisankusGlass$host;
    @Unique private int pisankusGlass$port;
    @Unique private boolean pisankusGlass$loaded;

    @Shadow
    private void connect(String host, int port) {
    }

    /** The screen asks for the connection while it is being made, which for {@code --server} is before the loading begins. */
    @Inject(method = "connect", at = @At("HEAD"), cancellable = true)
    private void pisankusGlass$wait(String host, int port, CallbackInfo info) {
        if (pisankusGlass$loaded) return;
        pisankusGlass$host = host;
        pisankusGlass$port = port;
        info.cancel();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void pisankusGlass$connect(CallbackInfo info) {
        if (pisankusGlass$loaded || pisankusGlass$host == null || Minecraft.getInstance().getOverlay() != null) return;
        pisankusGlass$loaded = true;
        connect(pisankusGlass$host, pisankusGlass$port);
    }
}
