package net.kdt.pojavlaunch;

import java.util.ArrayDeque;

/**
 * The geometry of a 64×64 skin and the pixel operations of the skin editor.
 *
 * A line-for-line port of the desktop launcher's `src/shared/skinLayout.ts`, so
 * a skin edited on the phone and one edited on the computer behave the same:
 * the same faces, the same mirror mapping, the same fill bounds and the same
 * upgrade of old 64×32 skins. Pixels are ARGB ints, as Android keeps them.
 */
public final class PisanKusSkinLayout {
    private PisanKusSkinLayout() {}

    public static final int SIZE = 64;

    public static final int HEAD = 0, BODY = 1, RIGHT_ARM = 2, LEFT_ARM = 3, RIGHT_LEG = 4, LEFT_LEG = 5;
    public static final int PART_COUNT = 6;
    public static final int BASE = 0, OVERLAY = 1;

    public static final int TOP = 0, BOTTOM = 1, RIGHT = 2, FRONT = 3, LEFT = 4, BACK = 5;
    public static final int FACE_COUNT = 6;

    /** Texture origins, [part][layer] = {u, v}. */
    private static final int[][][] ORIGINS = {
            {{0, 0}, {32, 0}},
            {{16, 16}, {16, 32}},
            {{40, 16}, {40, 32}},
            {{32, 48}, {48, 48}},
            {{0, 16}, {0, 32}},
            {{16, 48}, {0, 48}}
    };

    private static final int[] MIRROR_PART = {HEAD, BODY, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG};
    private static final int[] MIRROR_FACE = {TOP, BOTTOM, LEFT, FRONT, RIGHT, BACK};

    /** A box of the model: one part on one layer. Sizes in skin pixels. */
    public static final class Box {
        public final int part, layer, width, height, depth, u, v;

        Box(int part, int layer, int width, int height, int depth, int u, int v) {
            this.part = part;
            this.layer = layer;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.u = u;
            this.v = v;
        }
    }

    /** A rectangle on the sheet. */
    public static final class Rect {
        public final int u, v, w, h;

        Rect(int u, int v, int w, int h) {
            this.u = u;
            this.v = v;
            this.w = w;
            this.h = h;
        }

        public boolean contains(int x, int y) {
            return x >= u && x < u + w && y >= v && y < v + h;
        }
    }

    public static final class Region {
        public final Box box;
        public final int face;
        public final Rect rect;

        Region(Box box, int face, Rect rect) {
            this.box = box;
            this.face = face;
            this.rect = rect;
        }
    }

    public static Box box(int part, int layer, boolean slim) {
        int w, h, d;
        switch (part) {
            case HEAD: w = 8; h = 8; d = 8; break;
            case BODY: w = 8; h = 12; d = 4; break;
            case RIGHT_ARM:
            case LEFT_ARM: w = slim ? 3 : 4; h = 12; d = 4; break;
            default: w = 4; h = 12; d = 4;
        }
        int[] origin = ORIGINS[part][layer];
        return new Box(part, layer, w, h, d, origin[0], origin[1]);
    }

    /** Standard Minecraft unwrap: four sides in a row, top and bottom above them. */
    public static Rect face(Box b, int face) {
        switch (face) {
            case TOP: return new Rect(b.u + b.depth, b.v, b.width, b.depth);
            case BOTTOM: return new Rect(b.u + b.depth + b.width, b.v, b.width, b.depth);
            case RIGHT: return new Rect(b.u, b.v + b.depth, b.depth, b.height);
            case FRONT: return new Rect(b.u + b.depth, b.v + b.depth, b.width, b.height);
            case LEFT: return new Rect(b.u + b.depth + b.width, b.v + b.depth, b.depth, b.height);
            default: return new Rect(b.u + b.depth + b.width + b.depth, b.v + b.depth, b.width, b.height);
        }
    }

    /** The face a texel belongs to, or null for the unused parts of the sheet. */
    public static Region regionAt(int x, int y, boolean slim) {
        for (int layer = BASE; layer <= OVERLAY; layer++) {
            for (int part = 0; part < PART_COUNT; part++) {
                Box b = box(part, layer, slim);
                for (int f = 0; f < FACE_COUNT; f++) {
                    Rect r = face(b, f);
                    if (r.contains(x, y)) return new Region(b, f, r);
                }
            }
        }
        return null;
    }

    /** The texel mirroring (x, y) across the model's centre line, or null. */
    public static int[] mirror(int x, int y, boolean slim) {
        Region region = regionAt(x, y, slim);
        if (region == null) return null;
        Box target = box(MIRROR_PART[region.box.part], region.box.layer, slim);
        Rect r = face(target, MIRROR_FACE[region.face]);
        int localX = x - region.rect.u;
        int localY = y - region.rect.v;
        return new int[]{r.u + r.w - 1 - localX, r.v + localY};
    }

    // ------------------------------------------------------------ pixels

    public static int get(int[] pixels, int x, int y) {
        return pixels[y * SIZE + x];
    }

    public static void set(int[] pixels, int x, int y, int color) {
        if (x < 0 || y < 0 || x >= SIZE || y >= SIZE) return;
        pixels[y * SIZE + x] = color;
    }

    private static boolean same(int a, int b) {
        // Fully transparent pixels are one colour whatever their RGB says.
        if ((a >>> 24) == 0 && (b >>> 24) == 0) return true;
        return a == b;
    }

    /** Fills the connected area of one colour around (x, y), never leaving {@code bounds}. */
    public static int floodFill(int[] pixels, int x, int y, int color, Rect bounds) {
        int target = get(pixels, x, y);
        if (same(target, color)) return 0;
        boolean[] seen = new boolean[SIZE * SIZE];
        ArrayDeque<int[]> stack = new ArrayDeque<>();
        stack.push(new int[]{x, y});
        int filled = 0;
        while (!stack.isEmpty()) {
            int[] p = stack.pop();
            int cx = p[0], cy = p[1];
            if (!bounds.contains(cx, cy)) continue;
            int key = cy * SIZE + cx;
            if (seen[key]) continue;
            seen[key] = true;
            if (!same(get(pixels, cx, cy), target)) continue;
            set(pixels, cx, cy, color);
            filled++;
            stack.push(new int[]{cx + 1, cy});
            stack.push(new int[]{cx - 1, cy});
            stack.push(new int[]{cx, cy + 1});
            stack.push(new int[]{cx, cy - 1});
        }
        return filled;
    }

    /** Lightens (amount > 0) or darkens (amount < 0) a colour, keeping its alpha. */
    public static int shade(int color, float amount) {
        int a = color >>> 24;
        int r = channel((color >> 16) & 255, amount);
        int g = channel((color >> 8) & 255, amount);
        int b = channel(color & 255, amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int channel(int c, float amount) {
        return Math.round(amount >= 0 ? c + (255 - c) * amount : c * (1 + amount));
    }

    // ---------------------------------------------------- legacy skins

    /**
     * Turns a 64×32 skin into the 64×64 layout as the game does: the left arm
     * and leg are the right ones mirrored, side faces swapped. {@code pixels}
     * must be 64×64 with the old sheet in its top half.
     */
    public static void upgradeLegacy(int[] pixels) {
        int[][] pairs = {{RIGHT_LEG, LEFT_LEG}, {RIGHT_ARM, LEFT_ARM}};
        for (int[] pair : pairs) {
            Box from = box(pair[0], BASE, false);
            Box to = box(pair[1], BASE, false);
            for (int f = 0; f < FACE_COUNT; f++) {
                Rect src = face(from, f);
                Rect dst = face(to, MIRROR_FACE[f]);
                for (int y = 0; y < src.h; y++) {
                    for (int x = 0; x < src.w; x++) {
                        set(pixels, dst.u + src.w - 1 - x, dst.v + y, get(pixels, src.u + x, src.v + y));
                    }
                }
            }
        }
    }

    /** A plain starting skin: skin-tone head and hands, a shirt and trousers. */
    public static int[] template(boolean slim) {
        int[] pixels = new int[SIZE * SIZE];
        int[] colors = {0xFFC8996F, 0xFF2FA3A3, 0xFFC8996F, 0xFFC8996F, 0xFF3C3F9C, 0xFF3C3F9C};
        for (int part = 0; part < PART_COUNT; part++) {
            Box b = box(part, BASE, slim);
            for (int f = 0; f < FACE_COUNT; f++) {
                Rect r = face(b, f);
                for (int y = r.v; y < r.v + r.h; y++) {
                    for (int x = r.u; x < r.u + r.w; x++) {
                        double hash = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453;
                        float wobble = (float) ((hash - Math.floor(hash) - 0.5) * 0.1);
                        set(pixels, x, y, shade(colors[part], wobble));
                    }
                }
            }
        }
        return pixels;
    }
}
