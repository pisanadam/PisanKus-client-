package com.pisankus.glass.axolotl;

import com.pisankus.glass.model.EffectCards;
import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.MenuLook;
import com.pisankus.glass.model.Module;
import com.pisankus.glass.model.MotionBlur;
import com.pisankus.glass.model.Section;
import com.pisankus.glass.model.Setting;
import com.pisankus.glass.ui.Host;
import com.pisankus.glass.ui.Icon;
//? axolotl>=3.1.3
import io.github.axolotlclient.AxolotlClientCommon;
//? else
//~ import io.github.axolotlclient.AxolotlClient;
//? end
//? axolotl>=3.1
import io.github.axolotlclient.AxolotlClientConfig.api.manager.ConfigManager;
//? else
//~ import io.github.axolotlclient.AxolotlClientConfig.AxolotlClientConfigManager;
//? end
import io.github.axolotlclient.AxolotlClientConfig.api.options.Option;
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Turns AxolotlClient's option tree into the menu's cards. The tree is walked as it is, so options a later version adds
 * show up by themselves; only icons, groups and the picks on the first page are written down here.
 */
public final class AxolotlSource {
    private static final List<String> FEATURED = List.of("motionblur", "motionBlur", "keystrokehud", "cpshud", "crosshairhud", "particlechange", "particles",
            "zoom", "hitColor", "reachhud", "combohud", "fpshud", "pinghud", "armorhud", "potionshud", "togglesprint", "freelook",
            "timeChanger", "fullBright", "blockOutlines", "lowFire", "lowShield", "noHurtCam");

    /**
     * Left to AxolotlClient's own screens: its accounts and its social network need their sign-in and consent dialogs,
     * and its motion blur makes 26.3 drop the connection, which is why the pack brings another one.
     */
    private static final Set<String> HIDDEN = Set.of("auth", "api.category", "storedOptions");

    /** A colour and the switch that belongs to it share one card. */
    private static final Map<String, String> COMPANIONS = Map.of("hit_color_on_armor", "hitColor",
            "loadingBgColor", "custom_loading_bg_color");

    /** The particles a fight is made of come before the hundred others. */
    private static final List<String> FIGHT = List.of("Crit", "Enchanted Hit", "Damage Indicator", "Sweep Attack", "Totem Of Undying");

    /** The crosshair's page opens with what players come for: drawing one, its size, shape and colour. */
    private static final List<String> CROSSHAIR = List.of("customTextureGraphics", "scale", "crosshair_type", "defaultcolor",
            "entitycolor", "blockcolor", "applyBlend");

    private static final Map<String, String> ICONS = Map.ofEntries(
            Map.entry("keystrokehud", Icon.KEYBOARD), Map.entry("cpshud", Icon.CLICK), Map.entry("fpshud", Icon.GAUGE),
            Map.entry("pinghud", Icon.SIGNAL), Map.entry("reachhud", Icon.RULER), Map.entry("combohud", Icon.SWORDS),
            Map.entry("crosshairhud", Icon.CROSSHAIR), Map.entry("armorhud", Icon.SHIELD), Map.entry("potionshud", Icon.FLASK),
            Map.entry("togglesprint", Icon.FOOTPRINTS), Map.entry("iphud", Icon.SERVER), Map.entry("iconhud", Icon.IMAGE),
            Map.entry("speedhud", Icon.ACTIVITY), Map.entry("coordshud", Icon.MAP_PIN), Map.entry("arrowhud", Icon.ARROW),
            Map.entry("itemupdatehud", Icon.PACKAGE), Map.entry("irltimehud", Icon.CLOCK), Map.entry("memoryhud", Icon.MEMORY),
            Map.entry("playercounthud", Icon.USERS), Map.entry("compasshud", Icon.COMPASS), Map.entry("tpshud", Icon.TIMER),
            Map.entry("mousemovementhud", Icon.POINTER), Map.entry("daycounterhud", Icon.CALENDAR),
            Map.entry("inventoryhud", Icon.BACKPACK), Map.entry("xphud", Icon.STAR), Map.entry("tab_overlay_hud", Icon.LIST),
            Map.entry("subtitleshud", Icon.CAPTIONS), Map.entry("actionbarhud", Icon.MESSAGE), Map.entry("bossbarhud", Icon.HEART),
            Map.entry("debugcountershud", Icon.BUG), Map.entry("hotbarhud", Icon.GRID), Map.entry("scoreboardhud", Icon.TROPHY),
            Map.entry("packdisplayhud", Icon.LAYERS), Map.entry("playerhud", Icon.USER), Map.entry("hud", Icon.SLIDERS),
            Map.entry("motionBlur", Icon.WIND), Map.entry("menublur", Icon.LAYERS), Map.entry("blockOutlines", Icon.BOX), Map.entry("nametagOptions", Icon.TAG), Map.entry("timeChanger", Icon.SUN_MOON),
            Map.entry("scrollableTooltips", Icon.SCROLL), Map.entry("particles", Icon.SPARKLES), Map.entry("beams", Icon.LIGHT),
            Map.entry("tnttime", Icon.BOMB), Map.entry("zoom", Icon.ZOOM), Map.entry("dynamicFov", Icon.APERTURE),
            Map.entry("fullBright", Icon.LIGHT), Map.entry("removeVignette", Icon.APERTURE), Map.entry("lowFire", Icon.FLAME),
            Map.entry("minimalViewBob", Icon.FOOTPRINTS), Map.entry("noHurtCam", Icon.CAMERA), Map.entry("noRain", Icon.RAIN),
            Map.entry("hide_chat", Icon.MESSAGE_OFF), Map.entry("hitColor", Icon.PALETTE), Map.entry("lowShield", Icon.SHIELD),
            Map.entry("freelook", Icon.ROTATE), Map.entry("rpc", Icon.GAMEPAD), Map.entry("general", Icon.SLIDERS),
            Map.entry("screenshotUtils", Icon.CAMERA), Map.entry("levelhead", Icon.BADGE), Map.entry("autogg", Icon.CHAT),
            Map.entry("autotip", Icon.HEART), Map.entry("nickhider", Icon.EYE), Map.entry("autoboop", Icon.ZAP),
            Map.entry("skyblock", Icon.BOX), Map.entry("bedwars", Icon.BED));

    private final Host host;
    private final AxolotlOptions options;
    private final Set<String> skipped;

    private AxolotlSource(Host host) {
        this.host = host;
        options = new AxolotlOptions(host);
        skipped = suppressed();
        skipped.addAll(List.of("x", "y"));
    }

    public static List<Section> sections(Host host, MenuLook look) {
        return new AxolotlSource(host).build(look);
    }

    //? axolotl>=3.1.3
    private static ConfigManager manager() {
        return AxolotlClientCommon.getInstance().getConfigManager();
    }
    //? else
    //~ private static ConfigManager manager() {
    //~     return AxolotlClient.configManager;
    //~ }
    //? end

    //? axolotl>=3.1
    public static void save() {
        manager().save();
    }

    public static OptionCategory root() {
        return manager().getRoot();
    }

    /** The category in the tree that a screen shows. */
    public static OptionCategory known(OptionCategory shown) {
        return shown;
    }

    private static Set<String> suppressed() {
        return new HashSet<>(manager().getSuppressedNames());
    }
    //? else
    //~ public static void save() {
    //~     AxolotlClient.configManager.save();
    //~ }
    //~
    //~ public static OptionCategory root() {
    //~     // Not kept anywhere: AxolotlClient itself puts it together whenever it opens its options.
    //~     return new io.github.axolotlclient.AxolotlClientConfig.options.OptionCategory("root", false)
    //~             .addSubCategories(AxolotlClient.CONFIG.getCategories());
    //~ }
    //~
    //~ /** The category in the tree that a screen shows. The HUD editor makes a copy of it every time. */
    //~ public static OptionCategory known(OptionCategory shown) {
    //~     if (shown == null) return null;
    //~     for (OptionCategory category : root().getSubCategories()) {
    //~         for (OptionCategory child : category.getSubCategories()) {
    //~             if (child.getName().equals(shown.getName())) return child;
    //~         }
    //~     }
    //~     return shown;
    //~ }
    //~
    //~ private static Set<String> suppressed() {
    //~     List<String> names = AxolotlClientConfigManager.getInstance().getIgnoredNames(AxolotlClient.modid);
    //~     Set<String> skipped = names == null ? new HashSet<>() : new HashSet<>(names);
    //~     // These are about its own option screens.
    //~     skipped.addAll(List.of("searchFilters", "showQuickToggles", "showOptionTooltips", "showCategoryTooltips"));
    //~     return skipped;
    //~ }
    //? end

    private List<Section> build(MenuLook look) {
        List<Module> hud = new ArrayList<>();
        List<Module> view = new ArrayList<>();
        List<Module> server = new ArrayList<>();
        List<Module> general = new ArrayList<>();
        general.add(look.module());
        Module blur = MotionBlur.module();
        // Two blurs on top of each other are a smear, so AxolotlClient's shows only where the better one is missing.
        if (blur != null) {
            view.add(blur);
            skipped.add("motionBlur");
        }
        view.add(EffectCards.particles());

        for (OptionCategory category : root().getSubCategories()) {
            String id = category.getName();
            if (HIDDEN.contains(id) || skipped.contains(id)) continue;
            switch (id) {
                case "hud" -> spread(category, hud, false);
                case "rendering" -> spread(category, view, true);
                case "hypixel-mods" -> spread(category, server, false);
                case "general" -> spread(category, general, false);
                case "freelook" -> view.add(module(category, id));
                default -> general.add(module(category, id));
            }
        }
        Module advanced = new Module("advanced", Lang.get("pisankus.glass.advanced"), Lang.get("pisankus.glass.advanced.about"), Icon.SETTINGS);
        advanced.action = () -> host.openOriginal(null);
        general.add(advanced);

        List<Module> all = new ArrayList<>(view);
        all.addAll(hud);
        List<Module> featured = FEATURED.stream()
                .map(id -> all.stream().filter(module -> module.id.equals(id)).findFirst().orElse(null))
                .filter(Objects::nonNull).toList();
        List<Section> sections = new ArrayList<>();
        section(sections, "featured", Icon.STAR, featured);
        section(sections, "hud", Icon.GAUGE, hud);
        section(sections, "view", Icon.SPARKLES, view);
        section(sections, "sounds", Icon.VOLUME, EffectCards.sounds());
        section(sections, "server", Icon.SERVER, server);
        section(sections, "general", Icon.SETTINGS, general);
        return sections;
    }

    private static void section(List<Section> sections, String id, String icon, List<Module> modules) {
        if (!modules.isEmpty()) sections.add(new Section(id, Lang.get("pisankus.glass.section." + id), icon, modules));
    }

    /** Gives every feature of a category its own card. Its loose options share one, or are switches in their own right. */
    private void spread(OptionCategory category, List<Module> target, boolean loose) {
        Module rest = new Module(category.getName(), Lang.or("pisankus.glass.name." + category.getName(), Lang.get(category.getName())),
                Lang.or("pisankus.glass.about." + category.getName(), ""), icon(category.getName(), Icon.SLIDERS));
        List<Module> single = new ArrayList<>();
        for (Option<?> option : category.getOptions()) {
            String id = option.getName();
            if (skipped.contains(id) || COMPANIONS.containsKey(id)) continue;
            Setting setting = options.setting(option, category, category.getName());
            if (setting == null) continue;
            List<Setting> partners = category.getOptions().stream().filter(other -> id.equals(COMPANIONS.get(other.getName())))
                    .map(other -> options.setting(other, category, category.getName())).filter(Objects::nonNull).toList();
            if (loose && (setting instanceof Setting.Toggle || !partners.isEmpty())) {
                Module module = new Module(id, Lang.or("pisankus.glass.name." + id, setting.name), Lang.or("pisankus.glass.about." + id, setting.about), icon(id, Icon.SPARKLES));
                if (setting instanceof Setting.Toggle toggle) module.toggle = toggle;
                else module.settings.add(setting);
                module.settings.addAll(partners);
                single.add(module);
            } else {
                rest.settings.add(setting);
                rest.settings.addAll(partners);
            }
        }
        for (OptionCategory child : category.getSubCategories()) {
            if (!HIDDEN.contains(child.getName()) && !skipped.contains(child.getName())) {
                target.add(module(child, category.getName() + "." + child.getName()));
            }
        }
        target.addAll(single);
        if (rest.hasPage()) target.add(rest);
    }

    private Module module(OptionCategory category, String path) {
        String id = category.getName();
        // AxolotlClient names the pages after the particles' ids: "Enchanted Hit" is enchanted_hit.
        String particle = path.contains("particles.") ? id.toLowerCase(Locale.ROOT).replace(' ', '_') : null;
        String name = particle == null ? "pisankus.glass.name." + id : "pisankus.glass.particle." + particle;
        Module module = new Module(id, Lang.or(name, Lang.get(id)), Lang.or("pisankus.glass.about." + id, ""),
                icon(id, particle != null ? Icon.SPARKLES : Icon.SLIDERS));
        module.origin = category;
        for (Option<?> option : category.getOptions()) {
            if (skipped.contains(option.getName())) continue;
            Setting setting = options.setting(option, category, path);
            if (setting instanceof Setting.Toggle toggle && option.getName().equals("enabled")) {
                module.toggle = path.startsWith("hud.") ? placed(toggle, category) : toggle;
            }
            else if (setting != null) module.settings.add(setting);
        }
        for (OptionCategory child : category.getSubCategories()) {
            if (!skipped.contains(child.getName())) module.children.add(module(child, path + "." + child.getName()));
        }
        if (id.equals("crosshairhud")) sort(module.settings, setting -> setting.id.substring(path.length() + 1), CROSSHAIR);
        if (particle != null && EffectCards.particleKnown.test(particle)) module.settings.add(0, EffectCards.look(particle));
        if (id.equals("particles")) {
            sort(module.children, child -> child.id, FIGHT);
        }
        return module;
    }

    /** Moves what {@code first} names to the front, in that order, and leaves the rest as it was. */
    private static <T> void sort(List<T> list, Function<T, String> id, List<String> first) {
        list.sort(Comparator.comparingInt(entry -> {
            int place = first.indexOf(id.apply(entry));
            return place < 0 ? first.size() : place;
        }));
    }

    /** The switch of a HUD element, which also finds it a place of its own. */
    private static Setting.Toggle placed(Setting.Toggle toggle, OptionCategory category) {
        return new Setting.Toggle(toggle.id, toggle.name, toggle.about) {
            @Override
            public boolean on() {
                return toggle.on();
            }

            @Override
            public void set(boolean on) {
                toggle.set(on);
                if (on) Placement.settle(category);
            }

            @Override
            public boolean locked() {
                return toggle.locked();
            }

            @Override
            public boolean changed() {
                return toggle.changed();
            }

            @Override
            public void reset() {
                toggle.reset();
            }
        };
    }

    private static String icon(String id, String standard) {
        return ICONS.getOrDefault(id, standard);
    }
}
