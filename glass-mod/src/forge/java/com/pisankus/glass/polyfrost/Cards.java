package com.pisankus.glass.polyfrost;

import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import com.pisankus.glass.ui.Icon;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Where the cards of the pack's mods go and what they look like. */
final class Cards {
    static final int HUD = 0;
    static final int VIEW = 1;
    static final int GENERAL = 2;

    /** OneConfig does not tell what changes the picture from what does not. */
    private static final Set<String> NOT_SEEN = Set.of("Chatting", "CrashPatch", "Patcher Sounds", "PolySprint", "PolyPatcher");

    /** What a PvP player looks for first. The versions do not have all of the same mods. */
    static final List<String> FEATURED = List.of("polyblur", "cps", "polycrosshair", "particlechange", "overflowanimations", "hitbox",
            "polysprint", "armourhud", "reach", "combo", "fps", "epic_zoomer", "zume", "damagetint", "overflowparticles", "polytime",
            "colorsaturation", "nametags", "scoreboard", "tablist", "glintcolorizer", "weather_changer", "polypatcher");
    private static final Map<String, String> ICONS = Map.ofEntries(
            Map.entry("armourhud", Icon.SHIELD), Map.entry("bedwars_resource", Icon.BED), Map.entry("biome", Icon.MAP_PIN),
            Map.entry("block_above", Icon.RULER), Map.entry("block_place_count", Icon.BOX), Map.entry("c_counter", Icon.LAYERS),
            Map.entry("clock", Icon.CLOCK), Map.entry("combo", Icon.SWORDS), Map.entry("coordinates", Icon.MAP_PIN),
            Map.entry("cps", Icon.CLICK), Map.entry("custom_images", Icon.IMAGE), Map.entry("custom_texts", Icon.TYPE),
            Map.entry("day", Icon.CALENDAR), Map.entry("direction", Icon.COMPASS), Map.entry("e_counter", Icon.USERS),
            Map.entry("fps", Icon.GAUGE), Map.entry("game_mode", Icon.GAMEPAD), Map.entry("game_type", Icon.GAMEPAD),
            Map.entry("height_limit", Icon.RULER), Map.entry("held_item_lore", Icon.SCROLL), Map.entry("in_game_time", Icon.SUN_MOON),
            Map.entry("inventory", Icon.BACKPACK), Map.entry("irl_date", Icon.CALENDAR), Map.entry("irl_time", Icon.CLOCK),
            Map.entry("map", Icon.MAP_PIN), Map.entry("map_type", Icon.MAP_PIN), Map.entry("memory", Icon.MEMORY),
            Map.entry("ping", Icon.SIGNAL), Map.entry("pitch", Icon.RULER), Map.entry("player_preview", Icon.USER),
            Map.entry("playtime", Icon.TIMER), Map.entry("reach", Icon.RULER), Map.entry("resource_pack", Icon.PACKAGE),
            Map.entry("saturation", Icon.HEART), Map.entry("server_ip", Icon.SERVER), Map.entry("speed", Icon.FOOTPRINTS),
            Map.entry("tps", Icon.ACTIVITY), Map.entry("yaw", Icon.COMPASS), Map.entry("action_bar", Icon.CAPTIONS),
            Map.entry("air", Icon.DROPLETS), Map.entry("armor", Icon.SHIELD), Map.entry("boss_bar", Icon.SKULL),
            Map.entry("experience", Icon.STAR), Map.entry("health", Icon.HEART), Map.entry("held_item_tooltip", Icon.TAG),
            Map.entry("hotbar", Icon.LIST), Map.entry("hunger", Icon.FLAME), Map.entry("scoreboard", Icon.TROPHY),
            Map.entry("scrollable_tooltip", Icon.SCROLL), Map.entry("tablist", Icon.USERS), Map.entry("title", Icon.TYPE),
            Map.entry("polycrosshair", Icon.CROSSHAIR), Map.entry("weather_changer", Icon.RAIN), Map.entry("damagetint", Icon.PALETTE),
            Map.entry("colorsaturation", Icon.DROPLETS), Map.entry("glintcolorizer", Icon.SPARKLES), Map.entry("hitbox", Icon.BOX),
            Map.entry("nametags", Icon.TAG), Map.entry("overflowanimations", Icon.SWORD), Map.entry("overflowparticles", Icon.SPARKLES),
            Map.entry("polyblur", Icon.WIND), Map.entry("polysprint", Icon.FOOTPRINTS), Map.entry("polytime", Icon.SUN_MOON),
            Map.entry("chatting", Icon.CHAT), Map.entry("crashpatch", Icon.BUG), Map.entry("patcher_sounds", Icon.VOLUME),
            Map.entry("polypatcher", Icon.ZAP), Map.entry("3dskinlayers", Icon.LAYERS), Map.entry("epic_zoomer", Icon.ZOOM),
            Map.entry("zume", Icon.ZOOM), Map.entry("minecraft_forge", Icon.SETTINGS), Map.entry("serverlist_buffer_fixer", Icon.SERVER),
            Map.entry("appleskin", Icon.HEART), Map.entry("foamfix", Icon.MEMORY), Map.entry("gnetum", Icon.GAUGE),
            Map.entry("raw_input", Icon.POINTER), Map.entry("vanillafix", Icon.BUG));

    static int section(Mod mod) {
        if (mod.modType == ModType.HUD) return HUD;
        return mod.modType == ModType.THIRD_PARTY || NOT_SEEN.contains(mod.name) ? GENERAL : VIEW;
    }

    static String icon(String id, String standard) {
        return ICONS.getOrDefault(id, standard);
    }

    private Cards() {
    }
}
