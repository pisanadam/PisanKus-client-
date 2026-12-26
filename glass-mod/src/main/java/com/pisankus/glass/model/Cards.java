package com.pisankus.glass.model;

import com.pisankus.glass.model.hud.Hud;
import com.pisankus.glass.model.hud.HudElement;
import com.pisankus.glass.ui.Icon;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The menu's sidebar and what is behind each of its entries. */
public final class Cards {
    private static final List<String> FEATURED = List.of("keystrokes", "crosshair", "cps", "motionblur", "zoom", "hitcolor", "particlechange", "sound.crit",
            "reach", "combo", "armor", "potions", "fps", "ping", "autosprint", "freelook", "fullbright", "lowfire", "lowshield", "hurtcam", "time");
    /** Parts of the HUD that belong to a fight. */
    private static final List<String> FIGHT = List.of("keystrokes", "cps", "reach", "combo", "armor", "potions", "counter", "strength", "saturation", "sprint");

    public static List<Section> sections(MenuLook look) {
        List<Module> fight = Features.cards(Features.pvp());
        List<Module> hud = new ArrayList<>();
        List<Module> screen = new ArrayList<>();
        for (HudElement element : Hud.ALL) (element.belongsToGame() ? screen : FIGHT.contains(element.id) ? fight : hud).add(element.module());
        List<Module> view = Features.cards(Features.view());
        Module blur = MotionBlur.module();
        if (blur == null && Features.ownBlur) blur = Features.BLUR.module();
        if (blur != null) view.add(0, blur);
        List<Module> world = Features.cards(Features.world());
        world.add(EffectCards.particles());
        List<Module> talk = Features.cards(Features.talk());
        List<Module> sounds = EffectCards.sounds();

        List<Module> all = new ArrayList<>();
        for (List<Module> part : List.of(fight, hud, view, world, talk, sounds)) all.addAll(part);
        List<Module> featured = new ArrayList<>(FEATURED.stream()
                .map(id -> all.stream().filter(module -> module.id.equals(id)).findFirst().orElse(null))
                .filter(Objects::nonNull).toList());

        List<Section> sections = new ArrayList<>();
        section(sections, "featured", Icon.SPARKLES, featured);
        section(sections, "pvp", Icon.SWORDS, fight);
        section(sections, "hud", Icon.GAUGE, hud);
        section(sections, "screen", Icon.MONITOR, screen);
        section(sections, "view", Icon.EYE, view);
        section(sections, "world", Icon.SUN_MOON, world);
        section(sections, "sounds", Icon.VOLUME, sounds);
        section(sections, "talk", Icon.CHAT, talk);
        section(sections, "general", Icon.SETTINGS, new ArrayList<>(List.of(look.module())));
        return sections;
    }

    private static void section(List<Section> sections, String id, String icon, List<Module> modules) {
        if (!modules.isEmpty()) sections.add(new Section(id, Lang.get("pisankus.glass.section." + id), icon, modules));
    }

    private Cards() {
    }
}
