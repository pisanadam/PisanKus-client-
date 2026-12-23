package com.pisankus.glass.mc;

import com.mojang.blaze3d.platform.InputConstants;
import com.pisankus.glass.axolotl.AxolotlSource;
import com.pisankus.glass.model.Effects;
import com.pisankus.glass.model.MotionBlur;
import com.pisankus.glass.ui.Host;
import com.pisankus.glass.ui.Menu;
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
//? >=1.21.9
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//? end
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** The game's side of {@link Menu}: hands it input and a canvas, and does what it asks for. */
final class GlassScreen extends Screen implements Host {
    //? >=1.21.11
    private static final int SIDE_BUTTON = InputConstants.MOUSE_BUTTON_4;
    //? else
    //~ private static final int SIDE_BUTTON = org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_4;
    //? end
    private final Screen parent;
    private final Menu menu;
    private final GameCanvas canvas = new GameCanvas();
    private long last;
    private boolean leaving;

    GlassScreen(Screen parent) {
        super(Component.translatable("pisankus.glass.title"));
        this.parent = parent;
        menu = new Menu(this, GlassMod.look, AxolotlSource.sections(this, GlassMod.look));
    }

    @Override
    protected void init() {
        super.init();
        Phone.tell(Phone.MENU_OPEN);
    }

    boolean show(OptionCategory category) {
        return menu.show(category);
    }

    //? >=1.20.2
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
    //? else
    //~ @Override
    //~ public void extractBackground(GuiGraphicsExtractor graphics) {
    //? end
        // The glass is the background; the game's own blur and dimming would cover the world it refracts.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (leaving) return;
        long now = System.nanoTime();
        float passed = last == 0 ? 0 : (now - last) / 1e9f;
        last = now;
        canvas.on(graphics).begin();
        boolean open;
        try {
            canvas.glassHere();
            menu.pointer(canvas.pointerX(), canvas.pointerY());
            open = menu.frame(canvas, passed);
            GlassRenderer.queue(menu.shapes());
        } catch (Throwable failure) {
            leaving = true;
            ScreenSwap.disable(failure);
            minecraft.execute(() -> openOriginal(null));
            return;
        } finally {
            canvas.end();
        }
        if (!open) {
            leaving = true;
            minecraft.execute(() -> ScreenSwap.show(parent));
        }
    }

    //? >=1.21.9
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return pressed(event.button());
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return released(event.button());
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        menu.type(event.codepointAsString());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        KeyMapping opener = opener();
        return pressed(translate(event), opener != null && opener.matches(event));
    }

    private static Menu.Key translate(KeyEvent event) {
        if (event.isSelectAll()) return Menu.Key.ALL;
        if (event.isPaste()) return Menu.Key.PASTE;
        return translate(event.key(), event.hasControlDownWithQuirk());
    }
    //? else
    //~ @Override
    //~ public boolean mouseClicked(double x, double y, int button) {
    //~     return pressed(button);
    //~ }
    //~
    //~ @Override
    //~ public boolean mouseReleased(double x, double y, int button) {
    //~     return released(button);
    //~ }
    //~
    //~ @Override
    //~ public boolean charTyped(char typed, int modifiers) {
    //~     menu.type(String.valueOf(typed));
    //~     return true;
    //~ }
    //~
    //~ @Override
    //~ public boolean keyPressed(int key, int scan, int modifiers) {
    //~     KeyMapping opener = opener();
    //~     Menu.Key meant = isSelectAll(key) ? Menu.Key.ALL : isPaste(key) ? Menu.Key.PASTE : translate(key, hasControlDown());
    //~     return pressed(meant, opener != null && opener.matches(key, scan));
    //~ }
    //? end

    private boolean pressed(int button) {
        if (button == InputConstants.MOUSE_BUTTON_LEFT) menu.press();
        else if (button == SIDE_BUTTON) menu.key(Menu.Key.BACK);
        return true;
    }

    private boolean released(int button) {
        if (button == InputConstants.MOUSE_BUTTON_LEFT) menu.release();
        return true;
    }

    //? >=1.20.2
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double amount) {
    //? else
    //~ @Override
    //~ public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
    //? end
        menu.scroll((float) amount);
        return true;
    }

    private KeyMapping opener() {
        //? axolotl>=3.1
        KeyMapping[] keys = minecraft.options.keyMappings;
        //? else
        //~ var keys = io.github.axolotlclient.AxolotlClientConfig.options.KeyBindOption.getBindings();
        //? end
        for (KeyMapping key : keys) {
            if (key.getName().equals("key.openHud")) return key;
        }
        return null;
    }

    private boolean pressed(Menu.Key key, boolean opener) {
        if (key != null) {
            menu.key(key);
            return true;
        }
        // The key that opened the menu closes it again.
        if (menu.typing() || !opener) return false;
        menu.close();
        return true;
    }

    private static Menu.Key translate(int key, boolean control) {
        if (key == InputConstants.KEY_F && control) return Menu.Key.FIND;
        if (key == InputConstants.KEY_ESCAPE) return Menu.Key.ESCAPE;
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) return Menu.Key.ENTER;
        if (key == InputConstants.KEY_BACKSPACE) return Menu.Key.BACKSPACE;
        if (key == InputConstants.KEY_DELETE) return Menu.Key.DELETE;
        if (key == InputConstants.KEY_LEFT) return Menu.Key.LEFT;
        if (key == InputConstants.KEY_RIGHT) return Menu.Key.RIGHT;
        if (key == InputConstants.KEY_HOME) return Menu.Key.HOME;
        if (key == InputConstants.KEY_END) return Menu.Key.END;
        return null;
    }

    @Override
    public void removed() {
        // Saved whichever way the screen goes away, being kicked from the server included.
        try {
            AxolotlSource.save();
            MotionBlur.save();
            GlassMod.look.save();
            Effects.save();
        } catch (RuntimeException failure) {
            GlassMod.LOG.error("Could not save the settings", failure);
        }
        Phone.tell(Phone.MENU_CLOSED);
        super.removed();
    }

    @Override
    public void onClose() {
        menu.close();
    }

    @Override
    public boolean isPauseScreen() {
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
        OptionCategory shown = category instanceof OptionCategory known ? known : AxolotlSource.root();
        Screen back = leaving ? parent : this;
        ScreenSwap.show(ScreenSwap.original(shown, back));
        last = 0;
    }

    @Override
    public void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.35f, 0.18f));
    }

    @Override
    public void typing(boolean active) {
        //? >=26.1
        minecraft.onTextInputFocusChange(this, active);
        //? end
        Phone.tell(active ? Phone.KEYBOARD : Phone.KEYBOARD_AWAY);
    }

    @Override
    public String clipboard() {
        return minecraft.keyboardHandler.getClipboard();
    }

    @Override
    public float guiScale() {
        return (float) minecraft.getWindow().getGuiScale();
    }

    @Override
    public boolean touch() {
        return GlassMod.TOUCH;
    }
}
