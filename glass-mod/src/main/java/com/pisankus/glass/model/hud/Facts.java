package com.pisankus.glass.model.hud;

import java.util.List;

/** What the HUD wants to know about the game. Only asked while the player is in a world. */
public interface Facts {
    /** A piece of armour or what is in the hand. {@code max} is 0 for what does not wear out. */
    record Piece(Object stack, int count, int left, int max) {
    }

    /** {@code ticks} is negative for one that does not end. */
    record Effect(Object icon, String name, int level, int ticks, boolean good) {
    }

    /** A key by what it does. */
    enum Key { FORWARD, BACK, LEFT, RIGHT, JUMP, SNEAK, SPRINT, ATTACK, USE }

    int fps();

    /** In milliseconds, or -1 where there is no server. */
    int ping();

    /** The address, or null when playing alone. */
    String server();

    int players();

    double x();

    double y();

    double z();

    /** 0 is south and 90 is west, as in the game. */
    float yaw();

    float pitch();

    String biome();

    /** Without a namespace: "overworld", "the_nether", "the_end". */
    String dimension();

    long day();

    /** Head, chest, legs and feet; a missing piece is null. */
    List<Piece> armor();

    /** Main hand and off hand; an empty one is null. */
    List<Piece> hands();

    List<Effect> effects();

    /** How many of an item the player carries. "potion" counts healing potions only. */
    int count(String item);

    /** The item itself, to draw it, or null when this version does not have it. */
    Object item(String id);

    /** The 27 places above the hotbar; an empty one is null. */
    List<Piece> inventory();

    boolean down(Key key);

    String keyName(Key key);

    boolean sprinting();

    boolean sneaking();

    int level();

    /** From 0 to 1, how far the next level is. */
    float progress();

    float saturation();

    /** From 0 to 1, how far the weapon has recovered. */
    float strength();

    int light();

    List<String> packs();

    int entities();
}
