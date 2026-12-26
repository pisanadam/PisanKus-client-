package com.pisankus.glass.mixin;

import com.pisankus.glass.mc.Talk;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(net.minecraft.client.gui.components.ChatComponent.class)
abstract class ChatMixin {
    //? >=26.1
    @ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    //? or >=1.19.1
    //~ @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    //? else
    //~ @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;I)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    //? end
    private Component pisankusGlass$arrived(Component message) {
        return Talk.arrived(message);
    }
}
