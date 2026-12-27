//? >=1.21.9
package com.pisankus.glass.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.pisankus.glass.model.Features;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Shows what the player switched on here, without F3. */
@Mixin(net.minecraft.client.gui.components.debug.DebugScreenEntryList.class)
abstract class DebugEntriesMixin {
    @ModifyReturnValue(method = "isCurrentlyEnabled", at = @At("RETURN"))
    private boolean pisankusGlass$shown(boolean shown, net.minecraft.resources.ResourceKey<?> entry) {
        return shown || Features.HITBOXES.on() && entry.equals(net.minecraft.client.gui.components.debug.DebugScreenEntries.ENTITY_HITBOXES)
                || Features.BORDERS.on() && entry.equals(net.minecraft.client.gui.components.debug.DebugScreenEntries.CHUNK_BORDERS);
    }
}
//? end
