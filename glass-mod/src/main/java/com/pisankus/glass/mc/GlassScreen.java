package com.pisankus.glass.mc;

import com.mojang.blaze3d.platform.InputConstants;
import com.pisankus.glass.model.Cards;
import com.pisankus.glass.model.Crosshair;
import com.pisankus.glass.ui.Host;
import com.pisankus.glass.ui.Menu;
import com.pisankus.glass.ui.Ui;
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
        menu = new Menu(this, GlassMod.look, Cards.sections(GlassMod.look));
        Crosshair.guiScale = guiScale();
    }

    @Override
    protected void init() {
        super.init();
        Phone.tell(Phone.MENU_OPEN);
    }

    /** Opens on the page of a feature. */
    GlassScreen show(Object feature) {
        menu.show(feature);
        return this;
    }

    //? >=1.20.2
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics/*, int mouseX, int mouseY, float delta*/) {
    //? else
    //~ @Override
    //~ public void extractBackground(GuiGraphicsExtractor graphics) {
    //? end
        // The glass is the background; the game's own blur and dimming would cover the world it refracts.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics/*, int mouseX, int mouseY, float delta*/) {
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
            if (!Ui.plain) GlassRenderer.queue(menu.shapes());
        } catch (Throwable failure) {
            // The next frame does without the glass; without that either, there is no menu to be had.
            leaving = Ui.plain;
            Screens.plain(failure);
            if (leaving) minecraft.execute(() -> minecraft.gui.setScreen(parent));
            return;
        } finally {
            canvas.end();
        }
        if (!open) {
            leaving = true;
            minecraft.execute(() -> minecraft.gui.setScreen(parent));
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
        return pressed(translate(event), Keys.MENU.mapping.matches(event));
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
    //~     Menu.Key meant = isSelectAll(key) ? Menu.Key.ALL : isPaste(key) ? Menu.Key.PASTE : translate(key, hasControlDown());
    //~     return pressed(meant, Keys.MENU.mapping.matches(key, scan));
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
        GlassMod.save();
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
        minecraft.gui.setScreen(new GlassHudEditor(this));
        last = 0;
    }

    @Override
    public void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.35f, 0.18f));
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
        // Asked for while the screen is being made, and up to 1.21.10 it only gets to know the game afterwards.
        return (float) net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
    }

    @Override
    public boolean touch() {
        return GlassMod.TOUCH;
    }
}
