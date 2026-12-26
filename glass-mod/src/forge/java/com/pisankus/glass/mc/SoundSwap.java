package com.pisankus.glass.mc;

import com.pisankus.glass.model.Effects;
import com.pisankus.glass.model.OwnSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.ITickableSound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
//? >=1.12
import net.minecraft.client.audio.Sound;
import net.minecraft.client.audio.SoundEventAccessor;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
//? end

import java.util.HashMap;
import java.util.Map;

/** Louder, quieter, higher, lower, or another one altogether: what the player made of the game's sounds. */
public final class SoundSwap {
    private static final Map<String, ISound> LASTING = new HashMap<>();
    private static ISound last;

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onSound(PlaySoundEvent event) {
        //? >=1.12
        ISound sound = event.getResultSound();
        //? else
        //~ ISound sound = event.result;
        //? end
        String location = sound == null ? "" : sound.getSoundLocation().toString();
        if (!location.startsWith("minecraft:")) return;
        String name = OldNames.today(location.substring(location.indexOf(':') + 1));
        float volume = Effects.volume(name);
        float pitch = Effects.pitch(name);
        String other = Effects.replacement(name);
        if (other != null && !known(other)) other = null;
        OwnSounds.Cut own = Effects.own(name);
        if (volume == 1 && pitch == 1 && other == null && own == null) return;
        ResourceLocation instead = other == null ? null : new ResourceLocation(OldNames.then(other));
        //? >=1.12
        Sound recorded = own == null ? null : OwnSound.sound(own);
        //? else
        //~ Object recorded = null;
        //~ if (own != null) instead = OwnSound.listed(own, sound.getSoundLocation());
        //? end
        ISound changed = sound instanceof ITickableSound ? new Lasting((ITickableSound) sound, volume, pitch, instead, recorded)
                : new Changed(sound, volume, pitch, instead, recorded);
        if (own != null && own.lasting()) {
            // A long recording starts again instead of playing on top of itself.
            ISound before = LASTING.put(own.name(), changed);
            if (before != null) Minecraft.getMinecraft().getSoundHandler().stopSound(before);
        }
        //? >=1.12
        event.setResultSound(changed);
        //? else
        //~ event.result = changed;
        //? end
    }

    static boolean known(String id) {
        ResourceLocation name = new ResourceLocation(OldNames.then(id));
        //? >=1.12
        return Minecraft.getMinecraft().getSoundHandler().getAccessor(name) != null;
        //? else
        //~ return Minecraft.getMinecraft().getSoundHandler().getSound(name) != null;
        //? end
    }

    static void play(String id) {
        // Rain and portals go on for a while; the next try should not play on top of them.
        if (last != null) Minecraft.getMinecraft().getSoundHandler().stopSound(last);
        last = simple(id, 1, 1);
        if (last != null) Minecraft.getMinecraft().getSoundHandler().playSound(last);
    }

    static void click() {
        ISound sound = simple("ui.button.click", 1.35f, 0.18f);
        if (sound != null) Minecraft.getMinecraft().getSoundHandler().playSound(sound);
    }

    private static ISound simple(String id, float pitch, float volume) {
        ResourceLocation name = new ResourceLocation(OldNames.then(id));
        //? >=1.12
        SoundEvent event = SoundEvent.REGISTRY.getObject(name);
        return event == null ? null : new PositionedSoundRecord(event, SoundCategory.MASTER, volume, pitch, Player.x(), Player.y(), Player.z());
        //? else
        //~ return new PositionedSoundRecord(name, volume, pitch, Player.x(), Player.y(), Player.z());
        //? end
    }

    /** In front of the title there is nobody, and the sound is heard from the middle of nowhere. */
    private static final class Player {
        private static Entity listener() {
            return Minecraft.getMinecraft().getRenderViewEntity();
        }

        static float x() {
            return listener() == null ? 0 : (float) listener().posX;
        }

        static float y() {
            return listener() == null ? 0 : (float) listener().posY;
        }

        static float z() {
            return listener() == null ? 0 : (float) listener().posZ;
        }
    }

    /** The same sound at the same place, only not quite. */
    private static class Changed implements ISound {
        private final ISound sound;
        private final float volume;
        private final float pitch;
        private final ResourceLocation instead;
        //? >=1.12
        /** Of the player's own. */
        private final Sound recorded;
        //? else
        //~ private final Object recorded;
        //? end

        Changed(ISound sound, float volume, float pitch, ResourceLocation instead,
                //? >=1.12
                Sound recorded
                //? else
                //~ Object recorded
                //? end
        ) {
            this.recorded = recorded;
            this.sound = sound;
            this.volume = volume;
            this.pitch = pitch;
            this.instead = instead;
        }

        @Override
        public ResourceLocation getSoundLocation() {
            return instead != null ? instead : sound.getSoundLocation();
        }

        //? >=1.12
        private Sound recording;

        @Override
        public SoundEventAccessor createAccessor(SoundHandler handler) {
            // The sound itself reads its volume out of its own recording, so it has to have one either way.
            SoundEventAccessor own = sound.createAccessor(handler);
            recording = sound.getSound();
            if (recorded != null) {
                recording = recorded;
                return own;
            }
            SoundEventAccessor other = instead == null ? null : handler.getAccessor(instead);
            if (other == null) return own;
            recording = other.cloneEntry();
            return other;
        }

        @Override
        public Sound getSound() {
            return recording;
        }

        @Override
        public SoundCategory getCategory() {
            return sound.getCategory();
        }
        //? end

        @Override
        public boolean canRepeat() {
            return sound.canRepeat();
        }

        @Override
        public int getRepeatDelay() {
            return sound.getRepeatDelay();
        }

        @Override
        public float getVolume() {
            return sound.getVolume() * volume;
        }

        @Override
        public float getPitch() {
            return sound.getPitch() * pitch;
        }

        @Override
        public float getXPosF() {
            return sound.getXPosF();
        }

        @Override
        public float getYPosF() {
            return sound.getYPosF();
        }

        @Override
        public float getZPosF() {
            return sound.getZPosF();
        }

        @Override
        public AttenuationType getAttenuationType() {
            return sound.getAttenuationType();
        }
    }

    /** One that goes on until it says that it is over. */
    private static final class Lasting extends Changed implements ITickableSound {
        private final ITickableSound sound;

        Lasting(ITickableSound sound, float volume, float pitch, ResourceLocation instead,
                //? >=1.12
                Sound recorded
                //? else
                //~ Object recorded
                //? end
        ) {
            super(sound, volume, pitch, instead, recorded);
            this.sound = sound;
        }

        @Override
        public boolean isDonePlaying() {
            return sound.isDonePlaying();
        }

        @Override
        public void update() {
            sound.update();
        }
    }
}
