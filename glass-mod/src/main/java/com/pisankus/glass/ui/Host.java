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
}
