package com.pisankus.glass.ui;

/** What is drawn over the glass: text, icons and hairlines. All coordinates are window pixels. */
public interface Canvas {
    enum Face { MEDIUM, SEMIBOLD, ICON }

    int width();

    int height();

    float measure(String text, Face face, int size);

    void text(String text, Face face, int size, float x, float baseline, int argb);

    void rect(float x0, float y0, float x1, float y1, int argb);

    void logo(float x, float y, float size, float opacity);

    void clip(float x0, float y0, float x1, float y1);

    void unclip();
}
