package com.pisankus.glass.model;

/** How the glass itself looks. The player sets it on the menu's own card. */
public interface Look {
    int accent();

    /** Blur behind the glass, in design units. */
    float blur();

    /** ARGB laid over what the glass shows. */
    int tint();

    /** 0 is frosted, 1 is as clear as a window. */
    float clearness();
}
