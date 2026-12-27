package com.pisankus.glass.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Plays a sound of the game from the menu, through the same changes a fight would play it with. */
final class SoundPreview {
    private static SoundInstance last;

    static boolean known(String id) {
        return BuiltInRegistries.SOUND_EVENT.containsKey(Identifier.withDefaultNamespace(id));
    }

    static void play(String id) {
        SoundEvent event = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id));
        var sounds = Minecraft.getInstance().getSoundManager();
        // Rain and portals go on for a while; the next try should not play on top of them.
        if (last != null) sounds.stop(last);
        last = SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(event), 1, 1);
        sounds.play(last);
    }

    private SoundPreview() {
    }
}
