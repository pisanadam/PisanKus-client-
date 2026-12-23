package com.pisankus.glass.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Crosshairs to start from, drawn on the same fifteen by fifteen squares the player draws on. */
public final class Crosshairs {
    public static final int SIZE = 15;

    /**
     * Only the corner from the middle outwards is written down, eight by eight and beginning with the middle itself; the
     * rest mirrors it. {@code #} is white, {@code o} the black that keeps a crosshair visible in front of the sky.
     */
    private static final String[][] CORNERS = {
            // Plus
            {"#####", "#", "#", "#", "#"},
            // Small plus
            {"###", "#", "#"},
            // Plus with a gap
            {"..####", "", "#", "#", "#", "#"},
            // Gap and dot
            {"#..###", "", "", "#", "#", "#"},
            // Dot
            {"##", "##"},
            // Single point with a black edge
            {"#o", "oo"},
            // Plus with a black edge
            {"####o", "#oooo", "#o", "#o", "oo"},
            // Circle
            {".....#", ".....#", ".....#", "....#", "...#", "###"},
            // Circle and dot
            {"#....#", ".....#", ".....#", "....#", "...#", "###"},
            // Cross
            {"", ".", "..#", "...#", "....#"},
            // Corners
            {"", "", "", "", ".....#", "....##"},
            // Diamond
            {"....#", "...#", "..#", ".#", "#"},
    };

    public static List<int[]> presets() {
        List<int[]> presets = new ArrayList<>();
        for (String[] corner : CORNERS) {
            int[] pixels = new int[SIZE * SIZE];
            int middle = SIZE / 2;
            for (int y = 0; y < corner.length; y++) {
                for (int x = 0; x < corner[y].length(); x++) {
                    char mark = corner[y].charAt(x);
                    if (mark == '.') continue;
                    int colour = mark == 'o' ? 0xFF000000 : 0xFFFFFFFF;
                    for (int side : new int[]{-1, 1}) {
                        for (int end : new int[]{-1, 1}) pixels[(middle + y * end) * SIZE + middle + x * side] = colour;
                    }
                }
            }
            presets.add(pixels);
        }
        return presets;
    }

    /** Whether a drawing has more to it than white. */
    public static boolean coloured(int[] pixels) {
        return Arrays.stream(pixels).anyMatch(pixel -> pixel != 0 && (pixel & 0xFFFFFF) != 0xFFFFFF);
    }

    /** How a square looks in front of {@code behind}, by the same sum as the game's own crosshair. */
    public static int shown(int pixel, int behind, boolean inverted) {
        int result = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int part = pixel >> shift & 255;
            int back = behind >> shift & 255;
            if (inverted) part = (part * (255 - back) + back * (255 - part)) / 255;
            result = result << 8 | part;
        }
        return result;
    }

    private Crosshairs() {
    }
}
