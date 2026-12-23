package com.pisankus.glass.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** What the drawing up to 1.16.5 needs from the game. All of it in window pixels. */
final class Game {
    static int width() {
        return Minecraft.getMinecraft().displayWidth;
    }

    static int height() {
        return Minecraft.getMinecraft().displayHeight;
    }

    static float pointerX() {
        return Mouse.getX();
    }

    static float pointerY() {
        return height() - Mouse.getY() - 1;
    }

    static float guiScale() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
    }

    private static FontRenderer font() {
        //? >=1.12
        return Minecraft.getMinecraft().fontRenderer;
        //? else
        //~ return Minecraft.getMinecraft().fontRendererObj;
        //? end
    }

    static float measure(String text) {
        return font().getStringWidth(text);
    }

    /** With the game's own font, for the letters ours lack. */
    static void text(String text, float x, float y, float scale, int argb) {
        float gui = guiScale();
        GL11.glPushMatrix();
        GL11.glScalef(scale / gui, scale / gui, 1);
        font().drawString(text, x / scale, y / scale, argb, false);
        GL11.glPopMatrix();
    }

    private Game() {
    }
}
