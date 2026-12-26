package com.pisankus.glass.mc;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;

/** What the drawing up to 1.16.5 needs from the game. All of it in window pixels. */
final class Game {
    private static final Minecraft MINECRAFT = Minecraft.getInstance();

    static int width() {
        return MINECRAFT.getWindow().getWidth();
    }

    static int height() {
        return MINECRAFT.getWindow().getHeight();
    }

    static float pointerX() {
        Window window = MINECRAFT.getWindow();
        return (float) (MINECRAFT.mouseHandler.xpos() * window.getWidth() / Math.max(1, window.getScreenWidth()));
    }

    static float pointerY() {
        Window window = MINECRAFT.getWindow();
        return (float) (MINECRAFT.mouseHandler.ypos() * window.getHeight() / Math.max(1, window.getScreenHeight()));
    }

    static float measure(String text) {
        return MINECRAFT.font.width(text);
    }

    /** With the game's own font, for the letters ours lack. */
    static void text(String text, float x, float y, float scale, int argb) {
        float gui = (float) MINECRAFT.getWindow().getGuiScale();
        PoseStack pose = new PoseStack();
        pose.scale(scale / gui, scale / gui, 1);
        MINECRAFT.font.draw(pose, text, x / scale, y / scale, argb);
    }

    private Game() {
    }
}
