package com.pisankus.glass.mc;

import com.mojang.blaze3d.platform.InputConstants;
import com.pisankus.glass.axolotl.AxolotlSource;
import com.pisankus.glass.model.Effects;
import com.pisankus.glass.model.MotionBlur;
import com.pisankus.glass.ui.Host;
import com.pisankus.glass.ui.Menu;
import io.github.axolotlclient.AxolotlClientCommon;
import io.github.axolotlclient.AxolotlClientConfig.api.options.OptionCategory;
import io.github.axolotlclient.AxolotlClientConfig.api.ui.ConfigUI;
import io.github.axolotlclient.modules.hud.HudEditScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** The game's side of {@link Menu}: hands it input and a canvas, and does what it asks for. */
final class GlassScreen extends Screen implements Host {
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

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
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
            graphics.blurBeforeThisStratum();
            int scale = minecraft.getWindow().getGuiScale();
            menu.pointer((float) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()) * scale,
                    (float) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()) * scale);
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

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) menu.press();
        else if (event.button() == InputConstants.MOUSE_BUTTON_4) menu.key(Menu.Key.BACK);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) menu.release();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double amount) {
        menu.scroll((float) amount);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        menu.type(event.codepointAsString());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        Menu.Key key = translate(event);
        if (key != null) {
            menu.key(key);
            return true;
        }
        // The key that opened the menu closes it again.
        KeyMapping opener = KeyMapping.get("key.openHud");
        if (!menu.typing() && opener != null && opener.matches(event)) {
            menu.close();
            return true;
        }
        return false;
    }

    private static Menu.Key translate(KeyEvent event) {
        if (event.isSelectAll()) return Menu.Key.ALL;
        if (event.isPaste()) return Menu.Key.PASTE;
        int key = event.key();
        if (key == InputConstants.KEY_F && event.hasControlDownWithQuirk()) return Menu.Key.FIND;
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
        OptionCategory shown = category instanceof OptionCategory known ? known : AxolotlClientCommon.getInstance().getConfigManager().getRoot();
        Screen back = leaving ? parent : this;
        ScreenSwap.show(ConfigUI.getInstance().getScreen(HudEditScreen.class.getClassLoader(), shown, back));
        last = 0;
    }

    @Override
    public void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.35f, 0.18f));
    }

    @Override
    public void typing(boolean active) {
        //@26 minecraft.onTextInputFocusChange(this, active);
        Phone.tell(active ? Phone.KEYBOARD : Phone.KEYBOARD_AWAY);
    }

    @Override
    public String clipboard() {
        return minecraft.keyboardHandler.getClipboard();
    }

    @Override
    public float guiScale() {
        return minecraft.getWindow().getGuiScale();
    }

    @Override
    public boolean touch() {
        return GlassMod.TOUCH;
    }
}
