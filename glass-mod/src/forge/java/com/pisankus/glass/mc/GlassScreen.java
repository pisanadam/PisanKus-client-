package com.pisankus.glass.mc;

import cc.polyfrost.oneconfig.config.data.Mod;
import com.pisankus.glass.model.Effects;
import com.pisankus.glass.model.OwnSounds;
import com.pisankus.glass.model.Store;
import com.pisankus.glass.polyfrost.OneConfigSource;
import com.pisankus.glass.ui.Host;
import com.pisankus.glass.ui.Menu;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;

/** The game's side of {@link Menu}: hands it input and a canvas, and does what it asks for. */
final class GlassScreen extends GuiScreen implements Host {
    private static final int SIDE_BUTTON = 3;
    private final GuiScreen parent;
    private final Menu menu;
    private final GameCanvas canvas = new GameCanvas();
    private long last;
    private boolean leaving;

    GlassScreen(GuiScreen parent) {
        this.parent = parent;
        Words.load();
        menu = new Menu(this, GlassMod.look, OneConfigSource.sections(this, GlassMod.look));
    }

    @Override
    public void initGui() {
        //? >=1.12
        //? else
        //~ // "Press 'E' to open your inventory" stays until the player does, right on top of the search and the cross.
        //~ mc.guiAchievement.clearAchievements();
        //? end
        Keyboard.enableRepeatEvents(true);
        Phone.tell(Phone.MENU_OPEN);
    }

    /** Starts on the page of a mod; false when the menu has none for it. */
    boolean show(Mod mod) {
        return OneConfigSource.origins(mod).stream().anyMatch(menu::show);
    }

    boolean showHud(Object hud) {
        return menu.show(hud);
    }

    void toggle() {
        if (!menu.typing()) menu.close();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float delta) {
        OwnSounds.look();
        if (leaving) return;
        long now = System.nanoTime();
        float passed = last == 0 ? 0 : (now - last) / 1e9f;
        last = now;
        canvas.begin();
        boolean open;
        try {
            menu.pointer(canvas.pointerX(), canvas.pointerY());
            open = menu.frame(canvas, passed);
            GlassRenderer.queue(menu.shapes());
        } catch (Throwable failure) {
            leaving = true;
            ScreenSwap.disable(failure);
            mc.addScheduledTask(() -> openOriginal(null));
            return;
        } finally {
            canvas.end();
        }
        if (!open) {
            leaving = true;
            mc.addScheduledTask(() -> ScreenSwap.show(parent));
        }
    }

    // The game's own way of handing over clicks loses the wheel and rounds the place, so both are read here.
    @Override
    public void handleMouseInput() throws IOException {
        int button = Mouse.getEventButton();
        if (button >= 0) {
            if (Mouse.getEventButtonState()) pressed(button);
            else if (button == 0) menu.release();
        }
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) menu.scroll(wheel / 120f);
    }

    private void pressed(int button) {
        if (OneConfigSource.recording(button - 100)) return;
        if (button == 0) menu.press();
        else if (button == SIDE_BUTTON) menu.key(Menu.Key.BACK);
    }

    @Override
    protected void keyTyped(char typed, int key) {
        if (OneConfigSource.recording(key == Keyboard.KEY_ESCAPE ? 0 : key)) return;
        if (ScreenSwap.opener(key) && !menu.typing()) {
            menu.close();
            return;
        }
        Menu.Key meant = translate(key);
        if (meant != null) menu.key(meant);
        else if (typed >= ' ' && typed != 127) menu.type(String.valueOf(typed));
    }

    private static Menu.Key translate(int key) {
        if (isCtrlKeyDown()) {
            if (key == Keyboard.KEY_F) return Menu.Key.FIND;
            if (key == Keyboard.KEY_A) return Menu.Key.ALL;
            if (key == Keyboard.KEY_V) return Menu.Key.PASTE;
        }
        return switch (key) {
            case Keyboard.KEY_ESCAPE -> Menu.Key.ESCAPE;
            case Keyboard.KEY_RETURN, Keyboard.KEY_NUMPADENTER -> Menu.Key.ENTER;
            case Keyboard.KEY_BACK -> Menu.Key.BACKSPACE;
            case Keyboard.KEY_DELETE -> Menu.Key.DELETE;
            case Keyboard.KEY_LEFT -> Menu.Key.LEFT;
            case Keyboard.KEY_RIGHT -> Menu.Key.RIGHT;
            case Keyboard.KEY_HOME -> Menu.Key.HOME;
            case Keyboard.KEY_END -> Menu.Key.END;
            default -> null;
        };
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        // Saved whichever way the screen goes away, being kicked from the server included.
        try {
            OneConfigSource.save();
            GlassMod.look.save();
            Effects.save();
            Store.save();
        } catch (RuntimeException failure) {
            GlassMod.LOG.error("Could not save the settings", failure);
        }
        ScreenSwap.left();
        Phone.tell(Phone.MENU_CLOSED);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    // --- What the menu asks for ---

    @Override
    public void close() {
        menu.close();
    }

    @Override
    public void editHud() {
        ScreenSwap.show(new GlassHudEditor(this));
        last = 0;
    }

    @Override
    public void openOriginal(Object category) {
        ScreenSwap.showOriginal(OneConfigSource.original(category));
        last = 0;
    }

    @Override
    public void click() {
        SoundSwap.click();
    }

    @Override
    public void typing(boolean active) {
        Phone.tell(active ? Phone.KEYBOARD : Phone.KEYBOARD_AWAY);
    }

    @Override
    public String clipboard() {
        return getClipboardString();
    }

    @Override
    public float guiScale() {
        return Game.guiScale();
    }

    @Override
    public boolean touch() {
        return GlassMod.TOUCH;
    }
}
