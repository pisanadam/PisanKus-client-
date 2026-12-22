package com.pisankus.glass.axolotl;

import com.pisankus.glass.model.Crosshairs;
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
import io.github.axolotlclient.AxolotlClientConfig.api.manager.ConfigManager;
import io.github.axolotlclient.AxolotlClientConfig.api.options.Option;
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory;
import io.github.axolotlclient.AxolotlClientConfig.api.util.Color;
import io.github.axolotlclient.AxolotlClientConfig.api.util.Graphics;
import io.github.axolotlclient.AxolotlClientConfig.impl.options.BooleanOption;
import io.github.axolotlclient.AxolotlClientConfig.impl.options.ColorOption;
import io.github.axolotlclient.AxolotlClientConfig.impl.options.EnumOption;
import io.github.axolotlclient.AxolotlClientConfig.impl.options.GraphicsOption;
import io.github.axolotlclient.AxolotlClientConfig.impl.options.NumberOption;
import io.github.axolotlclient.AxolotlClientConfig.impl.options.StringArrayOption;
import io.github.axolotlclient.AxolotlClientConfig.impl.options.StringOption;
import io.github.axolotlclient.util.options.ForceableBooleanOption;
import io.github.axolotlclient.util.options.GenericOption;

import java.util.ArrayList;
import java.util.Arrays;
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

    /** Which switch of shape decides whether a drawing is used. */
    private static final Map<String, String> DRAWINGS = Map.of("customTextureGraphics", "crosshair_type",
            "entity_crosshair_graphics", "entity_crosshair_type", "container_crosshair_graphics", "container_crosshair_type");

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
    private final ConfigManager config;
    private final Set<String> skipped;

    private AxolotlSource(Host host) {
        this.host = host;
        config = manager();
        skipped = new HashSet<>(config.getSuppressedNames());
        skipped.addAll(List.of("x", "y"));
    }

    public static List<Section> sections(Host host, MenuLook look) {
        return new AxolotlSource(host).build(look);
    }

    public static void save() {
        manager().save();
    }

    public static ConfigManager manager() {
        //? axolotl>=3.1.3
        return AxolotlClientCommon.getInstance().getConfigManager();
        //? else
        //~ return AxolotlClient.configManager;
        //? end
    }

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

        for (OptionCategory category : config.getRoot().getSubCategories()) {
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
            Setting setting = setting(option, category, category.getName());
            if (setting == null) continue;
            List<Setting> partners = category.getOptions().stream().filter(other -> id.equals(COMPANIONS.get(other.getName())))
                    .map(other -> setting(other, category, category.getName())).filter(Objects::nonNull).toList();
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
            Setting setting = setting(option, category, path);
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

    // --- Options ---

    private Setting setting(Option<?> option, OptionCategory category, String path) {
        String id = path + "." + option.getName();
        String name = Lang.get(option.getName());
        String tooltip = option.getTooltip();
        String about = tooltip == null || tooltip.isBlank() ? "" : Lang.plain(Lang.get(tooltip));
        if (about.equals(tooltip)) about = "";
        if (option instanceof BooleanOption bool) return bool(bool, id, name, about);
        if (option instanceof NumberOption<?> number) return number(number, id, name, about);
        if (option instanceof ColorOption colour) return colour(colour, id, name, about);
        if (option instanceof EnumOption<?> choice) return choice(choice, id, name, about);
        if (option instanceof StringArrayOption choice) return choice(choice, id, name, about);
        if (option instanceof StringOption words) return words(words, id, name, about);
        if (option instanceof GenericOption button) {
            return new Setting.Action(id, name, about, label(button.getLabel())) {
                @Override
                public void run() {
                    button.get().onClick();
                }
            };
        }
        if (option instanceof GraphicsOption drawing && drawing.get().getWidth() == drawing.get().getHeight() && DRAWINGS.containsKey(option.getName())) {
            return crosshair(drawing, category, id, name, about.isEmpty() ? Lang.get("pisankus.glass.crosshair.about") : about);
        }
        // Whatever else comes later keeps the editor it was made with.
        return new Setting.Action(id, name, about, Lang.get("pisankus.glass.open")) {
            @Override
            public void run() {
                host.openOriginal(category);
            }
        };
    }

    private static <T> boolean differs(Option<T> option) {
        return !Objects.equals(option.toSerializedValue(), serialized(option.getDefault()));
    }

    private static String serialized(Object value) {
        return value == null ? null : value.toString();
    }

    private static Setting bool(BooleanOption option, String id, String name, String about) {
        return new Setting.Toggle(id, name, about) {
            @Override
            public boolean on() {
                return option.get();
            }

            @Override
            public void set(boolean on) {
                option.set(on);
            }

            @Override
            public boolean locked() {
                return option instanceof ForceableBooleanOption forced && forced.isForceOff();
            }

            @Override
            public boolean changed() {
                return !Objects.equals(option.get(), option.getDefault());
            }

            @Override
            public void reset() {
                option.setDefault();
            }
        };
    }

    private static Setting number(NumberOption<?> option, String id, String name, String about) {
        double min = option.getMin().doubleValue();
        double max = option.getMax().doubleValue();
        boolean whole = option.getDefault() instanceof Integer;
        double step = whole ? 1 : max - min > 20 ? 0.5 : max - min > 4 ? 0.1 : 0.05;
        return new Setting.Range(id, name, about, min, max, step) {
            @Override
            public double value() {
                return option.get().doubleValue();
            }

            @Override
            @SuppressWarnings({"rawtypes", "unchecked"})
            public void set(double value) {
                // The untyped overload converts to whatever number the option holds.
                Object boxed = whole ? (Object) (int) Math.round(value) : option.getDefault() instanceof Float ? (Object) (float) value : (Object) value;
                ((NumberOption) option).set(boxed);
            }

            @Override
            public boolean changed() {
                return differs(option);
            }

            @Override
            public void reset() {
                option.setDefault();
            }
        };
    }

    private static Setting colour(ColorOption option, String id, String name, String about) {
        return new Setting.Paint(id, name, about) {
            @Override
            public int argb() {
                return option.get().toInt();
            }

            @Override
            public void set(int argb) {
                Color old = option.getOriginal();
                option.set(new Color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24, old.isChroma(), old.getChromaSpeed()));
            }

            @Override
            public boolean cycles() {
                return true;
            }

            @Override
            public boolean cycling() {
                return option.getOriginal().isChroma();
            }

            @Override
            public void cycle(boolean on) {
                option.set(option.getOriginal().withChroma(on));
            }

            @Override
            public boolean changed() {
                return differs(option);
            }

            @Override
            public void reset() {
                option.setDefault();
            }
        };
    }

    private static <T> Setting choice(EnumOption<T> option, String id, String name, String about) {
        T[] values = option.getClazz().getEnumConstants();
        List<String> labels = Arrays.stream(values).map(value -> label(value.toString())).toList();
        return new Setting.Choice(id, name, about) {
            @Override
            public List<String> labels() {
                return labels;
            }

            @Override
            public int chosen() {
                return Arrays.asList(values).indexOf(option.get());
            }

            @Override
            public void choose(int index) {
                option.set(values[index]);
            }

            @Override
            public boolean changed() {
                return option.get() != option.getDefault();
            }

            @Override
            public void reset() {
                option.setDefault();
            }
        };
    }

    private static Setting choice(StringArrayOption option, String id, String name, String about) {
        List<String> values = List.of(option.getValues());
        List<String> labels = values.stream().map(AxolotlSource::label).toList();
        return new Setting.Choice(id, name, about) {
            @Override
            public List<String> labels() {
                return labels;
            }

            @Override
            public int chosen() {
                return values.indexOf(option.get());
            }

            @Override
            public void choose(int index) {
                option.set(values.get(index));
            }

            @Override
            public boolean changed() {
                return !Objects.equals(option.get(), option.getDefault());
            }

            @Override
            public void reset() {
                option.setDefault();
            }
        };
    }

    private static Setting words(StringOption option, String id, String name, String about) {
        return new Setting.Words(id, name, about) {
            @Override
            public String value() {
                return option.get();
            }

            @Override
            public void set(String value) {
                option.set(value);
            }

            @Override
            public int limit() {
                return option.getMaxLength() > 0 ? option.getMaxLength() : 256;
            }

            @Override
            public boolean changed() {
                return !Objects.equals(option.get(), option.getDefault());
            }

            @Override
            public void reset() {
                option.setDefault();
            }
        };
    }

    /** A hand-drawn crosshair. Drawing one also puts it to use, whatever shape was chosen before. */
    private Setting crosshair(GraphicsOption option, OptionCategory category, String id, String name, String about) {
        BooleanOption enabled = find(category, "enabled", BooleanOption.class);
        BooleanOption invert = find(category, "applyBlend", BooleanOption.class);
        ColorOption colour = find(category, "defaultcolor", ColorOption.class);
        NumberOption<?> scale = find(category, "scale", NumberOption.class);
        EnumOption<?> shape = find(category, DRAWINGS.get(option.getName()), EnumOption.class);
        List<int[]> presets = Crosshairs.presets();
        return new Setting.Pixels(id, name, about, option.get().getWidth()) {
            @Override
            public int[] pixels() {
                Graphics drawing = option.get();
                int[] pixels = new int[size * size];
                for (int i = 0; i < pixels.length; i++) {
                    int pixel = drawing.getPixelColor(i % size, i / size);
                    pixels[i] = pixel >>> 24 == 0 ? 0 : pixel;
                }
                return pixels;
            }

            @Override
            public void set(int[] pixels) {
                boolean before = coloured(pixels());
                Graphics drawing = option.get();
                //? axolotl>=3.2
                for (int i = 0; i < pixels.length; i++) drawing.setPixelColor(i % size, i / size, pixels[i]);
                //? else
                //~ for (int i = 0; i < pixels.length; i++) drawing.setPixelColor(i % size, i / size, new Color(pixels[i]));
                //? end
                option.set(drawing);
                if (enabled != null) enabled.set(true);
                if (shape != null) use(shape, "CUSTOM");
                // Inverting what lies behind works for white only; colours would come out as their opposite.
                if (invert != null && before != coloured(pixels)) invert.set(before);
            }

            @Override
            public List<int[]> presets() {
                return size == Crosshairs.SIZE ? presets : List.of();
            }

            @Override
            public float scale() {
                return (scale == null ? 1 : scale.get().floatValue()) * host.guiScale();
            }

            @Override
            public int shown(int pixel, int behind) {
                int tint = colour == null ? -1 : colour.get().toInt();
                int result = 0xFF;
                for (int shift = 16; shift >= 0; shift -= 8) {
                    int part = (pixel >> shift & 255) * (tint >> shift & 255) / 255;
                    int back = behind >> shift & 255;
                    // The same sum as the game's crosshair pipeline.
                    if (invert != null && invert.get() && (tint & 0xFFFFFF) == 0xFFFFFF) part = (part * (255 - back) + back * (255 - part)) / 255;
                    result = result << 8 | part;
                }
                return result;
            }

            @Override
            public boolean changed() {
                return !option.get().equals(option.getDefault());
            }

            @Override
            public void reset() {
                option.setDefault();
            }
        };
    }

    private static boolean coloured(int[] pixels) {
        return Arrays.stream(pixels).anyMatch(pixel -> pixel != 0 && (pixel & 0xFFFFFF) != 0xFFFFFF);
    }

    private static <T> T find(OptionCategory category, String name, Class<T> type) {
        return category.getOptions().stream().filter(option -> option.getName().equals(name)).filter(type::isInstance)
                .map(type::cast).findFirst().orElse(null);
    }

    private static <T> void use(EnumOption<T> option, String name) {
        for (T value : option.getClazz().getEnumConstants()) {
            if (value.toString().equals(name)) option.set(value);
        }
    }

    /** "potionshud.mode.icons_only" is translated; a bare "TOP_LEFT" at least reads like words. */
    private static String label(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        String words = lower.substring(lower.lastIndexOf('.') + 1).replace('_', ' ');
        String fallback = words.isEmpty() ? value : words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1);
        return Lang.or("pisankus.glass.value." + lower, Lang.or(value, fallback));
    }
}
