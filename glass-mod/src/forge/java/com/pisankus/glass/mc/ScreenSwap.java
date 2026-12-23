package com.pisankus.glass.mc;

import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.gui.OneConfigGui;
import cc.polyfrost.oneconfig.gui.pages.ModConfigPage;
import cc.polyfrost.oneconfig.internal.config.Preferences;
import cc.polyfrost.oneconfig.internal.gui.BlurHandler;
import cc.polyfrost.oneconfig.internal.gui.HudGui;
import cc.polyfrost.oneconfig.libs.universal.UKeyboard;
import com.pisankus.glass.model.Lang;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Keyboard;

import java.lang.reflect.Field;
import java.util.List;

/** Puts the glass menu in the place of OneConfig's own screens, wherever they are opened from. */
public final class ScreenSwap {
    private static final int BUTTON = 0x9155;
    private static boolean enabled = true;
    /** Set while a screen is opened that must stay the way it is. */
    private static boolean original;
    private static Field page;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onOpen(GuiOpenEvent event) {
        //? >=1.12
        GuiScreen next = event.getGui();
        //? else
        //~ GuiScreen next = event.gui;
        //? end
        if (!enabled || original || !(next instanceof OneConfigGui)) return;
        GuiScreen current = Minecraft.getMinecraft().currentScreen;
        // Inside OneConfig's own screens the player asked for them.
        if (current instanceof OneConfigGui || current instanceof HudGui) return;
        if (current instanceof GlassScreen) {
            // The key that opened the menu closes it again.
            ((GlassScreen) current).toggle();
            event.setCanceled(true);
            return;
        }
        try {
            GuiScreen swapped = swap((OneConfigGui) next, current);
            //? >=1.12
            event.setGui(swapped);
            //? else
            //~ event.gui = swapped;
            //? end
            // OneConfig has already begun to blur the whole game for its own screen. The glass does that by itself.
            if (swapped != next) BlurHandler.INSTANCE.reloadBlur(null);
        } catch (Throwable failure) {
            disable(failure);
        }
    }

    private static GuiScreen swap(OneConfigGui next, GuiScreen current) throws ReflectiveOperationException {
        if (!GlassRenderer.ready()) return next;
        GlassScreen screen = new GlassScreen(current);
        Mod mod = mod(next);
        last = next;
        return mod == null || screen.show(mod) ? screen : next;
    }

    /** The mod whose page a screen was made to open on. */
    private static Mod mod(OneConfigGui screen) throws ReflectiveOperationException {
        if (page == null) {
            page = OneConfigGui.class.getDeclaredField("currentPage");
            page.setAccessible(true);
        }
        // OneConfig keeps its screen and opens it again and again. Only the first time says its page where to start.
        Object shown = page.get(screen);
        if (screen == last || !(shown instanceof ModConfigPage)) return null;
        return ((ModConfigPage) shown).getPage().mod;
    }

    /** The one opened before, by the player or by us. */
    private static OneConfigGui last;

    static void showOriginal(GuiScreen screen) {
        if (screen instanceof OneConfigGui) last = (OneConfigGui) screen;
        show(screen);
    }

    static void show(GuiScreen screen) {
        original = true;
        try {
            Minecraft.getMinecraft().displayGuiScreen(screen);
        } finally {
            original = false;
        }
    }

    // --- The key that opens the menu ---

    /** Whether a key that was pressed inside a screen is the one that opens the menu; OneConfig only looks in the game. */
    static boolean opener(int key) {
        List<Integer> keys = Preferences.oneConfigKeyBind.getKeyBinds();
        // The key itself may be up again already by the time a slow frame gets to it.
        return !Keyboard.isRepeatEvent() && keys.contains(key) && keys.stream().allMatch(held -> held == key || UKeyboard.isKeyDown(held));
    }

    /**
     * To be called when a screen goes away. OneConfig misses a key that is let go inside a screen, takes it for still
     * being held, and ignores the next press. Asking whether it is held puts that right.
     */
    static void left() {
        Preferences.oneConfigKeyBind.isActive();
    }

    static void disable(Throwable failure) {
        enabled = false;
        GlassMod.LOG.error("The glass menu failed, so the original one stays from here on", failure);
    }

    // --- A button in the pause menu, for phones, which have no right shift ---

    @SubscribeEvent
    public void onInit(GuiScreenEvent.InitGuiEvent.Post event) {
        //? >=1.12
        GuiScreen screen = event.getGui();
        List<GuiButton> buttons = event.getButtonList();
        //? else
        //~ GuiScreen screen = event.gui;
        //~ List<GuiButton> buttons = event.buttonList;
        //? end
        if (!enabled || !GlassMod.TOUCH || !(screen instanceof GuiIngameMenu)) return;
        Words.load();
        int lowest = 0;
        //? >=1.12
        for (GuiButton button : buttons) lowest = Math.max(lowest, button.y);
        //? else
        //~ for (GuiButton button : buttons) lowest = Math.max(lowest, button.yPosition);
        //? end
        buttons.add(new GuiButton(BUTTON, screen.width / 2 - 100, Math.min(lowest + 24, screen.height - 20), Lang.get("pisankus.glass.pause")));
    }

    @SubscribeEvent
    public void onPress(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        //? >=1.12
        GuiButton button = event.getButton();
        GuiScreen screen = event.getGui();
        //? else
        //~ GuiButton button = event.button;
        //~ GuiScreen screen = event.gui;
        //? end
        if (!enabled || !(screen instanceof GuiIngameMenu) || button.id != BUTTON) return;
        event.setCanceled(true);
        Minecraft.getMinecraft().displayGuiScreen(OneConfigGui.create());
    }
}
