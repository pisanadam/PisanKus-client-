package com.pisankus.glass.ui;

import com.pisankus.glass.model.Favorites;
import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.Look;
import com.pisankus.glass.model.Module;
import com.pisankus.glass.model.Section;
import com.pisankus.glass.model.Setting;
import com.pisankus.glass.ui.Canvas.Face;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The mod menu: a floating pane of glass with a sidebar, a grid of mods, and a page of settings for each. */
public final class Menu {
    private static final int WHITE = 0xF7FFFFFF;
    private static final int SOFT = 0xB8FFFFFF;
    private static final int FAINT = 0x80FFFFFF;
    private static final float SIDEBAR = 192;
    private static final float GAP = 12;
    private static final float CARD = 104;
    private static final float ROW = 46;
    private static final float TITLE = 34;
    private static final String FAVORITES = "favorites";
    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    /** What is shown on the right: a sidebar section, or a mod's page opened from it. */
    private record Page(Section section, Module module) {
        Object key() {
            return module == null ? "section:" + section.id() : module;
        }
    }

    private final Ui ui = new Ui();
    private final Host host;
    private final Look look;
    private final List<Section> sections = new ArrayList<>();
    /** The cards with a star. Its list changes while the menu is open. */
    private final Section favorites;
    private final Deque<Page> trail = new ArrayDeque<>();
    private final Map<Object, Float> scrolls = new HashMap<>();
    private final TextField field = new TextField();
    private Page page;
    private String query = "";
    /** The one row that shows more than its name: a colour picker, a long list of options, or a drawing. */
    private Setting unfolded;
    private final PixelEditor editor;
    private boolean typing;
    private boolean closing;
    private float seconds;
    private float contentHeight;
    private float viewTop;
    private float viewHeight;
    private float lastScroll = -10;
    private float passed;
    private float roll;
    private float sideX;
    /** The first click on reset only asks; a second one before this moment does it. */
    private float resetUntil;

    public Menu(Host host, Look look, List<Section> sections) {
        this.host = host;
        this.look = look;
        favorites = new Section(FAVORITES, Lang.get("pisankus.glass.section.favorites"), Icon.STAR, Favorites.of(sections));
        this.sections.add(favorites);
        this.sections.addAll(sections);
        editor = new PixelEditor(ui, host);
        // Whoever has favourites wants them first.
        page = new Page(this.sections.get(favorites.modules().isEmpty() ? 1 : 0), null);
        ui.jump("open", 0);
        ui.jump("page", 1);
    }

    /** Starts on the page of the module that belongs to {@code origin}, for example a HUD element. */
    public boolean show(Object origin) {
        for (Section section : sections) {
            if (repeats(section)) continue;
            Module found = find(section.modules(), origin);
            if (found != null) {
                page = new Page(section, found);
                unfold(found);
                return true;
            }
        }
        return false;
    }

    /** Whether a section only shows again what others have. */
    private static boolean repeats(Section section) {
        return section.id().equals(FAVORITES) || section.id().equals("featured");
    }

    private static Module find(List<Module> modules, Object origin) {
        for (Module module : modules) {
            if (module.origin == origin) return module;
            Module nested = find(module.children, origin);
            if (nested != null) return nested;
        }
        return null;
    }

    public Shapes shapes() {
        return ui.shapes;
    }

    // --- Input ---

    public void pointer(float x, float y) {
        ui.mouseX = x / ui.unit;
        ui.mouseY = y / ui.unit;
    }

    public void press() {
        ui.pressed = true;
        ui.down = true;
    }

    public void release() {
        ui.released = true;
        ui.down = false;
    }

    public void scroll(float amount) {
        ui.scroll += amount;
        lastScroll = seconds;
    }

    public void type(String text) {
        // Typing anywhere on the grid searches, as in a phone's app list.
        if (field.id == null) {
            if (page.module != null || text.isBlank()) return;
            field.focus("search", query, 40);
        }
        field.insert(text);
        commit();
    }

    public enum Key { ESCAPE, ENTER, BACKSPACE, DELETE, LEFT, RIGHT, HOME, END, ALL, PASTE, FIND, BACK }

    public void key(Key key) {
        if (key == Key.FIND) {
            while (page.module != null) back();
            field.focus("search", query, 40);
            return;
        }
        if (key == Key.BACK) {
            back();
            return;
        }
        if (field.id == null) {
            if (key == Key.ESCAPE) close();
            if (key == Key.BACKSPACE) back();
            return;
        }
        switch (key) {
            case ESCAPE -> {
                if (field.open("search")) query = "";
                field.blur();
            }
            case ENTER -> field.blur();
            case BACKSPACE -> field.backspace();
            case DELETE -> field.delete();
            case LEFT -> field.move(-1);
            case RIGHT -> field.move(1);
            case HOME -> field.edge(false);
            case END -> field.edge(true);
            case ALL -> field.all = true;
            case PASTE -> field.insert(host.clipboard());
            default -> {
            }
        }
        commit();
    }

    /** Whether keys belong to a text field, so that letters bound to something else are only typed. */
    public boolean typing() {
        return field.id != null;
    }

    private void commit() {
        if (field.open("search")) {
            if (!query.equals(field.text)) scrolls.remove(page.key());
            query = field.text;
        } else if (field.id instanceof Setting.Words words) {
            words.set(field.text);
        } else if (field.id instanceof String id && id.equals("hex") && unfolded instanceof Setting.Paint paint) {
            Integer colour = parse(field.text, paint.argb());
            if (colour != null) paint.set(colour);
        }
    }

    private static Integer parse(String hex, int old) {
        String digits = hex.strip().replace("#", "");
        if (!digits.matches("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) return null;
        long value = Long.parseLong(digits, 16);
        return digits.length() == 6 ? (int) (value | old & 0xFF000000L) : (int) value;
    }

    public void close() {
        if (!closing) {
            closing = true;
            field.blur();
        }
    }

    // --- Navigation ---

    private void open(Section section) {
        if (page.module == null && page.section == section && query.isEmpty()) return;
        trail.clear();
        query = "";
        turn(new Page(section, null), section == page.section ? -1 : 1);
    }

    private void open(Module module) {
        trail.push(page);
        scrolls.remove(module);
        turn(new Page(page.section, module), 1);
    }

    private void back() {
        if (page.module == null) return;
        turn(trail.isEmpty() ? new Page(page.section, null) : trail.pop(), -1);
    }

    private void turn(Page next, int direction) {
        page = next;
        field.blur();
        unfold(next.module);
        resetUntil = 0;
        sideX = direction;
        ui.jump("page", 0);
        ui.jump("scroll:" + next.key(), scrolls.getOrDefault(next.key(), 0f));
    }

    /** A page that begins with a drawing has it open: it is what the page is for. */
    private void unfold(Module module) {
        unfolded = module != null && !module.settings.isEmpty() && module.settings.get(0) instanceof Setting.Pixels drawing ? drawing : null;
        if (unfolded != null) ui.jump("fold:" + unfolded.id, 1);
    }

    // --- Frame ---

    /** Lays out and draws one frame. Returns false once the closing animation has finished. */
    public boolean frame(Canvas canvas, float dt) {
        seconds += dt;
        passed = dt;
        float unit = Ui.unit(canvas, host.touch());
        float mx = ui.mouseX * ui.unit;
        float my = ui.mouseY * ui.unit;
        ui.begin(canvas, unit, dt, seconds);
        ui.mouseX = mx / unit;
        ui.mouseY = my / unit;

        float shown = ui.spring("open", closing ? 0 : 1, closing ? 34 : 17, closing ? 1 : 0.86f);
        if (closing && shown < 0.02f) return false;

        int accent = look.accent();
        ui.shapes.accent(accent);
        ui.shapes.pointer(mx, my, unit, 0);
        ui.shapes.look(look.blur() * unit * Math.max(shown, 0.05f), Ui.clamp(shown, 0, 1.15f), 0.16f * Ui.clamp(shown, 0, 1));
        ui.opacity = Ui.clamp(shown * 1.15f - 0.05f, 0, 1);

        float w = Math.min(880, canvas.width() / unit - 28);
        float h = Math.min(566, canvas.height() / unit - 28);
        float x = Math.round((canvas.width() / unit - w) / 2 * unit) / unit;
        float y = Math.round(((canvas.height() / unit - h) / 2 + (1 - shown) * 18) * unit) / unit;

        ui.shape(Shapes.GLASS, x, y, w, h, 30, look.tint(), 1, 1, look.clearness(), 0);
        sidebar(x + 10, y + 10, SIDEBAR, h - 20, accent);
        content(x + SIDEBAR + 34, y, w - SIDEBAR - 34 - 24, h, accent);

        if (ui.pressed && !ui.over(x, y, w, h) && field.id == null) close();
        // Newer versions only report letters while text input is on, and the grid is searched by simply typing. On a phone
        // text input is a keyboard over half the screen, so there it waits for a tap on the field.
        boolean wants = field.id != null || page.module == null && !host.touch();
        if (wants != typing) host.typing(typing = wants);
        ui.end();
        return true;
    }

    private void sidebar(float x, float y, float w, float h, int accent) {
        ui.card(x, y, w, h, 21, 0x12FFFFFF, 0.55f, 0);
        ui.canvas.logo((x + 14) * ui.unit, (y + 15) * ui.unit, 32 * ui.unit, ui.opacity);
        ui.text("PisanKus", Face.SEMIBOLD, 15, x + 55, y + 25, WHITE);
        ui.text(Lang.get("pisankus.glass.subtitle"), Face.MEDIUM, 11, x + 55, y + 41, FAINT);

        float top = y + 66;
        float step = Math.min(42, (h - 66 - 58) / sections.size());
        float tall = step - 4;
        int current = sections.indexOf(page.section);
        boolean searching = !query.isBlank() && page.module == null;
        float at = ui.spring("side", current, 20, 0.78f);
        float stretch = Math.min(Math.abs(ui.speed("side")) * 1.1f, 14);
        float lit = ui.spring("sideLit", searching ? 0 : 1);
        ui.fill(x + 8, top + at * step - stretch / 2, w - 16, tall + stretch, 13,
                Ui.alpha(accent, 0.62f * lit), 1, 0);
        for (int i = 0; i < sections.size(); i++) {
            Section section = sections.get(i);
            float ry = top + i * step;
            boolean over = ui.over(x + 8, ry, w - 16, tall);
            float glow = ui.hoverGlow(section, over && i != current);
            if (glow > 0.01f) ui.card(x + 8, ry, w - 16, tall, 13, Ui.alpha(0xFFFFFF, 0.08f * glow), 0.3f * glow, 0);
            int colour = Ui.mix(SOFT, WHITE, Math.max(glow, i == current && !searching ? 1 : 0));
            ui.icon(section.icon(), 17, x + 28, ry + tall / 2, colour);
            ui.text(section.name(), Face.MEDIUM, 13, x + 46, ry + tall / 2, colour);
            long on = section.modules().stream().filter(Module::on).count();
            if (on > 0) {
                String count = Long.toString(on);
                ui.text(count, Face.MEDIUM, 11, x + w - 20 - ui.width(count, Face.MEDIUM, 11), ry + tall / 2,
                        i == current && !searching ? SOFT : FAINT);
            }
            if (ui.clicked(section, x + 8, ry, w - 16, tall)) {
                host.click();
                open(section);
            }
        }

        float by = y + h - 52;
        if (button("hud", Lang.get("pisankus.glass.edit_hud"), Icon.MOVE, x + 10, by, w - 20, 42, 14, 0x24FFFFFF)) {
            host.editHud();
        }
    }

    private void content(float x, float y, float w, float h, int accent) {
        float turn = ui.spring("page", 1, 24, 1);
        float before = ui.opacity;
        float right = x + w;

        if (round("close", Icon.CLOSE, right - 34, y + 22)) close();
        if (page.module == null) search(right - 34 - 12 - 200, y + 22, 200);

        ui.opacity = before * turn;
        float slide = (1 - turn) * 22 * sideX;
        float titleX = x + slide;
        String title;
        String line;
        List<Module> found = List.of();
        if (page.module != null) {
            Module module = page.module;
            if (round("back", Icon.BACK, titleX, y + 22)) {
                back();
            }
            titleX += 46;
            title = module.name;
            line = module.about;
            float room = right - 34 - 12;
            if (module.toggle != null) {
                room -= 52;
                toggle(module.toggle, room + 4, y + 28, accent);
            }
            room -= 30;
            star(module, room + 14, y + 39, 1, accent);
            if (module.changed()) {
                boolean sure = seconds < resetUntil;
                String label = Lang.get(sure ? "pisankus.glass.sure" : "pisankus.glass.reset");
                float width = ui.width(label, Face.MEDIUM, 12) + 40;
                room -= width + 6;
                if (button("reset", label, sure ? Icon.CHECK : Icon.RESET, room, y + 22, width, 34, 17, sure ? 0xB3D64550 : 0x1CFFFFFF)) {
                    if (sure) module.reset();
                    resetUntil = sure ? 0 : seconds + 3;
                }
            }
            title = ui.fit(title, Face.SEMIBOLD, 19, room - titleX - 8);
            line = ui.fit(line, Face.MEDIUM, 11.5f, room - titleX - 8);
        } else {
            found = query.isBlank() ? page.section.modules() : matches();
            title = query.isBlank() ? page.section.name() : Lang.get("pisankus.glass.results");
            long on = found.stream().filter(Module::on).count();
            line = Lang.get("pisankus.glass.count").replace("{mods}", Integer.toString(found.size()))
                    .replace("{on}", Long.toString(on));
        }
        ui.text(title, Face.SEMIBOLD, 19, titleX, y + 33, WHITE);
        ui.text(line, Face.MEDIUM, 11.5f, titleX, y + 53, SOFT);

        viewTop = y + 72;
        viewHeight = h - 73;
        Object key = page.key();
        float most = Math.max(0, contentHeight - viewHeight);
        float goal = scrolls.getOrDefault(key, 0f);
        if (ui.scroll != 0 && ui.over(x - 20, viewTop, w + 40, viewHeight)) goal -= ui.scroll * 64;
        if (host.touch()) goal = swipe(goal, x - 20, w + 40);
        goal = Ui.clamp(goal, 0, most);
        scrolls.put(key, goal);
        float offset = ui.spring("scroll:" + key, goal, ui.down ? 70 : 26, 1);
        scrollbar(right + 11, offset, most);

        ui.clip(x - 8, viewTop, w + 16, viewHeight, 14);
        ui.shapes.pointer(ui.mouseX * ui.unit, ui.mouseY * ui.unit, ui.unit, 14 * ui.unit);
        float from = viewTop + 12 - Math.round(offset * ui.unit) / ui.unit;
        float end = page.module == null ? grid(found, x + slide, from, w, accent) : settings(page.module, x + slide, from, w, accent);
        contentHeight = end - from + 26;
        ui.unclip();
        ui.opacity = before;
    }

    /** A finger drags the page, and the page rolls on a little when it lets go. */
    private float swipe(float goal, float x, float w) {
        float moved = ui.pan(x, viewTop, w, viewHeight);
        if (ui.down) {
            roll = Ui.lerp(roll, moved / Math.max(passed, 0.001f), 0.4f);
        } else {
            moved = roll * passed;
            roll *= (float) Math.exp(-4 * passed);
            if (Math.abs(roll) < 4) roll = 0;
        }
        if (moved != 0) lastScroll = seconds;
        return goal - moved;
    }

    private void scrollbar(float x, float offset, float most) {
        float shown = ui.spring("bar", most > 0 && seconds - lastScroll < 1.2f || ui.held("bar") ? 1 : 0, 14, 1);
        if (shown < 0.01f || most <= 0) return;
        float track = viewHeight - 40;
        float length = Math.max(36, track * viewHeight / (viewHeight + most));
        ui.fill(x - 2, viewTop + 14 + (track - length) * Ui.clamp(offset / most, 0, 1), 4, length, 2,
                Ui.alpha(0xFFFFFF, 0.38f * shown), 0, 0);
    }

    // --- Grid ---

    private List<Module> matches() {
        String wanted = simple(query);
        List<Module> found = new ArrayList<>();
        for (Section section : sections) {
            if (!repeats(section)) match(section.modules(), wanted, found);
        }
        return found;
    }

    private static void match(List<Module> modules, String wanted, List<Module> found) {
        for (Module module : modules) {
            boolean hit = simple(module.name).contains(wanted) || simple(module.id).contains(wanted)
                    || simple(module.about).contains(wanted)
                    || wanted.length() > 2 && module.settings.stream().anyMatch(s -> simple(s.name).contains(wanted));
            if (hit) found.add(module);
            // Nested ones by name only, or every particle would answer to "colour".
            for (Module child : module.children) if (simple(child.name).contains(wanted)) found.add(child);
        }
    }

    /** Lower case without the letters a hurried player leaves the dots off: "gorus" finds "Görüş". */
    static String simple(String text) {
        String lower = text.strip().toLowerCase(TURKISH);
        return java.text.Normalizer.normalize(lower, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").replace('ı', 'i');
    }

    private float grid(List<Module> modules, float x, float y, float w, int accent) {
        if (modules.isEmpty()) {
            boolean stars = page.section == favorites && query.isBlank();
            ui.icon(stars ? Icon.STAR : Icon.SEARCH, 30, x + w / 2, y + 120, FAINT);
            ui.centred(Lang.get(stars ? "pisankus.glass.favorites.none" : "pisankus.glass.nothing"), Face.MEDIUM, 13, x + w / 2, y + 156, SOFT);
            return y + 200;
        }
        int columns = Math.max(1, (int) ((w + GAP) / (184 + GAP)));
        float width = (w - GAP * (columns - 1)) / columns;
        // A star that is taken away takes its card out of the list while it is drawn.
        for (int i = 0; i < modules.size(); i++) {
            float cx = x + i % columns * (width + GAP);
            float cy = y + i / columns * (CARD + GAP);
            if (ui.visible(cy, CARD)) card(modules.get(i), cx, cy, width, accent);
        }
        int rows = (modules.size() + columns - 1) / columns;
        return y + rows * (CARD + GAP) - GAP;
    }

    private void card(Module module, float x, float y, float w, int accent) {
        boolean over = ui.over(x, y, w, CARD);
        float glow = ui.hoverGlow(module, over);
        float on = ui.spring("on:" + module.id, module.on() ? 1 : 0, 18, 1);
        int sheet = Ui.mix(0x14FFFFFF, Ui.alpha(accent, 0.20f), on);
        ui.card(x, y, w, CARD, 20, sheet, 0.42f + 0.2f * on, glow);

        ui.fill(x + 13, y + 13, 34, 34, 11, Ui.mix(0x24FFFFFF, Ui.alpha(accent, 0.95f), on), 0.4f + 0.6f * on, 0);
        ui.icon(module.icon, 17, x + 30, y + 30, WHITE);

        boolean switched = false;
        if (module.toggle != null) switched = toggle(module.toggle, x + w - 13 - 40, y + 19, accent);
        else if (module.hasPage() || module.action != null) ui.icon(Icon.NEXT, 16, x + w - 24, y + 30, Ui.mix(FAINT, WHITE, glow));

        boolean starred = star(module, x + w - 24, y + 65, glow, accent);
        ui.text(ui.fit(module.name, Face.SEMIBOLD, 13, w - 48), Face.SEMIBOLD, 13, x + 14, y + 65, WHITE);
        ui.text(ui.fit(module.about, Face.MEDIUM, 11, w - 28), Face.MEDIUM, 11, x + 14, y + 83, SOFT);

        // The switch claims the press first, so a click on it never opens the page as well.
        if (!switched && !starred && ui.clicked(module, x, y, w, CARD)) {
            if (module.action != null) {
                host.click();
                module.action.run();
            } else if (module.hasPage()) {
                host.click();
                open(module);
            } else if (module.toggle != null) {
                flip(module.toggle);
            }
        }
    }

    /** Puts a card among the favourites, or takes it out. Shown while the pointer is on the card, always on a phone. */
    private boolean star(Module module, float cx, float cy, float glow, int accent) {
        String id = "star:" + module.id;
        boolean on = favorites.modules().contains(module);
        boolean over = ui.over(cx - 13, cy - 13, 26, 26);
        float lit = ui.spring(id, on ? 1 : 0, 20, 0.7f);
        float shown = Math.max(Ui.clamp(lit, 0, 1), host.touch() ? 0.6f : glow * 0.75f);
        if (over) shown = 1;
        if (shown > 0.02f) {
            ui.icon(Icon.STAR, 14 + 1.5f * Math.max(0, lit - 1) * 4, cx, cy, Ui.alpha(Ui.mix(0xFFFFFF, 0xFFD257, Ui.clamp(lit, 0, 1)), shown * (on ? 1 : over ? 0.95f : 0.55f)));
        }
        boolean clicked = ui.clicked(id, cx - 13, cy - 13, 26, 26);
        if (clicked) {
            host.click();
            Favorites.flip(module);
            if (on) favorites.modules().remove(module);
            else favorites.modules().add(module);
        }
        return clicked || ui.held(id);
    }

    // --- A mod's page ---

    private float settings(Module module, float x, float y, float w, int accent) {
        float top = y;
        List<Setting> settings = shown(module.settings);
        if (!settings.isEmpty()) {
            float height = 0;
            for (Setting setting : settings) height += rowHeight(setting, w);
            ui.card(x, y, w, height, 18, 0x14FFFFFF, 0.36f, 0);
            for (int i = 0; i < settings.size(); i++) {
                Setting setting = settings.get(i);
                float row = rowHeight(setting, w);
                if (i > 0) ui.line(x + 16, y, x + w - 16, 0x17FFFFFF);
                if (ui.visible(y, row)) row(setting, x, y, w, accent);
                y += row;
            }
            y += 16;
        }
        if (!module.children.isEmpty()) {
            ui.card(x, y, w, module.children.size() * ROW, 18, 0x14FFFFFF, 0.36f, 0);
            for (int i = 0; i < module.children.size(); i++) {
                Module child = module.children.get(i);
                if (i > 0) ui.line(x + 16, y, x + w - 16, 0x17FFFFFF);
                if (ui.visible(y, ROW)) childRow(child, x, y, w, accent);
                y += ROW;
            }
            y += 16;
        }
        if (settings.isEmpty() && module.children.isEmpty()) {
            ui.centred(Lang.get("pisankus.glass.no_settings"), Face.MEDIUM, 13, x + w / 2, top + 120, SOFT);
            y = top + 200;
        }
        return y - 16;
    }

    /** Without the settings that do not matter as things stand, and without the titles that leaves over nothing. */
    private static List<Setting> shown(List<Setting> settings) {
        List<Setting> shown = new ArrayList<>();
        for (Setting setting : settings) {
            if (!setting.visible()) continue;
            if (setting instanceof Setting.Title && !shown.isEmpty() && shown.get(shown.size() - 1) instanceof Setting.Title) {
                shown.remove(shown.size() - 1);
            }
            shown.add(setting);
        }
        if (!shown.isEmpty() && shown.get(shown.size() - 1) instanceof Setting.Title) shown.remove(shown.size() - 1);
        return shown;
    }

    private void childRow(Module child, float x, float y, float w, int accent) {
        boolean over = ui.over(x, y, w, ROW);
        float glow = ui.hoverGlow(child, over);
        float cy = y + ROW / 2;
        ui.icon(child.icon, 16, x + 26, cy, SOFT);
        ui.text(ui.fit(child.name, Face.MEDIUM, 13, w - 160), Face.MEDIUM, 13, x + 46, cy, Ui.mix(0xE6FFFFFF, WHITE, glow));
        ui.icon(Icon.NEXT, 15, x + w - 22, cy, Ui.mix(FAINT, WHITE, glow));
        boolean switched = child.toggle != null && toggle(child.toggle, x + w - 44 - 40, cy - 11, accent);
        if (!switched && ui.clicked(child, x, y, w, ROW)) {
            host.click();
            open(child);
        }
    }

    private float rowHeight(Setting setting, float w) {
        if (setting instanceof Setting.Title) return TITLE;
        float base = setting.about.isEmpty() ? ROW : ROW + 10;
        float more = 0;
        if (setting instanceof Setting.Paint) more = 176;
        else if (setting instanceof Setting.Pixels) more = PixelEditor.HEIGHT + 18;
        else if (setting instanceof Setting.Choice choice && !segmented(choice, w)) more = chips(choice, 0, 0, w - 32, 0, false) + 16;
        return more == 0 ? base : base + ui.spring("fold:" + setting.id, unfolded == setting ? 1 : 0, 22, 1) * more;
    }

    /** The head of a row that unfolds: a click anywhere on it opens the row, and closes whichever was open. */
    private boolean folds(Setting setting, float x, float y, float w, float base) {
        if (!ui.clicked(setting, x, y, w, base)) return false;
        host.click();
        field.blur();
        unfolded = unfolded == setting ? null : setting;
        return unfolded == setting;
    }

    /** How visible the unfolded part is; it only shows once there is room for it. */
    private float unfoldedPart(Setting setting) {
        return Ui.clamp((ui.spring("fold:" + setting.id, unfolded == setting ? 1 : 0, 22, 1) - 0.6f) / 0.4f, 0, 1);
    }

    private void row(Setting setting, float x, float y, float w, int accent) {
        if (setting instanceof Setting.Title) {
            ui.text(ui.fit(setting.name, Face.SEMIBOLD, 11.5f, w - 32), Face.SEMIBOLD, 11.5f, x + 16, y + TITLE / 2 + 2, SOFT);
            return;
        }
        float base = setting.about.isEmpty() ? ROW : ROW + 10;
        boolean over = ui.over(x, y, w, base);
        float cy = y + base / 2;
        float right = x + w - 16;
        float room = room(setting, w);

        float label = w - 32 - room - 16;
        float reset = ui.spring("undo:" + setting.id, over && setting.changed() ? 1 : 0, 20, 1);
        String name = ui.fit(setting.name, Face.MEDIUM, 13, label - 24);
        float line = setting.about.isEmpty() ? cy : cy - 8;
        ui.text(name, Face.MEDIUM, 13, x + 16, line, 0xEBFFFFFF);
        if (!setting.about.isEmpty()) {
            ui.text(ui.fit(setting.about, Face.MEDIUM, 11, label), Face.MEDIUM, 11, x + 16, cy + 9, FAINT);
        }
        if (reset > 0.02f) {
            float rx = x + 16 + ui.width(name, Face.MEDIUM, 13) + 16;
            ui.icon(Icon.RESET, 13, rx, line, Ui.alpha(0xFFFFFF, 0.62f * reset));
            if (ui.clicked("undo!" + setting.id, rx - 10, line - 10, 20, 20)) {
                host.click();
                setting.reset();
                field.blur();
            }
        }

        if (setting instanceof Setting.Toggle toggle) {
            boolean switched = toggle(toggle, right - 40, cy - 11, accent);
            if (!switched && ui.clicked(toggle, x, y, w, base)) flip(toggle);
        } else if (setting instanceof Setting.Range range) {
            range(range, right - 232, cy, accent);
        } else if (setting instanceof Setting.Choice choice) {
            if (segmented(choice, w)) segments(choice, right - room, cy, room, accent);
            else list(choice, x, y, w, base, room, accent);
        } else if (setting instanceof Setting.Words words) {
            words(words, words.value(), right - room, cy, room, words.limit());
        } else if (setting instanceof Setting.Paint paint) {
            paint(paint, x, y, w, base, accent);
        } else if (setting instanceof Setting.Pixels pixels) {
            drawing(pixels, x, y, w, base, accent);
        } else if (setting instanceof Setting.Action action) {
            if (button(action, action.label(), null, right - room, cy - 15, room, 30, 15, 0x22FFFFFF)) action.run();
        }
    }

    /** What a setting's control takes up at the right end of its row. */
    private float room(Setting setting, float w) {
        if (setting instanceof Setting.Toggle) return 40;
        if (setting instanceof Setting.Range) return 232;
        if (setting instanceof Setting.Choice choice) return choiceWidth(choice, w);
        if (setting instanceof Setting.Words) return Math.min(260, w * 0.45f);
        if (setting instanceof Setting.Paint) return 118;
        if (setting instanceof Setting.Pixels) return 46;
        return ui.width(((Setting.Action) setting).label(), Face.MEDIUM, 12) + 28;
    }

    // --- Controls ---

    private void flip(Setting.Toggle toggle) {
        host.click();
        if (!toggle.locked()) toggle.set(!toggle.on());
    }

    /** A switch, 40 by 22. Returns whether the pointer is busy with it. */
    private boolean toggle(Setting.Toggle toggle, float x, float y, int accent) {
        String id = "switch:" + toggle.id;
        boolean on = toggle.on() && !toggle.locked();
        boolean clicked = ui.clicked(id, x - 6, y - 7, 52, 36);
        boolean held = ui.held(id);
        float at = ui.spring(id, on ? 1 : 0, 24, 0.68f);
        float press = ui.spring(id + ":press", held ? 1 : 0, 26, 0.8f);
        float lit = Ui.clamp(at, 0, 1);
        float strength = toggle.locked() ? 0.4f : 1;
        ui.shape(Shapes.WELL, x, y, 40, 22, 11, Ui.mix(0x3D101418, Ui.alpha(accent, 1), lit), strength, 0, 0, held ? 1 : 0);
        float stretch = Math.min(Math.abs(ui.speed(id)) * 0.55f, 6) + press * 4;
        float width = 23 + stretch;
        float height = 17 + press * 7;
        float left = x + 2.5f + Ui.clamp(at, -0.05f, 1.05f) * (40 - 5 - 23) - stretch * Ui.clamp(at, 0, 1);
        ui.shape(Shapes.KNOB, left, y + 11 - height / 2, width, height, height / 2, 0xFFFFFFFF, strength, press * 0.85f, 0, 0);
        if (clicked) flip(toggle);
        return held || clicked;
    }

    private void range(Setting.Range range, float x, float cy, int accent) {
        float track = 168;
        double span = range.max - range.min;
        boolean held = ui.dragging(range, x - 8, cy - 14, track + 16, 28);
        if (held) {
            double value = range.min + Ui.clamp((ui.mouseX - x - 9) / (track - 18), 0, 1) * span;
            value = range.min + Math.round((value - range.min) / range.step) * range.step;
            value = Math.max(range.min, Math.min(range.max, value));
            if (value != range.value()) range.set(value);
        }
        float share = span <= 0 ? 0 : Ui.clamp((float) ((range.value() - range.min) / span), 0, 1);
        float at = ui.spring(range, share, held ? 60 : 26, 1);
        float press = ui.spring("press:" + range.id, held ? 1 : 0, 26, 0.75f);
        float knob = x + 9 + at * (track - 18);
        ui.shape(Shapes.WELL, x, cy - 3, track, 6, 3, 0x4D101418, 1, 0, 0, 0);
        ui.fill(x, cy - 3, knob - x, 6, 3, Ui.alpha(accent, 1), 0.5f, 0);
        float width = 22 + press * 10;
        float height = 16 + press * 6;
        ui.shape(Shapes.KNOB, knob - width / 2, cy - height / 2, width, height, height / 2, 0xFFFFFFFF, 1, press * 0.85f, 0, 0);
        String text = range.text();
        ui.text(text, Face.MEDIUM, 12, x + 232 - ui.width(text, Face.MEDIUM, 12), cy, SOFT);
    }

    private float choiceWidth(Setting.Choice choice, float w) {
        if (segmented(choice, w)) return segments(choice.labels());
        String chosen = choice.labels().isEmpty() ? "" : choice.labels().get(Math.max(0, choice.chosen()));
        return Ui.clamp(ui.width(chosen, Face.MEDIUM, 12) + 50, 100, w * 0.5f);
    }

    /** Few short options lie side by side; more unfold into a page of their own under the row. */
    private boolean segmented(Setting.Choice choice, float w) {
        List<String> labels = choice.labels();
        return labels.size() <= 4 && segments(labels) <= w * 0.55f;
    }

    private float segments(List<String> labels) {
        float widest = 0;
        for (String label : labels) widest = Math.max(widest, ui.width(label, Face.MEDIUM, 12));
        return (widest + 22) * labels.size() + 6;
    }

    /** Options side by side with a drop sliding between them. */
    private void segments(Setting.Choice choice, float x, float cy, float w, int accent) {
        List<String> labels = choice.labels();
        int chosen = Math.max(0, choice.chosen());
        ui.shape(Shapes.WELL, x, cy - 15, w, 30, 15, 0x33101418, 1, 0, 0, 0);
        float each = (w - 6) / labels.size();
        float at = ui.spring(choice, chosen, 22, 0.75f);
        float stretch = Math.min(Math.abs(ui.speed(choice)) * 1.4f, 16);
        ui.fill(x + 3 + at * each - stretch / 2, cy - 12, each + stretch, 24, 12, Ui.alpha(accent, 0.85f), 1, 0);
        for (int i = 0; i < labels.size(); i++) {
            float sx = x + 3 + i * each;
            boolean over = ui.over(sx, cy - 15, each, 30);
            ui.centred(labels.get(i), Face.MEDIUM, 12, sx + each / 2, cy, i == chosen || over ? WHITE : SOFT);
            if (ui.clicked(choice.id + "#" + i, sx, cy - 15, each, 30) && i != chosen) {
                host.click();
                choice.choose(i);
            }
        }
    }

    private void list(Setting.Choice choice, float x, float y, float w, float base, float room, int accent) {
        float right = x + w - 16;
        float cy = y + base / 2;
        List<String> labels = choice.labels();
        float glow = ui.hoverGlow(choice, ui.over(x, y, w, base) || unfolded == choice);
        ui.shape(Shapes.WELL, right - room, cy - 15, room, 30, 15, Ui.mix(0x33101418, 0x4D101418, glow), 1, 0, 0, glow);
        if (!labels.isEmpty()) {
            String chosen = ui.fit(labels.get(Math.max(0, choice.chosen())), Face.MEDIUM, 12, room - 46);
            ui.text(chosen, Face.MEDIUM, 12, right - room + 15, cy, WHITE);
        }
        ui.icon(Icon.DOWN, 14, right - 18, cy, Ui.mix(SOFT, WHITE, glow));
        folds(choice, x, y, w, base);

        float part = unfoldedPart(choice);
        if (part <= 0) return;
        float before = ui.opacity;
        ui.opacity *= part;
        chips(choice, x + 16, y + base, w - 32, accent, true);
        ui.opacity = before;
    }

    /** All options of a long choice, flowing like words on a page. Returns how tall they are. */
    private float chips(Setting.Choice choice, float x, float y, float w, int accent, boolean draw) {
        List<String> labels = choice.labels();
        int chosen = Math.max(0, choice.chosen());
        float at = 0;
        float down = 0;
        for (int i = 0; i < labels.size(); i++) {
            float width = Math.min(w, ui.width(labels.get(i), Face.MEDIUM, 12) + 26);
            if (at > 0 && at + width > w) {
                at = 0;
                down += 36;
            }
            if (draw && ui.visible(y + down, 30)) {
                String id = choice.id + "#" + i;
                float glow = ui.hoverGlow(id, ui.over(x + at, y + down, width, 30));
                float lit = ui.spring("chip:" + id, i == chosen ? 1 : 0, 20, 1);
                ui.fill(x + at, y + down, width, 30, 15, Ui.mix(Ui.alpha(0xFFFFFF, 0.09f + 0.12f * glow), Ui.alpha(accent, 0.9f), lit),
                        0.8f * Math.max(glow, lit), 0);
                ui.centred(ui.fit(labels.get(i), Face.MEDIUM, 12, width - 16), Face.MEDIUM, 12, x + at + width / 2, y + down + 15,
                        i == chosen || glow > 0.5f ? WHITE : 0xD9FFFFFF);
                if (ui.clicked(id, x + at, y + down, width, 30)) {
                    host.click();
                    choice.choose(i);
                }
            }
            at += width + 6;
        }
        return down + 30;
    }

    private void drawing(Setting.Pixels drawing, float x, float y, float w, float base, int accent) {
        float right = x + w - 16;
        float cy = y + base / 2;
        ui.shape(Shapes.WELL, right - 40, cy - 17, 40, 34, 10, 0x4D101418, 1, 0, 0, 0);
        editor.thumbnail(drawing.pixels(), drawing.size, right - 37, cy - 17, 34);
        folds(drawing, x, y, w, base);
        float part = unfoldedPart(drawing);
        if (part <= 0) return;
        float before = ui.opacity;
        ui.opacity *= part;
        editor.draw(drawing, x + 16, y + base, w - 32, accent);
        ui.opacity = before;
    }

    private void words(Object id, String value, float x, float cy, float w, int limit) {
        boolean open = field.open(id);
        ui.shape(Shapes.WELL, x, cy - 15, w, 30, 15, open ? 0x59101418 : 0x33101418, 1, 0, 0, open ? 1 : 0);
        typed(value, open, x + 13, cy, w - 26);
        if (ui.pressed) {
            boolean here = ui.over(x, cy - 15, w, 30);
            if (here && !open) field.focus(id, value, limit);
            else if (!here && open) field.blur();
        }
    }

    /** The text of a field. While typing, its end stays in view and the caret blinks. */
    private void typed(String value, boolean open, float x, float cy, float room) {
        if (!open) {
            ui.text(ui.fit(value, Face.MEDIUM, 12, room), Face.MEDIUM, 12, x, cy, WHITE);
            return;
        }
        int from = 0;
        while (from < field.caret && ui.width(field.text.substring(from, field.caret), Face.MEDIUM, 12) > room - 4) {
            from = field.text.offsetByCodePoints(from, 1);
        }
        String shown = field.text.substring(from);
        while (!shown.isEmpty() && ui.width(shown, Face.MEDIUM, 12) > room) {
            shown = shown.substring(0, shown.offsetByCodePoints(shown.length(), -1));
        }
        if (field.all && !shown.isEmpty()) {
            ui.fill(x - 2, cy - 9, ui.width(shown, Face.MEDIUM, 12) + 4, 18, 5, Ui.alpha(look.accent(), 0.6f), 0, 0);
        }
        ui.text(shown, Face.MEDIUM, 12, x, cy, WHITE);
        if (seconds % 1.06f < 0.6f) {
            float at = x + ui.width(field.text.substring(from, field.caret), Face.MEDIUM, 12);
            float px = Math.round(at * ui.unit);
            ui.canvas.rect(px, Math.round((cy - 8) * ui.unit), px + Math.max(1, Math.round(ui.unit)),
                    Math.round((cy + 8) * ui.unit), WHITE);
        }
    }

    private void paint(Setting.Paint paint, float x, float y, float w, float base, int accent) {
        float right = x + w - 16;
        float cy = y + base / 2;
        int argb = paint.argb();
        String hex = String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
        ui.text(hex, Face.MEDIUM, 12, right - 50 - ui.width(hex, Face.MEDIUM, 12), cy, SOFT);
        ui.shape(Shapes.SWATCH, right - 40, cy - 11, 40, 22, 11, argb, 1, 0, 0, 0);
        if (folds(paint, x, y, w, base)) hsv(argb);
        boolean here = unfolded == paint;
        float part = unfoldedPart(paint);
        if (part <= 0) return;
        float before = ui.opacity;
        ui.opacity *= part;
        float top = y + base;
        float left = x + 16;
        float box = w - 32 - 168;
        if (here && !same(argb)) hsv(argb);

        ui.shape(Shapes.SHADES, left, top, box, 158, 14, 0, 1, hue, 0, 0);
        if (ui.dragging("shades", left, top, box, 158)) {
            saturation = Ui.clamp((ui.mouseX - left) / box, 0, 1);
            brightness = 1 - Ui.clamp((ui.mouseY - top) / 158, 0, 1);
            paint.set(colour(argb));
        }
        ring(left + saturation * box, top + (1 - brightness) * 158, argb);

        float sx = left + box + 16;
        float sw = 152;
        ui.shape(Shapes.HUES, sx, top + 4, sw, 14, 7, 0, 1, 0, 0, 0);
        if (ui.dragging("hues", sx, top - 2, sw, 26)) {
            hue = Ui.clamp((ui.mouseX - sx) / sw, 0, 0.999f);
            paint.set(colour(argb));
        }
        ring(sx + hue * sw, top + 11, argb | 0xFF000000);

        ui.shape(Shapes.OPACITIES, sx, top + 34, sw, 14, 7, argb | 0xFF000000, 1, 0, 0, 0);
        if (ui.dragging("opacity", sx, top + 28, sw, 26)) {
            float alpha = Ui.clamp((ui.mouseX - sx) / sw, 0, 1);
            paint.set(argb & 0xFFFFFF | Math.round(alpha * 255) << 24);
        }
        ring(sx + (argb >>> 24) / 255f * sw, top + 41, argb);

        String full = String.format(Locale.ROOT, "#%06X%02X", argb & 0xFFFFFF, argb >>> 24);
        words("hex", field.open("hex") ? field.text : full.substring(0, 7), sx, top + 80, sw, 9);
        if (paint.cycles()) {
            ui.text(Lang.get("pisankus.glass.rainbow"), Face.MEDIUM, 12, sx + 2, top + 120, SOFT);
            boolean on = paint.cycling();
            toggle(new Setting.Toggle("rainbow:" + paint.id, "", "") {
                @Override
                public boolean on() {
                    return on;
                }

                @Override
                public void set(boolean value) {
                    paint.cycle(value);
                }
            }, sx + sw - 40, top + 109, accent);
        }
        ui.opacity = before;
    }

    private void ring(float cx, float cy, int argb) {
        ui.shape(Shapes.KNOB, cx - 9, cy - 9, 18, 18, 9, 0xFFFFFFFF, 1, 0, 0, 0);
        ui.fill(cx - 6.5f, cy - 6.5f, 13, 13, 6.5f, argb | 0xFF000000, 0, 0);
    }

    // The picker keeps its own hue: black and grey have none, and it must not jump to red when passing them.
    private float hue;
    private float saturation;
    private float brightness;

    private void hsv(int argb) {
        float[] parts = Ui.hsv(argb);
        if (parts[1] > 0 && parts[2] > 0) hue = parts[0];
        if (parts[2] > 0) saturation = parts[1];
        brightness = parts[2];
    }

    private int colour(int old) {
        return Ui.rgb(hue, saturation, brightness) | old & 0xFF000000;
    }

    private boolean same(int argb) {
        int mine = colour(argb);
        for (int shift = 0; shift < 24; shift += 8) {
            if (Math.abs((mine >> shift & 255) - (argb >> shift & 255)) > 2) return false;
        }
        return true;
    }

    private void search(float x, float y, float w) {
        boolean open = field.open("search");
        float cy = y + 17;
        float glow = ui.hoverGlow("search", ui.over(x, y, w, 34) || open);
        ui.shape(Shapes.WELL, x, y, w, 34, 17, Ui.mix(0x2E101418, 0x4D101418, glow), 1, 0, 0, glow);
        ui.icon(Icon.SEARCH, 15, x + 18, cy, SOFT);
        if (!open && query.isEmpty()) {
            ui.text(Lang.get("pisankus.glass.search"), Face.MEDIUM, 12.5f, x + 33, cy, FAINT);
        } else {
            typed(query, open, x + 33, cy, w - 62);
        }
        boolean clear = !query.isEmpty();
        if (clear) {
            ui.icon(Icon.CLOSE, 13, x + w - 18, cy, SOFT);
            if (ui.clicked("clear", x + w - 32, y, 32, 34)) {
                query = "";
                field.blur();
                return;
            }
        }
        if (ui.pressed) {
            boolean here = ui.over(x, y, w, 34);
            if (here && !open) field.focus("search", query, 40);
            else if (!here && open) field.blur();
        }
    }

    private boolean round(Object id, String icon, float x, float y) {
        return button(id, "", icon, x, y, 34, 34, 17, 0x1FFFFFFF);
    }

    private boolean button(Object id, String label, String icon, float x, float y, float w, float h, float radius, int argb) {
        boolean over = ui.over(x, y, w, h);
        boolean clicked = ui.clicked(id, x, y, w, h);
        float glow = ui.hoverGlow(id, over);
        float press = ui.spring("press:" + id, ui.held(id) ? 1 : 0, 28, 0.7f);
        float grow = press * 1.5f;
        ui.fill(x - grow, y - grow, w + grow * 2, h + grow * 2, radius + grow,
                Ui.mix(argb, Ui.alpha(argb, (argb >>> 24) / 255f + 0.14f), Math.max(glow, press)), 1, glow);
        float cy = y + h / 2;
        float text = label.isEmpty() ? 0 : ui.width(label, Face.MEDIUM, 12.5f);
        float mark = icon == null ? 0 : 16;
        float gap = text > 0 && mark > 0 ? 8 : 0;
        float at = x + (w - text - mark - gap) / 2;
        if (icon != null) ui.icon(icon, 16, at + 8, cy, WHITE);
        if (text > 0) ui.text(label, Face.MEDIUM, 12.5f, at + mark + gap, cy, WHITE);
        if (clicked) host.click();
        return clicked;
    }
}
