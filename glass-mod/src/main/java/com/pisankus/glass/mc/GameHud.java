package com.pisankus.glass.mc;

import com.pisankus.glass.model.Features;
import com.pisankus.glass.model.hud.Hud;
import com.pisankus.glass.model.hud.Moved;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;

/** Puts the HUD on the screen, and the game's own parts of it where the player wants them. */
public final class GameHud {
    static final GamePen PEN = new GamePen();
    static final GameFacts FACTS = new GameFacts();
    private static boolean broken;

    static void tick() {
        FACTS.tick();
    }

    public static void draw(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (broken || minecraft.player == null || minecraft.level == null || debug(minecraft)) return;
        // The editor draws everything itself, also what has nothing to show.
        if (minecraft.gui.screen() instanceof GlassHudEditor) return;
        try {
            Labels.draw(minecraft, PEN.on(graphics));
            Hud.draw(PEN.on(graphics), FACTS);
        } catch (RuntimeException failure) {
            // Sixty of these a second would fill the log and still show nothing.
            broken = true;
            GlassMod.LOG.error("The HUD is off until the next start", failure);
        }
    }

    private static boolean debug(Minecraft minecraft) {
        //? >=1.20.2
        return minecraft.gui.hud.getDebugOverlay().showDebugScreen();
        //? else
        //~ return minecraft.options.renderDebug;
        //? end
    }

    /** Draws the player's crosshair. Returns false when the game should draw its own. */
    public static boolean crosshair(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!Features.CROSSHAIR.on() || minecraft.player == null || debug(minecraft)) return false;
        boolean first = minecraft.options.getCameraType().isFirstPerson();
        if (first || Features.CROSSHAIR.behind.on()) Features.CROSSHAIR.draw(PEN.on(graphics), minecraft.crosshairPickEntity != null);
        return true;
    }

    /** Runs what draws a part of the game's interface, moved to where the player put it. */
    public static void moved(GuiGraphicsExtractor graphics, Moved part, Runnable draw) {
        Minecraft minecraft = Minecraft.getInstance();
        // Lines in the chat are clicked where the game believes them to be.
        boolean stays = part == Hud.CHAT && minecraft.gui.screen() instanceof ChatScreen;
        if (!part.on() || stays || minecraft.gui.screen() instanceof GlassHudEditor) {
            if (!part.on() || stays) draw.run();
            return;
        }
        float[] shift = part.shift(minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight());
        //? >=1.21.6
        graphics.pose().pushMatrix();
        graphics.pose().translate(shift[0], shift[1]);
        graphics.pose().scale(shift[2], shift[2]);
        //? or >=1.20
        //~ graphics.pose().pushPose();
        //~ graphics.pose().translate(shift[0], shift[1], 0);
        //~ graphics.pose().scale(shift[2], shift[2], 1);
        //? else
        //~ com.mojang.blaze3d.systems.RenderSystem.pushMatrix();
        //~ com.mojang.blaze3d.systems.RenderSystem.translatef(shift[0], shift[1], 0);
        //~ com.mojang.blaze3d.systems.RenderSystem.scalef(shift[2], shift[2], 1);
        //? end
        try {
            draw.run();
        } finally {
            //? >=1.21.6
            graphics.pose().popMatrix();
            //? or >=1.20
            //~ graphics.pose().popPose();
            //? else
            //~ com.mojang.blaze3d.systems.RenderSystem.popMatrix();
            //? end
        }
    }

    private GameHud() {
    }
}
