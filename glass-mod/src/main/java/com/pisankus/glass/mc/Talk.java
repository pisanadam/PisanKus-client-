package com.pisankus.glass.mc;

import com.pisankus.glass.model.Features;
import com.pisankus.glass.model.Lang;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.io.File;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** What is written on the screen and in the chat. */
public final class Talk {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    /** How servers say that a round is over. Someone's chat has a colon or an arrow behind the name, and does not count. */
    private static final Pattern OVER = Pattern.compile("^\\W*(1st (killer|place)\\b|winners?\\s*[:\\-]|winning team\\b|game over\\b|kazananlar\\b|kazanan\\s*[:\\-]"
            + "|oyun bitti\\b|[^:>»]{1,60} (has )?(won|wins) the (game|match|duel|round)\\b|[^:>»]{1,60} (oyunu|maçı|düelloyu) kazandı)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static long sendAt;
    private static long quietUntil;

    /** The player's name in any text about to be drawn, and what the player wants to see there. */
    public static String hide(String text) {
        if (text == null || !Features.NICK.on()) return text;
        String own = Minecraft.getInstance().getUser().getName();
        String nick = Features.NICK.name.get();
        return own.isEmpty() || nick.isEmpty() || !text.contains(own) ? text : text.replace(own, nick);
    }

    /** A line on its way into the chat. */
    public static Component arrived(Component message) {
        listen(message.getString());
        if (!Features.STAMPS.on()) return message;
        return Component.literal("[" + LocalTime.now().format(TIME) + "] ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal("").withStyle(ChatFormatting.WHITE).append(message));
    }

    private static void listen(String text) {
        if (!Features.GG.on() || Minecraft.getInstance().isLocalServer()) return;
        long now = System.currentTimeMillis();
        if (now < quietUntil || !OVER.matcher(ChatFormatting.stripFormatting(text)).find()) return;
        // Several such lines come at the end of one round.
        quietUntil = now + 30_000;
        sendAt = now + (long) (Features.GG.wait.get() * 1000);
    }

    static void tick(Minecraft minecraft) {
        if (sendAt == 0 || System.currentTimeMillis() < sendAt) return;
        sendAt = 0;
        send(minecraft, Features.GG.words.get());
    }

    /** Says it for the player, or runs it when it is a command. */
    static void send(Minecraft minecraft, String text) {
        text = text.trim();
        if (text.length() > 256) text = text.substring(0, 256);
        if (text.isEmpty()) return;
        //? >=1.19
        if (text.startsWith("/")) minecraft.player.connection.sendCommand(text.substring(1));
        else minecraft.player.connection.sendChat(text);
        //? else
        //~ minecraft.player.chat(text);
        //? end
    }

    /** Tells of a new screenshot, with a way to the folder it is in. */
    public static Consumer<Component> shot(File game, Consumer<Component> tell) {
        if (!Features.SHOTS.on()) return tell;
        return message -> {
            File folder = new File(game, "screenshots").getAbsoluteFile();
            MutableComponent open = Component.literal(" [" + Lang.get("pisan.shots.folder") + "]");
            //? >=1.21.5
            open.withStyle(style -> style.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent.OpenFile(folder)));
            //? else
            //~ open.withStyle(style -> style.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, folder.getPath())));
            //? end
            tell.accept(Component.literal("").append(message).append(open));
        };
    }

    private Talk() {
    }
}
