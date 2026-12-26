package com.pisankus.glass.model.hud;

/** Draws the HUD, in the units of the game's own interface. */
public interface Pen {
    int width();

    int height();

    int measure(String text);

    void text(String text, float x, float y, int argb, boolean shadow);

    /** A rectangle on whole window pixels, with round corners when {@code radius} is not 0. */
    void panel(float x, float y, float w, float h, float radius, int argb);

    /** An item of 16 by 16. {@code note} stands in its corner; null leaves the game's own count and wear away. */
    void item(Object stack, float x, float y, String note);

    /** The picture of an effect, 18 by 18. */
    void effect(Object effect, float x, float y);

    /** What comes until {@link #pop} is drawn from there, and that much larger. */
    void push(float x, float y, float scale);

    void pop();
}
