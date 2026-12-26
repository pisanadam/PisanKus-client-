package com.pisankus.glass.model;

import com.pisankus.glass.ui.Icon;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The menu's cards for {@link Effects}: one that turns particles into others, and one for every group of sounds. */
public final class EffectCards {
    /** Handed in, so that this does not depend on the game: which ids this version has, and how to play one. */
    public static Predicate<String> particleKnown = id -> true;
    public static Predicate<String> soundKnown = id -> true;
    public static Consumer<String> play = id -> {
    };
    public static OwnSounds.Chooser chooser = then -> then.accept(null);
    public static Consumer<java.nio.file.Path> openFolder = folder -> {
    };
    /** Runs something on the game's own thread. */
    public static java.util.concurrent.Executor game = Runnable::run;

    /** Offered as replacements. Only particles that need nothing but a place and a speed are in here. */
    private static final List<String> LOOKS = List.of("heart", "flame", "soul_fire_flame", "copper_fire_flame", "soul",
            "cherry_leaves", "note", "snowflake", "end_rod", "firework", "electric_spark", "witch", "totem_of_undying",
            "happy_villager", "angry_villager", "glow", "wax_on", "scrape", "crit", "enchanted_hit", "damage_indicator",
            "firefly", "lava", "bubble_pop", "cloud", "smoke", "squid_ink", "infested", "raid_omen", "trial_omen");

    /** The particles of a fight, which the card lists itself. Every other one has the choice on its own page. */
    private static final List<String> FIGHT = List.of("crit", "enchanted_hit", "sweep_attack", "damage_indicator",
            "totem_of_undying", "explosion", "poof", "dust_pillar", "gust", "firework", "portal", "entity_effect", "effect");

    private static final List<String> VOICES = List.of("entity.arrow.hit_player", "entity.experience_orb.pickup",
            "entity.player.levelup", "block.note_block.pling", "block.note_block.bit", "block.note_block.bell",
            "block.note_block.basedrum", "block.note_block.snare", "block.bell.use", "block.anvil.land", "block.glass.break",
            "block.amethyst_block.chime", "block.bubble_column.bubble_pop", "block.stone.break", "entity.item.break",
            "item.totem.use", "item.shield.block", "item.mace.smash_ground_heavy", "item.trident.hit",
            "entity.player.attack.crit", "entity.player.attack.sweep", "entity.player.hurt", "entity.generic.explode",
            "entity.lightning_bolt.thunder", "entity.firework_rocket.blast", "entity.enderman.teleport",
            "entity.warden.heartbeat", "entity.blaze.hurt", "entity.slime.squish", "entity.villager.no",
            "entity.goat.screaming.ambient", "entity.ghast.hurt", "ui.button.click");

    // --- Particles ---

    public static Module particles() {
        Module module = new Module("particlechange", Lang.get("pisankus.glass.name.particlechange"),
                Lang.get("pisankus.glass.about.particlechange"), Icon.SWAP);
        module.toggle = new Setting.Toggle("particlechange.on", module.name, module.about) {
            @Override
            public boolean on() {
                return Effects.swapping();
            }

            @Override
            public void set(boolean on) {
                Effects.swapping(on);
            }
        };
        for (String particle : FIGHT) {
            if (particleKnown.test(particle)) module.settings.add(look(particle, particle(particle), ""));
        }
        return module;
    }

    /** The choice for one particle, for its own page. */
    public static Setting look(String particle) {
        return look(particle, Lang.get("pisankus.glass.turn_into"), Lang.get("pisankus.glass.turn_into.about"));
    }

    private static Setting look(String particle, String name, String about) {
        List<String> ids = LOOKS.stream().filter(id -> !id.equals(particle) && EffectCards.particleKnown.test(id)).toList();
        return new Picker("particlechange." + particle, name, about, Lang.get("pisankus.glass.itself"), ids,
                ids.stream().map(EffectCards::particle).toList()) {
            @Override
            String picked() {
                return Effects.chosenSwap(particle);
            }

            @Override
            void pick(String id) {
                Effects.swap(particle, id);
                // Nobody picks a heart to then wonder why nothing changed.
                if (id != null) Effects.swapping(true);
            }
        };
    }

    private static String particle(String id) {
        return Lang.or("pisankus.glass.particle." + id, words(id));
    }

    // --- Sounds ---

    public static List<Module> sounds() {
        List<Module> modules = new ArrayList<>();
        List<String> ids = VOICES.stream().filter(id -> soundKnown.test(id)).toList();
        List<String> labels = ids.stream().map(id -> Lang.or("pisankus.glass.sound." + id, words(id))).toList();
        for (SoundGroup group : SoundGroup.ALL) {
            String sample = group.samples().stream().filter(soundKnown).findFirst().orElse(null);
            if (sample == null) continue;
            Effects.Sound sound = Effects.sound(group.id());
            String id = "sound." + group.id();
            Module module = new Module(id, Lang.get("pisankus.glass.name." + id), Lang.get("pisankus.glass.about." + id), group.icon());
            module.toggle = new Setting.Toggle(id + ".on", module.name, module.about) {
                @Override
                public boolean on() {
                    return sound.on;
                }

                @Override
                public void set(boolean on) {
                    sound.on = on;
                }
            };
            module.settings.add(new Setting.Action(id + ".play", Lang.get("pisankus.glass.sound.try"),
                    Lang.get("pisankus.glass.sound.try.about"), Lang.get("pisankus.glass.sound.play")) {
                @Override
                public void run() {
                    play.accept(sample);
                }
            });
            module.settings.add(new OwnFile(id + ".file", sound, sample));
            module.settings.add(new Setting.Action(id + ".folder", Lang.get("pisankus.glass.sound.folder"),
                    Lang.get("pisankus.glass.sound.folder.about"), Lang.get("pisankus.glass.sound.folder.open")) {
                @Override
                public void run() {
                    openFolder.accept(OwnSounds.folder());
                }

                @Override
                public boolean visible() {
                    // A phone has no window to show it in.
                    return openFolder != NO_FOLDER;
                }
            });
            module.settings.add(new Picker(id + ".event", Lang.get("pisankus.glass.sound.replace"),
                    Lang.get("pisankus.glass.sound.replace.about"), Lang.get("pisankus.glass.sound.own"), ids, labels) {
                /** Changes while the menu is open: files come and go. */
                private List<String> own = List.of();
                private long looked;

                @Override
                List<String> more() {
                    long now = System.nanoTime() / 1_000_000;
                    if (looked == 0 || now - looked > 1000) {
                        looked = now;
                        own = OwnSounds.files().stream().map(name -> OwnSounds.MARK + name).toList();
                    }
                    return own;
                }

                @Override
                String picked() {
                    return sound.event;
                }

                @Override
                void pick(String event) {
                    sound.event = event == null ? "" : event;
                    sound.start = 0;
                    sound.length = 0;
                    settle(sound);
                    if (event != null) play.accept(sample);
                }
            });
            module.settings.add(new Amount(id + ".start", "start", 0, 30, 0.1, 0, sound) {
                @Override
                public double value() {
                    return sound.start;
                }

                @Override
                void store(double value) {
                    sound.start = value;
                }

                @Override
                public String text() {
                    return seconds(sound.start);
                }

                @Override
                public boolean visible() {
                    return Effects.own(sound);
                }
            });
            module.settings.add(new Amount(id + ".length", "length", 0, 10, 0.1, 0, sound) {
                @Override
                public double value() {
                    return sound.length;
                }

                @Override
                void store(double value) {
                    sound.length = value;
                }

                @Override
                public String text() {
                    return sound.length == 0 ? Lang.get("pisankus.glass.sound.whole") : seconds(sound.length);
                }

                @Override
                public boolean visible() {
                    return Effects.own(sound);
                }
            });
            module.settings.add(new Amount(id + ".volume", "volume", 0, 200, 5, 100, sound) {
                @Override
                public double value() {
                    return sound.volume;
                }

                @Override
                void store(double value) {
                    sound.volume = value;
                }

                @Override
                public String text() {
                    return Math.round(sound.volume) + "%";
                }
            });
            module.settings.add(new Amount(id + ".pitch", "pitch", 0.5, 2, 0.05, 1, sound) {
                @Override
                public double value() {
                    return sound.pitch;
                }

                @Override
                void store(double value) {
                    sound.pitch = value;
                }
            });
            modules.add(module);
        }
        return modules;
    }

    /** For {@link #openFolder} where folders cannot be shown. */
    public static final Consumer<java.nio.file.Path> NO_FOLDER = folder -> {
    };

    private static String seconds(double value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value) + " " + Lang.get("pisankus.glass.sound.seconds");
    }

    /** The button that asks for a file. What became of it stands on the button. */
    private static final class OwnFile extends Setting.Action {
        private final Effects.Sound sound;
        private final String sample;
        private String state = "pick";
        private long until;

        OwnFile(String id, Effects.Sound sound, String sample) {
            super(id, Lang.get("pisankus.glass.sound.file"), Lang.get("pisankus.glass.sound.file.about"), "");
            this.sound = sound;
            this.sample = sample;
        }

        private void say(String state, int seconds) {
            this.state = state;
            until = System.currentTimeMillis() + seconds * 1000L;
        }

        @Override
        public String label() {
            return Lang.get("pisankus.glass.sound.file." + (System.currentTimeMillis() < until ? state : "pick"));
        }

        @Override
        public void run() {
            chooser.open(path -> game.execute(() -> {
                if (path == null) return;
                say("opening", 60);
                OwnSounds.add(path, name -> game.execute(() -> {
                    if (name == null) {
                        say("broken", 5);
                        return;
                    }
                    say("done", 3);
                    sound.event = OwnSounds.MARK + name;
                    sound.start = 0;
                    sound.length = 0;
                    settle(sound);
                    // The window for files can stay open longer than the menu, which saves when it closes.
                    Effects.save();
                    play.accept(sample);
                }));
            }));
        }
    }

    /** Changing something switches the group on, and putting everything back switches it off again. */
    private static void settle(Effects.Sound sound) {
        sound.on = !sound.neutral();
    }

    /** Ids this version has no translation for still read like words: "wind_charge.throw" becomes "Wind charge throw". */
    static String words(String id) {
        String plain = id.replace('_', ' ').replace('.', ' ');
        return plain.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + plain.substring(1);
    }

    /** A choice between ids, the first option being none of them. */
    private abstract static class Picker extends Setting.Choice {
        private final List<String> ids;
        private final List<String> labels;

        Picker(String id, String name, String about, String none, List<String> ids, List<String> labels) {
            super(id, name, about);
            this.ids = ids;
            this.labels = new ArrayList<>(labels);
            this.labels.add(0, none);
        }

        abstract String picked();

        abstract void pick(String id);

        /** Files of the player's own, listed first. */
        List<String> more() {
            return List.of();
        }

        @Override
        public List<String> labels() {
            List<String> more = more();
            if (more.isEmpty()) return labels;
            List<String> all = new ArrayList<>(labels.subList(0, 1));
            for (String file : more) all.add(OwnSounds.label(file.substring(OwnSounds.MARK.length())));
            all.addAll(labels.subList(1, labels.size()));
            return all;
        }

        @Override
        public int chosen() {
            int own = more().indexOf(picked());
            if (own >= 0) return own + 1;
            int known = ids.indexOf(picked());
            return known < 0 ? 0 : known + 1 + more().size();
        }

        @Override
        public void choose(int index) {
            List<String> more = more();
            pick(index == 0 ? null : index <= more.size() ? more.get(index - 1) : ids.get(index - 1 - more.size()));
        }

        @Override
        public boolean changed() {
            return chosen() > 0;
        }

        @Override
        public void reset() {
            pick(null);
        }
    }

    private abstract static class Amount extends Setting.Range {
        private final double standard;
        private final Effects.Sound sound;

        Amount(String id, String key, double min, double max, double step, double standard, Effects.Sound sound) {
            super(id, Lang.get("pisankus.glass.sound." + key), Lang.get("pisankus.glass.sound." + key + ".about"), min, max, step);
            this.standard = standard;
            this.sound = sound;
        }

        abstract void store(double value);

        @Override
        public void set(double value) {
            // Steps of a twentieth do not add up exactly, and 1.0000000000000002 is not "unchanged".
            store(Math.round(value * 100) / 100.0);
            settle(sound);
        }

        @Override
        public boolean changed() {
            return value() != standard;
        }

        @Override
        public void reset() {
            set(standard);
        }
    }

    private EffectCards() {
    }
}
