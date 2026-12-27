package com.pisankus.glass.mc;

import com.mojang.blaze3d.platform.NativeImage;
import com.pisankus.glass.model.Features;
import com.pisankus.glass.model.Waypoints;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** What the client does by itself once a tick. */
final class Extras {
    /** The game's own mix of red over someone who was hit, as the picture holds it: how much is left of what is below. */
    private static final int RED = 0xB2FF0000;
    private static boolean sprinting;
    private static boolean sneaking;
    private static boolean boxes;
    private static boolean borders;
    private static int hit = RED;
    private static boolean dead;

    /** Before the game looks at its keys. */
    static void keys(Minecraft minecraft) {
        KeyMapping sprint = minecraft.options.keySprint;
        if (Features.SPRINT.on()) {
            // Not again while it is down: with "Sprint: Toggle" in the game's settings that would let go of it.
            if (minecraft.gui.screen() == null && !sprint.isDown()) sprint.setDown(true);
            sprinting = true;
        } else if (sprinting) {
            sprinting = false;
            sprint.setDown(false);
            if (sprint.isDown()) sprint.setDown(true);
        }
        if (Features.SNEAK.on() != sneaking) {
            sneaking = Features.SNEAK.on();
            //? >=1.19
            minecraft.options.toggleCrouch().set(sneaking);
            //? else
            //~ minecraft.options.toggleCrouch = sneaking;
            //? end
            if (!sneaking) minecraft.options.keyShift.setDown(false);
        }
    }

    static void tick(Minecraft minecraft) {
        if (Features.HITBOXES.on() != boxes) {
            boxes = Features.HITBOXES.on();
            //? >=1.21.9
            minecraft.debugEntries.rebuildCurrentList();
            //? else
            //~ minecraft.getEntityRenderDispatcher().setRenderHitBoxes(boxes);
            //? end
        }
        if (Features.BORDERS.on() != borders) {
            borders = Features.BORDERS.on();
            //? >=1.21.9
            minecraft.debugEntries.rebuildCurrentList();
            //? else
            //~ if (minecraft.debugRenderer.switchRenderChunkborder() != borders) minecraft.debugRenderer.switchRenderChunkborder();
            //? end
        }
        paint(minecraft);

        Waypoints.enter(world(minecraft));
        boolean now = minecraft.player.isDeadOrDying();
        if (now && !dead && Features.MARKS.on() && Features.MARKS.death.on()) {
            Waypoints.died(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ());
        }
        dead = now;
    }

    private static String world(Minecraft minecraft) {
        String name;
        if (minecraft.getSingleplayerServer() != null) name = minecraft.getSingleplayerServer().getWorldData().getLevelName();
        else if (minecraft.getCurrentServer() != null) name = minecraft.getCurrentServer().ip;
        else name = "?";
        return name + "/" + minecraft.level.dimension().identifier();
    }

    /** Puts the player's colour into the picture the game lays over someone who was hit. */
    private static void paint(Minecraft minecraft) {
        int color = Features.HIT_COLOR.color.argb();
        int wanted = Features.HIT_COLOR.on() ? 255 - (color >>> 24) << 24 | color & 0xFFFFFF : RED;
        if (wanted == hit) return;
        hit = wanted;
        //? >=26.4
        // The game lets nobody paint on it any more, so it gets another one, made the way it makes its own.
        var overlay = minecraft.gameRenderer.overlayTexture();
        var device = com.mojang.blaze3d.systems.RenderSystem.getDevice();
        var old = overlay.getTextureView();
        try (NativeImage pixels = new NativeImage(16, 16, false);
             var texture = device.createTexture(() -> "PisanKus hit colour", old.texture().usage(), old.texture().getFormat(), 16, 16, 1, 1)) {
            for (int x = 0; x < 16; x++) {
                int white = (int) ((1 - x / 15f * 0.75f) * 255) << 24 | 0xFFFFFF;
                for (int y = 0; y < 16; y++) pixels.setPixel(x, y, y < 8 ? wanted : white);
            }
            var view = device.createTextureView(texture);
            pixels.writeToGpuTexture(device.createCommandEncoder(), texture);
            ((com.pisankus.glass.mixin.OverlayTextureAccess) overlay).pisankusGlass$view(view);
        }
        old.close();
        //? else
        //~ var texture = ((com.pisankus.glass.mixin.OverlayTextureAccess) minecraft.gameRenderer.overlayTexture()).pisankusGlass$texture();
        //~ NativeImage pixels = texture.getPixels();
        //~ if (pixels == null) return;
        //~ for (int y = 0; y < 8; y++) {
        //~     for (int x = 0; x < 16; x++) {
                //? >=1.21.2
        //~         pixels.setPixel(x, y, wanted);
                //? else
                //~ pixels.setPixelRGBA(x, y, wanted & 0xFF00FF00 | wanted >> 16 & 0xFF | (wanted & 0xFF) << 16);
                //? end
        //~     }
        //~ }
        //~ texture.upload();
        //? end
    }

    private Extras() {
    }
}
