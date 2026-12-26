package com.pisankus.glass.mc;

import com.pisankus.glass.model.hud.Pen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Draws the HUD through the game's own interface. Everything ends up on whole window pixels, so that nothing is blurred. */
public final class GamePen implements Pen {
    private final Minecraft minecraft = Minecraft.getInstance();
    private final List<float[]> before = new ArrayList<>();
    private GuiGraphicsExtractor graphics;
    private float gui = 1;
    /** Where drawing starts and how large it is, in window pixels. */
    private float x;
    private float y;
    private float scale;

    public GamePen on(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
        gui = (float) minecraft.getWindow().getGuiScale();
        before.clear();
        x = 0;
        y = 0;
        scale = gui;
        return this;
    }

    @Override
    public int width() {
        return minecraft.getWindow().getGuiScaledWidth();
    }

    @Override
    public int height() {
        return minecraft.getWindow().getGuiScaledHeight();
    }

    @Override
    public int measure(String text) {
        return minecraft.font.width(text);
    }

    @Override
    public void push(float x, float y, float scale) {
        before.add(new float[]{this.x, this.y, this.scale});
        this.x += x * this.scale;
        this.y += y * this.scale;
        this.scale *= scale;
    }

    @Override
    public void pop() {
        float[] last = before.remove(before.size() - 1);
        x = last[0];
        y = last[1];
        scale = last[2];
    }

    /** What the game draws until {@link #back} starts there, given in window pixels, and is that much larger. */
    private void there(float x, float y, float scale) {
        //? >=1.21.6
        graphics.pose().pushMatrix();
        graphics.pose().scale(1 / gui, 1 / gui);
        graphics.pose().translate(Math.round(x), Math.round(y));
        graphics.pose().scale(scale, scale);
        //? else
        //~ pose().pushPose();
        //~ pose().scale(1 / gui, 1 / gui, 1);
        //~ pose().translate(Math.round(x), Math.round(y), 0);
        //~ pose().scale(scale, scale, 1);
        //? end
    }

    private void back() {
        //? >=1.21.6
        graphics.pose().popMatrix();
        //? else
        //~ pose().popPose();
        //? end
    }

    //? >=1.21.6
    //? or >=1.20
    //~ private com.mojang.blaze3d.vertex.PoseStack pose() {
    //~     return graphics.pose();
    //~ }
    //? else
    //~ private com.mojang.blaze3d.vertex.PoseStack pose() {
    //~     return graphics;
    //~ }
    //? end

    @Override
    public void text(String text, float x, float y, int argb, boolean shadow) {
        // The game takes a colour that is almost clear for one without an opacity, and draws it solid.
        if (argb >>> 24 < 4 || text.isEmpty()) return;
        there(this.x + x * scale, this.y + y * scale, scale);
        //? >=1.20
        graphics.text(minecraft.font, text, 0, 0, argb, shadow);
        //? else
        //~ if (shadow) minecraft.font.drawShadow(graphics, text, 0, 0, argb);
        //~ else minecraft.font.draw(graphics, text, 0, 0, argb);
        //? end
        back();
    }

    @Override
    public void panel(float x, float y, float w, float h, float radius, int argb) {
        if (argb >>> 24 == 0) return;
        int x0 = Math.round(this.x + x * scale);
        int y0 = Math.round(this.y + y * scale);
        int x1 = Math.max(x0 + 1, Math.round(this.x + (x + w) * scale));
        int y1 = Math.max(y0 + 1, Math.round(this.y + (y + h) * scale));
        int round = Math.min(Math.round(radius * scale), Math.min(x1 - x0, y1 - y0) / 2);
        there(0, 0, 1);
        if (round < 2) {
            fill(x0, y0, x1, y1, argb);
        } else {
            fill(x0, y0 + round, x1, y1 - round, argb);
            // Rows that begin at the same place go together; there are only a few different ones in a small corner.
            int from = 0;
            int inset = inset(round, 0);
            for (int row = 1; row <= round; row++) {
                int next = row == round ? -1 : inset(round, row);
                if (next == inset) continue;
                fill(x0 + inset, y0 + from, x1 - inset, y0 + row, argb);
                fill(x0 + inset, y1 - row, x1 - inset, y1 - from, argb);
                from = row;
                inset = next;
            }
        }
        back();
    }

    private static int inset(int round, int row) {
        double up = round - row - 0.5;
        return (int) Math.round(round - Math.sqrt(round * round - up * up));
    }

    private void fill(int x0, int y0, int x1, int y1, int argb) {
        //? >=1.20
        graphics.fill(x0, y0, x1, y1, argb);
        //? else
        //~ net.minecraft.client.gui.GuiComponent.fill(graphics, x0, y0, x1, y1, argb);
        //? end
    }

    @Override
    public void item(Object stack, float x, float y, String note) {
        if (!(stack instanceof ItemStack item) || item.isEmpty()) return;
        float left = this.x + x * scale;
        float top = this.y + y * scale;
        //? >=1.20
        there(left, top, scale);
        graphics.item(item, 0, 0);
        graphics.itemDecorations(minecraft.font, item, 0, 0, note);
        back();
        //? else
        //~ com.mojang.blaze3d.systems.RenderSystem.pushMatrix();
        //~ com.mojang.blaze3d.systems.RenderSystem.scalef(1 / gui, 1 / gui, 1);
        //~ com.mojang.blaze3d.systems.RenderSystem.translatef(Math.round(left), Math.round(top), 0);
        //~ com.mojang.blaze3d.systems.RenderSystem.scalef(scale, scale, 1);
        //~ minecraft.getItemRenderer().renderAndDecorateItem(item, 0, 0);
        //~ minecraft.getItemRenderer().renderGuiItemDecorations(minecraft.font, item, 0, 0, note);
        //~ com.mojang.blaze3d.systems.RenderSystem.popMatrix();
        //~ com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        //~ com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        //? end
    }

    @Override
    public void effect(Object effect, float x, float y) {
        if (!(effect instanceof MobEffectInstance known)) return;
        there(this.x + x * scale, this.y + y * scale, scale);
        //? >=1.21.6
        graphics.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                net.minecraft.client.gui.Hud.getMobEffectSprite(known.getEffect()), 0, 0, 18, 18);
        //? else
        //~ var sprite = minecraft.getMobEffectTextures().get(known.getEffect());
        //? >=1.21.2
        //~ graphics.blitSprite(net.minecraft.client.renderer.RenderType::guiTextured, sprite, 0, 0, 18, 18);
        //? or >=1.20
        //~ graphics.blit(0, 0, 0, 18, 18, sprite);
        //? else
        //~ minecraft.getTextureManager().bind(sprite.atlas().location());
        //~ com.mojang.blaze3d.systems.RenderSystem.color4f(1, 1, 1, 1);
        //~ net.minecraft.client.gui.GuiComponent.blit(graphics, 0, 0, 0, 18, 18, sprite);
        //? end
        //? end
        back();
    }
}
