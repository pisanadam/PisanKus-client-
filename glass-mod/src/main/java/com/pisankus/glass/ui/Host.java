package com.pisankus.glass.ui;

/** What the menu asks of the game around it. */
public interface Host {
    void close();

    void editHud();

    /** Where the settings belong to another mod: that mod's own screen, for one of its categories or for everything. */
    default void openOriginal(Object category) {
    }

    void click();

    void typing(boolean active);

    String clipboard();

    /** Window pixels per unit of the game's own interface. */
    float guiScale();

    /** Whether a finger does the pointing: everything is larger then, and dragging the page scrolls it. */
    boolean touch();
}
