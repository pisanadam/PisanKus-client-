package com.pisankus.glass.ui;

/** What the menu asks of the game around it. */
public interface Host {
    void close();

    void editHud();

    /** AxolotlClient's own screen for a category, or for everything when the category is null. */
    void openOriginal(Object category);

    void click();

    void typing(boolean active);

    String clipboard();

    /** Window pixels per unit of the game's own interface. */
    float guiScale();

    /** Whether a finger does the pointing: everything is larger then, and dragging the page scrolls it. */
    boolean touch();
}
