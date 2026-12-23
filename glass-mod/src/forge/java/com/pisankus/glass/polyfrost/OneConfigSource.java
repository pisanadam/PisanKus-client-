package com.pisankus.glass.polyfrost;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.HUD;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.elements.BasicOption;
import cc.polyfrost.oneconfig.config.elements.OptionCategory;
import cc.polyfrost.oneconfig.config.elements.OptionPage;
import cc.polyfrost.oneconfig.config.elements.OptionSubcategory;
import cc.polyfrost.oneconfig.config.elements.SubConfig;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigHeader;
import cc.polyfrost.oneconfig.gui.elements.config.ConfigPageButton;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.hud.Hud;
import cc.polyfrost.oneconfig.internal.config.SubMainConfig;
import cc.polyfrost.oneconfig.internal.config.compatibility.forge.ForgeCompat;
import cc.polyfrost.oneconfig.internal.config.core.ConfigCore;
import cc.polyfrost.oneconfig.internal.hud.HudCore;
import com.pisankus.glass.model.EffectCards;
import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.MenuLook;
import com.pisankus.glass.model.Module;
import com.pisankus.glass.model.Section;
import com.pisankus.glass.model.Setting;
import com.pisankus.glass.ui.Host;
import com.pisankus.glass.ui.Icon;
import net.minecraft.client.gui.GuiScreen;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Turns the settings of every mod that uses OneConfig into the menu's cards. They are walked as they are, so mods the
 * player adds show up by themselves; only what {@link Cards} holds is written down.
 */
public final class OneConfigSource {
    private final Host host;

    private OneConfigSource(Host host) {
        this.host = host;
    }

    public static List<Section> sections(Host host, MenuLook look) {
        return new OneConfigSource(host).build(look);
    }

    public static void save() {
        OneConfigOptions.forget();
        ConfigCore.saveAll();
    }

    /** Offers a key that was pressed; true when a setting was waiting for one. */
    public static boolean recording(int key) {
        return OneConfigOptions.recording(key);
    }

    /** A mod, or the element that stands for it in the menu. */
    public static List<Object> origins(Mod mod) {
        List<Object> origins = new ArrayList<>(List.of(mod));
        for (Hud hud : HudCore.huds.values()) {
            if (hud.getConfig() != null && hud.getConfig().mod == mod) origins.add(hud);
        }
        return origins;
    }

    /** OneConfig's own screen for a mod, or the one with all of them. */
    public static GuiScreen original(Object origin) {
        Mod mod = null;
        if (origin instanceof Mod) mod = (Mod) origin;
        else if (origin instanceof Hud && ((Hud) origin).getConfig() != null) mod = ((Hud) origin).getConfig().mod;
        return mod == null ? new OneConfigGui() : new OneConfigGui(new ModConfigPage(mod.defaultPage));
    }

    private List<Section> build(MenuLook look) {
        List<Module> hud = new ArrayList<>();
        List<Module> view = new ArrayList<>();
        List<Module> general = new ArrayList<>();
        general.add(look.module());
        view.add(EffectCards.particles());
        for (Mod mod : new ArrayList<>(ConfigCore.mods)) {
            if (mod.config == null || mod.config instanceof SubConfig) continue;
            int section = Cards.section(mod);
            List<Module> target = section == Cards.HUD ? hud : section == Cards.VIEW ? view : general;
            Module module = module(mod);
            for (Mod part : ConfigCore.subMods.getOrDefault(mod, List.of())) {
                // Things shown on the screen are what players look for by name; the rest stays with the mod it is of.
                if (section == Cards.HUD) target.add(module(part));
                else if (part.config instanceof SubMainConfig || part.name.equals("Settings")) page(part.defaultPage, module);
                else module.children.add(module(part));
            }
            if (module.hasPage() || module.action != null) target.add(module);
        }
        Module advanced = new Module("advanced", Lang.get("pisankus.glass.poly.advanced"), Lang.get("pisankus.glass.poly.advanced.about"), Icon.SETTINGS);
        advanced.action = () -> host.openOriginal(null);
        general.add(advanced);

        List<Module> all = new ArrayList<>(view);
        all.addAll(hud);
        all.addAll(general);
        List<Module> featured = Cards.FEATURED.stream()
                .map(id -> all.stream().filter(module -> module.id.equals(id)).findFirst().orElse(null))
                .filter(Objects::nonNull).toList();
        List<Section> sections = new ArrayList<>();
        section(sections, "featured", Icon.STAR, featured);
        section(sections, "hud", Icon.GAUGE, hud);
        section(sections, "view", Icon.SPARKLES, view);
        section(sections, "sounds", Icon.VOLUME, EffectCards.sounds());
        section(sections, "general", Icon.SETTINGS, general);
        return sections;
    }

    private static void section(List<Section> sections, String id, String icon, List<Module> modules) {
        if (!modules.isEmpty()) sections.add(new Section(id, Lang.get("pisankus.glass.section." + id), icon, modules));
    }

    private Module module(Mod mod) {
        String id = Words.key(mod.name);
        Module module = new Module(id, Lang.or("pisankus.glass.poly.mod." + id, Words.name(mod.name)),
                Lang.or("pisankus.glass.poly.mod." + id + ".about", ""), Cards.icon(id, Icon.SLIDERS));
        module.origin = mod;
        // Mods that have a screen of their own instead, which OneConfig lists as well.
        Runnable own = ForgeCompat.compatMods.get(mod);
        if (own != null) {
            module.action = own;
            return module;
        }
        Config config = mod.config;
        if (config.canToggle) {
            module.toggle = new Setting.Toggle(id + ".enabled", module.name, "") {
                @Override
                public boolean on() {
                    return config.enabled;
                }

                @Override
                public void set(boolean on) {
                    config.enabled = on;
                }
            };
        }
        page(mod.defaultPage, module);
        merge(module);
        // Lists the player adds to are a kind of setting only OneConfig's screen has.
        if (!module.hasPage() && !mod.defaultPage.categories.isEmpty()) module.action = () -> host.openOriginal(mod);
        return module;
    }

    /** Most mods for the screen are a page with a single element on it. Its settings and its switch belong to the card. */
    private static void merge(Module module) {
        if (!module.settings.isEmpty() || module.children.size() != 1 || !(module.children.get(0).origin instanceof Hud)) return;
        Module element = module.children.remove(0);
        module.settings.addAll(element.settings);
        module.origin = element.origin;
        Setting.Toggle outer = module.toggle;
        Setting.Toggle inner = element.toggle;
        if (outer == null || inner == null) {
            if (outer == null) module.toggle = inner;
            return;
        }
        module.toggle = new Setting.Toggle(outer.id, outer.name, outer.about) {
            @Override
            public boolean on() {
                return outer.on() && inner.on();
            }

            @Override
            public void set(boolean on) {
                outer.set(on);
                if (on) inner.set(true);
            }
        };
    }

    /** The settings of a page. What is general is on the page itself, every other category on one under it. */
    private void page(OptionPage page, Module module) {
        for (Map.Entry<String, OptionCategory> entry : page.categories.entrySet()) {
            Module target = module;
            if (!entry.getKey().equals("General") && page.categories.size() > 1) {
                String key = Words.key(entry.getKey());
                target = new Module(module.id + "." + key, Words.name(entry.getKey()), "", Cards.icon(key, Icon.SLIDERS));
                module.children.add(target);
            }
            for (OptionSubcategory part : entry.getValue().subcategories) fill(part, target);
            if (target != module) merge(target);
        }
    }

    private void fill(OptionSubcategory part, Module module) {
        for (ConfigPageButton button : part.topButtons) link(button, module);
        String title = part.getName();
        if (!title.isEmpty() && !title.equals("General")) {
            module.settings.add(new Setting.Title(module.id + ".title." + Words.key(title), Words.name(title)));
        }
        Map<Hud, Module> elements = new LinkedHashMap<>();
        for (BasicOption option : part.options) {
            if (option.getParent() instanceof Hud) {
                Module element = elements.computeIfAbsent((Hud) option.getParent(), hud -> {
                    String name = element(option);
                    return new Module(module.id + "." + Words.key(name), Words.name(name), "", Cards.icon(Words.key(name), Icon.MONITOR));
                });
                element(option, element);
                continue;
            }
            Setting setting;
            if (PolyCrosshair.drawer(option)) {
                setting = PolyCrosshair.setting(option, part.options, module.id + ".drawing", Lang.get("pisankus.glass.poly.drawing"),
                        Lang.get("pisankus.glass.poly.drawing.about"), host);
            } else if (part.options.stream().anyMatch(PolyCrosshair::drawer) && PolyCrosshair.REPLACED.contains(option.getField().getName())) {
                continue;
            } else {
                setting = OneConfigOptions.setting(option, id(module, option));
            }
            if (setting != null) module.settings.add(setting);
        }
        elements.forEach((hud, element) -> {
            element.origin = hud;
            module.children.add(element);
        });
        for (ConfigPageButton button : part.bottomButtons) link(button, module);
    }

    private static String id(Module module, BasicOption option) {
        return module.id + "." + Words.key(option.name) + (option.getField() == null ? "" : "." + option.getField().getName());
    }

    /** One setting of something shown on the screen. */
    private void element(BasicOption option, Module module) {
        if (option instanceof ConfigHeader) return;
        Setting setting = OneConfigOptions.setting(option, id(module, option));
        if (setting instanceof Setting.Toggle && option.getField().getName().equals("enabled")) module.toggle = (Setting.Toggle) setting;
        else if (setting != null) module.settings.add(setting);
    }

    /** What the element is called that an option belongs to. That is only written on the field the element is kept in. */
    static String element(BasicOption option) {
        for (Map.Entry<Map.Entry<Field, Object>, Hud> entry : HudCore.huds.entrySet()) {
            Field field = entry.getValue() == option.getParent() ? entry.getKey().getKey() : null;
            HUD named = field == null ? null : field.getAnnotation(HUD.class);
            if (named != null) return named.name();
        }
        return "HUD";
    }

    private void link(ConfigPageButton button, Module module) {
        String key = Words.key(button.name);
        Module child = new Module(module.id + "." + key, Words.name(button.name), "", Cards.icon(key, Icon.SLIDERS));
        if (button.page instanceof ModConfigPage) page(((ModConfigPage) button.page).getPage(), child);
        if (child.hasPage()) module.children.add(child);
    }
}
