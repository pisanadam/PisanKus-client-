package com.pisankus.glass.model;

import com.pisankus.glass.ui.Icon;

import java.util.ArrayList;
import java.util.List;

/** Everything the client changes about the game, apart from the HUD. The game's side of each asks here whether it is on. */
public final class Features {
    private static final List<Feature> PVP = new ArrayList<>();
    private static final List<Feature> VIEW = new ArrayList<>();
    private static final List<Feature> WORLD = new ArrayList<>();
    private static final List<Feature> TALK = new ArrayList<>();

    // --- Fights ---

    public static final Crosshair CROSSHAIR = add(PVP, new Crosshair());

    public static final Feature SPRINT = add(PVP, new Feature("autosprint", Icon.FOOTPRINTS));

    public static final Feature SNEAK = add(PVP, new Feature("autosneak", Icon.FEATHER));

    public static final HitColor HIT_COLOR = add(PVP, new HitColor());

    public static final class HitColor extends Feature {
        /** The more solid, the more of the player it covers. */
        public final Value.Ink color = ink("color", 0x80FF2020);

        HitColor() {
            super("hitcolor", Icon.PALETTE);
        }
    }

    public static final Feature HITBOXES = add(PVP, new Feature("hitboxes", Icon.BOX));

    public static final HurtCam HURT_CAM = add(PVP, new HurtCam());

    public static final class HurtCam extends Feature {
        public final Value.Number strength = number("strength", 0, 0, 1, 0.05, "%");

        HurtCam() {
            super("hurtcam", Icon.CAMERA);
        }
    }

    public static final Low FIRE = add(PVP, new Low("lowfire", Icon.FLAME, 0.3, 0.5));
    public static final Low SHIELD = add(PVP, new Low("lowshield", Icon.SHIELD, 0.25, 0.6));

    public static final class Low extends Feature {
        public final Value.Number by;

        Low(String id, String icon, double standard, double most) {
            super(id, icon);
            by = number("by", standard, 0.05, most, 0.05, "");
        }
    }

    public static final Feature STILL_FOV = add(PVP, new Feature("stillfov", Icon.APERTURE));

    // --- The picture ---

    public static final Zoom ZOOM = add(VIEW, new Zoom());

    public static final class Zoom extends Feature {
        public final Value.Number times = number("times", 4, 1.5, 20, 0.5, "x");
        public final Value.Flag scroll = flag("scroll", true);
        public final Value.Flag smooth = flag("smooth", true);
        public final Value.Flag slow = flag("slow", true);
        public final Value.Flag cinema = flag("cinema", false);
        public final Value.Pick mode = pick("mode", "hold", "toggle");

        Zoom() {
            super("zoom", Icon.ZOOM, true);
        }
    }

    public static final Freelook FREELOOK = add(VIEW, new Freelook());

    public static final class Freelook extends Feature {
        public final Value.Pick mode = pick("mode", "hold", "toggle");
        public final Value.Pick from = pick("from", "back", "front");

        Freelook() {
            super("freelook", Icon.ROTATE);
        }
    }

    public static final Feature BRIGHT = add(VIEW, new Feature("fullbright", Icon.LIGHT));

    public static final Bob BOB = add(VIEW, new Bob());

    public static final class Bob extends Feature {
        public final Value.Pick what = pick("what", "world", "hand");

        Bob() {
            super("bob", Icon.FOOTPRINTS);
        }
    }

    public static final Overlays OVERLAYS = add(VIEW, new Overlays());

    public static final class Overlays extends Feature {
        public final Value.Flag vignette = flag("vignette", true);
        public final Value.Flag pumpkin = flag("pumpkin", true);
        public final Value.Flag frost = flag("frost", true);
        public final Value.Flag portal = flag("portal", false);

        Overlays() {
            super("overlays", Icon.EYE);
        }
    }

    public static final Outline OUTLINE = add(VIEW, new Outline());

    public static final class Outline extends Feature {
        public final Value.Ink color = ink("color", 0xFF14B8B8);

        Outline() {
            super("outline", Icon.BOX);
        }
    }

    public static final Feature TOOLTIP = add(VIEW, new Feature("tooltip", Icon.SCROLL));

    public static final Feature BORDERS = add(VIEW, new Feature("borders", Icon.GRID));

    public static final Feature HIDE_EFFECTS = add(VIEW, new Feature("hideeffects", Icon.FLASK));

    public static final Loading LOADING = add(VIEW, new Loading());

    public static final class Loading extends Feature {
        public final Value.Ink color = ink("color", 0xFF0B1418);

        Loading() {
            super("loading", Icon.IMAGE);
        }
    }

    // --- The world ---

    public static final Time TIME = add(WORLD, new Time());

    public static final class Time extends Feature {
        public final Value.Number hour = number("hour", 12, 0, 24, 0.5, "");

        Time() {
            super("time", Icon.SUN_MOON);
        }

        /** In the game's ticks, whose day begins at six. */
        public long ticks() {
            return Math.floorMod(Math.round((hour.get() - 6) * 1000), 24000L);
        }
    }

    public static final Weather WEATHER = add(WORLD, new Weather());

    public static final class Weather extends Feature {
        public final Value.Pick what = pick("what", "clear", "rain");

        Weather() {
            super("weather", Icon.RAIN);
        }
    }

    public static final Tnt TNT = add(WORLD, new Tnt());

    public static final class Tnt extends Feature {
        public final Value.Flag tint = flag("tint", true);

        Tnt() {
            super("tnt", Icon.BOMB);
        }
    }

    public static final Marks MARKS = add(WORLD, new Marks());

    public static final class Marks extends Feature {
        public final Value.Ink color = ink("color", 0xFF14B8B8);
        public final Value.Flag death = flag("death", true);
        public final Value.Flag away = flag("away", true);

        Marks() {
            super("marks", Icon.MAP_PIN);
            button("clear", Waypoints::clear);
        }
    }

    public static final Feature BEAMS = add(WORLD, new Feature("beams", Icon.ZAP));

    public static final Particles PARTICLES = add(WORLD, new Particles());

    /** How many particles there are at all. */
    public static final class Particles extends Feature {
        public final Value.Number share = number("share", 1, 0, 1, 0.05, "%");
        public final Value.Number crits = number("crits", 1, 1, 6, 1, "x");

        Particles() {
            super("particles", Icon.SPARKLES);
        }
    }

    // --- Talking ---

    public static final Nick NICK = add(TALK, new Nick());

    public static final class Nick extends Feature {
        public final Value.Text name = text("name", "Pisan");

        Nick() {
            super("nick", Icon.EYE);
        }
    }

    public static final Feature OWN_TAG = add(TALK, new Feature("owntag", Icon.TAG));

    public static final Feature STAMPS = add(TALK, new Feature("stamps", Icon.CLOCK));

    public static final Feature HIDE_CHAT = add(TALK, new Feature("hidechat", Icon.MESSAGE_OFF));

    public static final Gg GG = add(TALK, new Gg());

    public static final class Gg extends Feature {
        public final Value.Text words = text("words", "gg");
        public final Value.Number wait = number("wait", 1, 0, 5, 0.5, " s");

        Gg() {
            super("autogg", Icon.TROPHY);
        }
    }

    public static final Quick QUICK = add(TALK, new Quick());

    /** Messages with a key each, see Keys. */
    public static final class Quick extends Feature {
        public final Value.Text first = text("first", "gg");
        public final Value.Text second = text("second", "gl hf");
        public final Value.Text third = text("third", "/hub");

        Quick() {
            super("quick", Icon.CHAT);
        }
    }

    public static final Feature SHOTS = add(TALK, new Feature("shots", Icon.CAMERA, true));

    /** Only for versions that Natural Motion Blur, which the pack has for this, does not run on. Set before the menu opens. */
    public static boolean ownBlur;
    public static final Blur BLUR = new Blur();

    public static final class Blur extends Feature {
        public final Value.Number strength = number("strength", 0.6, 0.1, 1, 0.05, "%");

        Blur() {
            super("motionblur", Icon.WIND);
        }
    }

    private static <F extends Feature> F add(List<Feature> group, F feature) {
        group.add(feature);
        return feature;
    }

    static List<Module> cards(List<Feature> group) {
        List<Module> cards = new ArrayList<>();
        for (Feature feature : group) cards.add(feature.module());
        return cards;
    }

    static List<Feature> pvp() {
        return PVP;
    }

    static List<Feature> view() {
        return VIEW;
    }

    static List<Feature> world() {
        return WORLD;
    }

    static List<Feature> talk() {
        return TALK;
    }

    private Features() {
    }
}
