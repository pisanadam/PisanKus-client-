package com.pisankus.glass.mc;

import com.pisankus.glass.ui.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
//? >=1.21.9
import net.minecraft.network.chat.FontDescription;
//? end
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

/** Draws over the glass through the game's own GUI, one GUI unit being one window pixel. */
final class GameCanvas implements Canvas {
    private static final Identifier LOGO = Identifier.fromNamespaceAndPath(GlassMod.ID, "textures/gui/logo.png");
    /** The sizes tools/fonts.py makes. */
    private static final int[] LARGE = {36, 38, 40, 42, 44, 48, 52, 56, 60};

    private record Key(String text, Face face, int size) {
    }

    /** {@code scale} is 0 for text in the menu's own font, and the magnification of the game's font otherwise. */
    private record Line(Component text, float scale, float width) {
    }

    private final Map<Key, Line> lines = new LinkedHashMap<>(512, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Line> eldest) {
            return size() > 3000;
        }
    };
    private final Minecraft minecraft = Minecraft.getInstance();
    private GuiGraphicsExtractor graphics;

    GameCanvas on(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
        return this;
    }

    /** What is drawn from here on lies on the glass, what came before is seen through it. */
    void glassHere() {
        graphics.blurBeforeThisStratum();
    }

    /** What is drawn from here on covers what came before. */
    void above() {
        graphics.nextStratum();
    }

    /** Where the pointer is, in window pixels. */
    float pointerX() {
        //? >=26.4
        return (float) (minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()) * width() / minecraft.getWindow().getGuiScaledWidth());
        //? else
        //~ return (float) (minecraft.mouseHandler.xpos() * width() / minecraft.getWindow().getScreenWidth());
        //? end
    }

    float pointerY() {
        //? >=26.4
        return (float) (minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()) * height() / minecraft.getWindow().getGuiScaledHeight());
        //? else
        //~ return (float) (minecraft.mouseHandler.ypos() * height() / minecraft.getWindow().getScreenHeight());
        //? end
    }

    void begin() {
        float scale = 1f / minecraft.getWindow().getGuiScale();
        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);
    }

    void end() {
        graphics.pose().popMatrix();
    }

    @Override
    public int width() {
        return minecraft.getWindow().getWidth();
    }

    @Override
    public int height() {
        return minecraft.getWindow().getHeight();
    }

    private static int available(int size) {
        if (size <= LARGE[0]) return Math.max(9, size);
        int best = LARGE[0];
        for (int candidate : LARGE) {
            if (candidate <= size) best = candidate;
        }
        return best;
    }

    /** Whether the fonts have every letter; they cover Latin, Greek and Cyrillic. */
    private static boolean covered(String text) {
        return text.codePoints().allMatch(c -> c < 0x180 || c == 0x259 || c >= 0x218 && c < 0x21C || c >= 0x384 && c < 0x3CF
                || c >= 0x400 && c < 0x460 || c >= 0x1EA0 && c < 0x1EFA || c == 0x2013 || c == 0x2014 || c == 0x2018 || c == 0x2019
                || c == 0x201C || c == 0x201D || c == 0x2022 || c == 0x2026 || c == 0x20AC || c == 0x20BA);
    }

    private Line line(String text, Face face, int size) {
        return lines.computeIfAbsent(new Key(text, face, size), key -> {
            Font font = minecraft.font;
            if (face != Face.ICON && !covered(text)) {
                Component plain = Component.literal(text);
                float scale = Math.max(1, Math.round(size / 9f * 2) / 2f);
                return new Line(plain, scale, font.width(plain) * scale);
            }
            String name = switch (face) {
                case MEDIUM -> "inter_medium_";
                case SEMIBOLD -> "inter_semibold_";
                case ICON -> "lucide_";
            };
            Identifier id = Identifier.fromNamespaceAndPath(GlassMod.ID, name + available(size));
            //? >=1.21.9
            Component styled = Component.literal(text).withStyle(Style.EMPTY.withFont(new FontDescription.Resource(id)));
            //? else
            //~ Component styled = Component.literal(text).withStyle(Style.EMPTY.withFont(id));
            //? end
            return new Line(styled, 0, font.width(styled));
        });
    }

    @Override
    public float measure(String text, Face face, int size) {
        return text.isEmpty() ? 0 : line(text, face, size).width();
    }

    @Override
    public void text(String text, Face face, int size, float x, float baseline, int argb) {
        Line line = line(text, face, size);
        // The game puts the baseline seven units below the point it is given.
        if (line.scale() == 0) {
            graphics.text(minecraft.font, line.text(), Math.round(x), Math.round(baseline) - 7, argb, false);
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(Math.round(x), Math.round(baseline - 7 * line.scale()));
        graphics.pose().scale(line.scale(), line.scale());
        graphics.text(minecraft.font, line.text(), 0, 0, argb, false);
        graphics.pose().popMatrix();
    }

    @Override
    public void rect(float x0, float y0, float x1, float y1, int argb) {
        graphics.fill(Math.round(x0), Math.round(y0), Math.round(x1), Math.round(y1), argb);
    }

    @Override
    public void logo(float x, float y, float size, float opacity) {
        int pixels = Math.round(size);
        graphics.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, LOGO, Math.round(x), Math.round(y), 0, 0, pixels, pixels, 128, 128, 128, 128,
                Math.round(opacity * 255) << 24 | 0xFFFFFF);
    }

    @Override
    public void clip(float x0, float y0, float x1, float y1) {
        graphics.enableScissor(Math.round(x0), Math.round(y0), Math.round(x1), Math.round(y1));
    }

    @Override
    public void unclip() {
        graphics.disableScissor();
    }
}
