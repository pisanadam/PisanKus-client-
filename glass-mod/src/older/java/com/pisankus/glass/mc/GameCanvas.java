package com.pisankus.glass.mc;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.pisankus.glass.ui.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The canvas before 1.21.6, where the game puts everything on screen the moment it is asked to. The menu only knows its
 * shapes once it has gone through all of its text, so the text is kept back and drawn after the glass.
 */
final class GameCanvas implements Canvas {
    private static final Identifier LOGO = Identifier.fromNamespaceAndPath(GlassMod.ID, "textures/gui/logo.png");
    /** The sizes tools/fonts.py makes. */
    private static final int[] LARGE = {36, 38, 40, 42, 44, 48, 52, 56, 60};
    /** Items and effects of the HUD lie this high at most, and the game leaves out what is under them. */
    private static final int HEIGHT = 800;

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
    private final List<Runnable> waiting = new ArrayList<>();
    private GuiGraphicsExtractor graphics;

    GameCanvas on(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
        return this;
    }

    /** Nothing to announce: the glass is drawn over what is there. */
    void glassHere() {
    }

    void above() {
    }

    /** Where the pointer is, in window pixels. */
    float pointerX() {
        return (float) (minecraft.mouseHandler.xpos() * width() / minecraft.getWindow().getScreenWidth());
    }

    float pointerY() {
        return (float) (minecraft.mouseHandler.ypos() * height() / minecraft.getWindow().getScreenHeight());
    }

    void begin() {
        waiting.clear();
        graphics.flush();
    }

    void end() {
        float scale = (float) (1 / minecraft.getWindow().getGuiScale());
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, HEIGHT);
        graphics.pose().scale(scale, scale, 1);
        for (Runnable step : waiting) step.run();
        graphics.flush();
        RenderSystem.disableScissor();
        graphics.pose().popPose();
        waiting.clear();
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
            Component styled = Component.literal(text).withStyle(Style.EMPTY.withFont(id));
            return new Line(styled, 0, font.width(styled));
        });
    }

    @Override
    public float measure(String text, Face face, int size) {
        return text.isEmpty() ? 0 : line(text, face, size).width();
    }

    @Override
    public void text(String text, Face face, int size, float x, float baseline, int argb) {
        // The game takes a colour that is almost clear for one without an opacity, and draws it solid.
        if (argb >>> 24 < 4) return;
        Line line = line(text, face, size);
        waiting.add(() -> {
            float scale = line.scale() == 0 ? 1 : line.scale();
            graphics.pose().pushPose();
            graphics.pose().translate(Math.round(x), Math.round(baseline) - above(line, face, size) * scale, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.text(minecraft.font, line.text(), 0, 0, argb, false);
            graphics.pose().popPose();
        });
    }

    /** How far under the point the game is given it puts the baseline. */
    private static float above(Line line, Face face, int size) {
        //? >=1.20.5
        return 7;
        //? else
        //~ // The top of the font is at the point, less three, and not its baseline.
        //~ return line.scale() != 0 ? 7 : available(size) * (face == Face.ICON ? 1 : 1984f / 2048) - 3;
        //? end
    }

    @Override
    public void rect(float x0, float y0, float x1, float y1, int argb) {
        waiting.add(() -> graphics.fill(Math.round(x0), Math.round(y0), Math.round(x1), Math.round(y1), argb));
    }

    @Override
    public void logo(float x, float y, float size, float opacity) {
        int pixels = Math.round(size);
        waiting.add(() -> {
            //? >=1.21.2
            graphics.blit(net.minecraft.client.renderer.RenderType::guiTextured, LOGO, Math.round(x), Math.round(y), 0, 0, pixels, pixels,
                    128, 128, 128, 128, Math.round(opacity * 255) << 24 | 0xFFFFFF);
            //? else
            //~ RenderSystem.enableBlend();
            //~ graphics.setColor(1, 1, 1, opacity);
            //~ graphics.blit(LOGO, Math.round(x), Math.round(y), pixels, pixels, 0, 0, 128, 128, 128, 128);
            //~ graphics.setColor(1, 1, 1, 1);
            //? end
        });
    }

    @Override
    public void clip(float x0, float y0, float x1, float y1) {
        waiting.add(() -> {
            Window window = minecraft.getWindow();
            graphics.flush();
            RenderSystem.enableScissor(Math.round(x0), window.getHeight() - Math.round(y1), Math.max(0, Math.round(x1) - Math.round(x0)),
                    Math.max(0, Math.round(y1) - Math.round(y0)));
        });
    }

    @Override
    public void unclip() {
        waiting.add(() -> {
            graphics.flush();
            RenderSystem.disableScissor();
        });
    }
}
