package com.pisankus.glass.model;

import com.pisankus.glass.ui.Icon;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sounds that belong together for a player, and are changed together: nobody wants to set the four ways of being hurt,
 * or the footsteps on every kind of block, one by one. An event name may start or end with a star.
 */
record SoundGroup(String id, String icon, List<String> events) {
    static final List<SoundGroup> ALL = List.of(
            group("crit", Icon.SWORDS, "entity.player.attack.crit"),
            group("strong", Icon.SWORD, "entity.player.attack.strong"),
            group("sweep", Icon.WIND, "entity.player.attack.sweep"),
            group("knockback", Icon.ZAP, "entity.player.attack.knockback"),
            group("weak", Icon.FEATHER, "entity.player.attack.weak", "entity.player.attack.nodamage"),
            group("ding", Icon.TARGET, "entity.arrow.hit_player"),
            group("hurt", Icon.HEART_CRACK, "entity.player.hurt*", "entity.generic.hurt"),
            group("death", Icon.SKULL, "entity.player.death", "entity.generic.death"),
            group("shield", Icon.SHIELD, "item.shield.*"),
            group("totem", Icon.HEART, "item.totem.use"),
            group("explosion", Icon.BOMB, "entity.generic.explode"),
            group("anchor", Icon.ANCHOR, "block.respawn_anchor.*"),
            group("mace", Icon.HAMMER, "item.mace.*"),
            group("wind", Icon.WIND, "entity.wind_charge.*"),
            group("spear", Icon.ARROW, "item.spear*"),
            group("bow", Icon.ARROW, "entity.arrow.shoot", "entity.arrow.hit", "item.crossbow.*"),
            group("pearl", Icon.ORBIT, "entity.ender_pearl.*", "entity.player.teleport", "item.chorus_fruit.teleport"),
            group("potion", Icon.FLASK, "entity.splash_potion.*", "entity.lingering_potion.*"),
            group("eat", Icon.FOOD, "entity.generic.eat", "entity.generic.drink", "entity.player.burp"),
            group("xp", Icon.STAR, "entity.experience_orb.pickup", "entity.player.levelup"),
            group("pickup", Icon.PACKAGE, "entity.item.pickup"),
            group("armor", Icon.USER, "item.armor.equip*"),
            group("elytra", Icon.FEATHER, "item.elytra.flying"),
            group("rocket", Icon.SPARKLES, "entity.firework_rocket.*"),
            group("steps", Icon.FOOTPRINTS, "*.step"),
            group("fall", Icon.MOUNTAIN, "entity.player.big_fall", "entity.player.small_fall", "entity.generic.big_fall",
                    "entity.generic.small_fall", "*.fall"),
            group("place", Icon.BOX, "*.place"),
            group("break", Icon.PICKAXE, "block.*.break", "block.*.hit"),
            group("doors", Icon.DOOR, "block.*.open", "block.*.close"),
            group("water", Icon.DROPLET, "entity.player.splash*", "entity.player.swim", "entity.generic.splash", "entity.generic.swim"),
            group("weather", Icon.RAIN, "weather.*", "entity.lightning_bolt.*"),
            group("portal", Icon.APERTURE, "block.portal.*"),
            group("cave", Icon.BELL, "ambient.*"),
            group("button", Icon.CLICK, "ui.button.click"));

    private static final Map<String, Optional<SoundGroup>> KNOWN = new ConcurrentHashMap<>();

    private static SoundGroup group(String id, String icon, String... events) {
        return new SoundGroup(id, icon, List.of(events));
    }

    /** The group an event belongs to, or null. Asked for every sound the game plays, so the answer is remembered. */
    static SoundGroup of(String event) {
        Optional<SoundGroup> known = KNOWN.get(event);
        if (known == null) {
            known = ALL.stream().filter(group -> group.events.stream().anyMatch(pattern -> fits(pattern, event))).findFirst();
            KNOWN.put(event, known);
        }
        return known.orElse(null);
    }

    static boolean fits(String pattern, String event) {
        int star = pattern.indexOf('*');
        if (star < 0) return pattern.equals(event);
        String start = pattern.substring(0, star);
        String end = pattern.substring(star + 1);
        return event.length() >= start.length() + end.length() && event.startsWith(start) && event.endsWith(end);
    }

    /** What the menu plays to let the player hear the group: the first of these the game has. */
    List<String> samples() {
        return switch (id) {
            case "steps" -> List.of("block.grass.step");
            case "place" -> List.of("block.stone.place");
            case "break" -> List.of("block.stone.break");
            case "doors" -> List.of("block.wooden_door.open");
            case "weather" -> List.of("weather.rain");
            case "portal" -> List.of("block.portal.travel");
            case "cave" -> List.of("ambient.cave");
            case "bow" -> List.of("entity.arrow.shoot");
            case "armor" -> List.of("item.armor.equip_diamond");
            case "mace" -> List.of("item.mace.smash_ground");
            case "wind" -> List.of("entity.wind_charge.wind_burst");
            case "shield" -> List.of("item.shield.block");
            case "anchor" -> List.of("block.respawn_anchor.charge");
            case "rocket" -> List.of("entity.firework_rocket.launch");
            case "pearl" -> List.of("entity.player.teleport", "entity.ender_pearl.throw");
            case "potion" -> List.of("entity.splash_potion.break");
            case "spear" -> List.of("item.spear.hit");
            case "water" -> List.of("entity.player.splash");
            case "hurt" -> List.of("entity.player.hurt");
            default -> events.subList(0, 1);
        };
    }
}
