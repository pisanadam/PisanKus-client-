//? >=1.21
//? else
//~ package com.pisankus.glass.mixin;
//~
//~ import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
//~ import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//~ import com.pisankus.glass.mc.GameHud;
//~ import com.pisankus.glass.model.Features;
//~ import com.pisankus.glass.model.hud.Hud;
//~ import net.minecraft.client.Minecraft;
//~ import net.minecraft.client.gui.GuiGraphicsExtractor;
//~ import net.minecraft.client.gui.components.ChatComponent;
//~ import net.minecraft.client.gui.screens.ChatScreen;
//~ import org.spongepowered.asm.mixin.Mixin;
//~
//~ /** Later versions have a method of the HUD for this, see HudMixin. */
//~ @Mixin(ChatComponent.class)
//~ abstract class ChatBoxMixin {
//~     @WrapMethod(method = "render")
    //? >=1.20
//~     private void pisankusGlass$moved(GuiGraphicsExtractor graphics, int ticks, int mouseX, int mouseY, Operation<Void> original) {
//~         if (Features.HIDE_CHAT.on() && !(Minecraft.getInstance().gui.screen() instanceof ChatScreen)) return;
//~         GameHud.moved(graphics, Hud.CHAT, () -> original.call(graphics, ticks, mouseX, mouseY));
//~     }
    //? else
//~     private void pisankusGlass$moved(GuiGraphicsExtractor graphics, int ticks, Operation<Void> original) {
//~         if (Features.HIDE_CHAT.on() && !(Minecraft.getInstance().gui.screen() instanceof ChatScreen)) return;
//~         GameHud.moved(graphics, Hud.CHAT, () -> original.call(graphics, ticks));
//~     }
    //? end
//~ }
//? end
