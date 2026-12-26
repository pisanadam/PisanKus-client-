package com.pisankus.glass.mc;

import java.util.HashMap;
import java.util.Map;

/**
 * Sounds and particles were called something else back then. The menu and its file keep to the names of today, so that a
 * choice means the same in every version; here they are matched with the ones the game knows.
 */
final class OldNames {
    /** Name of today, name of then. A name that ends with a dot stands for everything that begins like it. */
    private static final String[][] SOUNDS = {
            //? >=1.12
            {"block.note_block.", "block.note."}, {"entity.firework_rocket.", "entity.firework."},
            {"entity.enderman.", "entity.endermen."}, {"entity.ender_pearl.", "entity.enderpearl."},
            {"entity.lightning_bolt.", "entity.lightning."}, {"entity.lingering_potion.", "entity.lingeringpotion."},
            {"block.ender_chest.", "block.enderchest."}
            //? else
            //~ {"entity.arrow.hit_player", "random.successful_hit"}, {"entity.arrow.shoot", "random.bow"}, {"entity.arrow.hit", "random.bowhit"},
            //~ {"entity.player.hurt", "game.player.hurt"}, {"entity.generic.hurt", "game.neutral.hurt"},
            //~ {"entity.player.death", "game.player.die"}, {"entity.generic.death", "game.neutral.die"},
            //~ {"entity.player.big_fall", "game.player.hurt.fall.big"}, {"entity.player.small_fall", "game.player.hurt.fall.small"},
            //~ {"entity.generic.big_fall", "game.neutral.hurt.fall.big"}, {"entity.generic.small_fall", "game.neutral.hurt.fall.small"},
            //~ {"entity.player.splash", "game.player.swim.splash"}, {"entity.player.swim", "game.player.swim"},
            //~ {"entity.generic.splash", "game.neutral.swim.splash"}, {"entity.generic.swim", "game.neutral.swim"},
            //~ {"entity.generic.explode", "random.explode"}, {"entity.generic.eat", "random.eat"}, {"entity.generic.drink", "random.drink"},
            //~ {"entity.player.burp", "random.burp"}, {"entity.splash_potion.break", "game.potion.smash"},
            //~ {"entity.experience_orb.pickup", "random.orb"}, {"entity.player.levelup", "random.levelup"},
            //~ {"entity.item.pickup", "random.pop"}, {"entity.item.break", "random.break"}, {"entity.firework_rocket.", "fireworks."},
            //~ {"entity.lightning_bolt.thunder", "ambient.weather.thunder"}, {"weather.rain", "ambient.weather.rain"},
            //~ {"entity.enderman.teleport", "mob.endermen.portal"}, {"entity.blaze.hurt", "mob.blaze.hit"},
            //~ {"entity.slime.squish", "mob.slime.big"}, {"entity.villager.no", "mob.villager.no"}, {"entity.ghast.hurt", "mob.ghast.scream"},
            //~ {"block.wooden_door.open", "random.door_open"}, {"block.wooden_door.close", "random.door_close"},
            //~ {"block.chest.open", "random.chestopen"}, {"block.chest.close", "random.chestclosed"},
            //~ {"block.anvil.land", "random.anvil_land"}, {"block.portal.ambient", "portal.portal"}, {"block.portal.", "portal."},
            //~ {"block.note_block.pling", "note.pling"}, {"block.note_block.basedrum", "note.bd"}, {"block.note_block.snare", "note.snare"},
            //~ {"ambient.cave", "ambient.cave.cave"}, {"ui.button.click", "gui.button.press"}
            //? end
    };

    /** Name of today, constant of then in EnumParticleTypes. What a version does not have is left out when asked for. */
    private static final String[][] PARTICLES = {
            {"crit", "CRIT"}, {"enchanted_hit", "CRIT_MAGIC"}, {"sweep_attack", "SWEEP_ATTACK"}, {"damage_indicator", "DAMAGE_INDICATOR"},
            {"totem_of_undying", "TOTEM"}, {"explosion", "EXPLOSION_LARGE"}, {"poof", "EXPLOSION_NORMAL"}, {"firework", "FIREWORKS_SPARK"},
            {"portal", "PORTAL"}, {"entity_effect", "SPELL_MOB"}, {"effect", "SPELL"}, {"heart", "HEART"}, {"flame", "FLAME"},
            {"note", "NOTE"}, {"end_rod", "END_ROD"}, {"witch", "SPELL_WITCH"}, {"happy_villager", "VILLAGER_HAPPY"},
            {"angry_villager", "VILLAGER_ANGRY"}, {"lava", "LAVA"}, {"cloud", "CLOUD"}, {"smoke", "SMOKE_NORMAL"}
    };

    private static final Map<String, String> TODAY = new HashMap<>();

    /** Asked for every sound, and there are only so many of them. */
    static synchronized String today(String then) {
        return TODAY.computeIfAbsent(then, OldNames::translate);
    }

    private static String translate(String then) {
        for (String[] pair : SOUNDS) {
            if (pair[1].endsWith(".") ? then.startsWith(pair[1]) : then.equals(pair[1])) return pair[0] + rest(pair[1], then);
        }
        //? >=1.12
        //? else
        //~ if (then.startsWith("step.")) return "block." + then.substring(5) + ".step";
        //~ if (then.startsWith("dig.")) return "block." + then.substring(4) + ".break";
        //? end
        return then;
    }

    static String then(String today) {
        for (String[] pair : SOUNDS) {
            if (pair[0].endsWith(".") ? today.startsWith(pair[0]) : today.equals(pair[0])) return pair[1] + rest(pair[0], today);
        }
        //? >=1.12
        //? else
        //~ if (today.startsWith("block.") && today.endsWith(".step")) return "step." + today.substring(6, today.length() - 5);
        //~ if (today.startsWith("block.") && today.endsWith(".break")) return "dig." + today.substring(6, today.length() - 6);
        //? end
        return today;
    }

    private static String rest(String known, String name) {
        return known.endsWith(".") ? name.substring(known.length()) : "";
    }

    static String particle(String today) {
        for (String[] pair : PARTICLES) if (pair[0].equals(today)) return pair[1];
        return null;
    }

    static String[][] particles() {
        return PARTICLES;
    }

    private OldNames() {
    }
}
