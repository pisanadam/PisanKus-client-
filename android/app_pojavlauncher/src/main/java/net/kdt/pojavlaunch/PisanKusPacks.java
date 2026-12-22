package net.kdt.pojavlaunch;

import java.util.Arrays;
import java.util.List;

/**
 * The launcher's own packs, as lists rather than as files.
 *
 * None of these is a Modrinth project or an .mrpack. They are lists we
 * curate, resolved against Modrinth at install time, so a pack written today
 * still works on a Minecraft version that did not exist when it was written.
 *
 * Kept in step with the desktop launcher's `src/shared/curatedPack.ts` — same
 * packs, same order, so the two products install the same thing.
 */
public class PisanKusPacks {

    public static class Mod {
        public final String slug;
        public final String name;
        /** A pack without this mod is not worth installing. */
        public final boolean essential;
        /** Versions whose published build breaks the game, found by starting it. */
        private final List<String> brokenOn;

        Mod(String slug, String name, boolean essential, String... brokenOn) {
            this.slug = slug;
            this.name = name;
            this.essential = essential;
            this.brokenOn = Arrays.asList(brokenOn);
        }

        public boolean breaks(String gameVersion) {
            return brokenOn.contains(gameVersion);
        }
    }

    /** What a pack is made of on a version too old for its usual loader. */
    static class Edition {
        final String gameVersion;
        final String loader;
        final Mod[] mods;

        Edition(String gameVersion, String loader, Mod[] mods) {
            this.gameVersion = gameVersion;
            this.loader = loader;
            this.mods = mods;
        }
    }

    public static class Pack {
        public final String id;
        public final String name;
        /** Modrinth's loader tag, and the loader the profile is created with. */
        public final String loader;
        /** The version the pack is built around; others stay selectable. */
        public final String defaultVersion;
        /** The oldest version the pack is offered for, or null for any. */
        public final String since;
        /** Older versions it is offered for all the same, newest first. */
        public final String[] also;
        /** Mods that ship with the launcher, by the start of their file name. */
        public final String[] bundled;
        public final Mod[] mods;
        private final Edition[] editions;

        Pack(String id, String name, String loader, String defaultVersion, Mod[] mods) {
            this(id, name, loader, defaultVersion, null, new String[0], new String[0], mods);
        }

        Pack(String id, String name, String loader, String defaultVersion, String since, String[] also,
             String[] bundled, Mod[] mods, Edition... editions) {
            this.id = id;
            this.name = name;
            this.loader = loader;
            this.defaultVersion = defaultVersion;
            this.since = since;
            this.also = also;
            this.bundled = bundled;
            this.mods = mods;
            this.editions = editions;
        }

        /** This pack as it is on one Minecraft version: an old one has its own loader and mods. */
        public Pack forVersion(String gameVersion) {
            for (Edition edition : editions) {
                if (edition.gameVersion.equals(gameVersion)) {
                    return new Pack(id, name, edition.loader, defaultVersion, since, also, new String[0],
                            edition.mods);
                }
            }
            return this;
        }

        /** Where this pack's profile keeps its files, relative to the game home. */
        public String gameDirFor(String gameVersion) {
            return "./custom_instances/" + id.replace('-', '_') + "_"
                    + gameVersion.replaceAll("[^A-Za-z0-9._-]", "_");
        }
    }

    private static Mod mod(String slug, String name) {
        return new Mod(slug, name, false);
    }

    private static Mod essential(String slug, String name) {
        return new Mod(slug, name, true);
    }

    /**
     * Performance first: the pack that makes the game run, not the pack that
     * changes it. Fabric, because that is where these mods live.
     *
     * Ordered by what depends on what — libraries first, so a later mod finds
     * its dependency already present.
     */
    public static final Pack PISAN_OPTIMIZED = new Pack(
            "pisan-optimized", "Pisan Optimized", "fabric", "26.2", new Mod[]{
            essential("fabric-api", "Fabric API"),
            mod("fabric-language-kotlin", "Fabric Language Kotlin"),
            mod("cloth-config", "Cloth Config"),
            mod("yacl", "YetAnotherConfigLib"),
            mod("placeholder-api", "Placeholder API"),
            essential("sodium", "Sodium"),
            // Android only. Sodium refuses to start on this launcher — it
            // detects it by name and throws — and Podium is the mixin that
            // removes the check. Not essential: it only exists for 1.20.1 and
            // newer, and the older Sodium builds predate the check.
            mod("podium", "Podium"),
            mod("lithium", "Lithium"),
            mod("ferrite-core", "FerriteCore"),
            mod("immediatelyfast", "ImmediatelyFast"),
            mod("entityculling", "Entity Culling"),
            mod("moreculling", "More Culling"),
            mod("sodium-extra", "Sodium Extra"),
            mod("krypton", "Krypton"),
            mod("c2me-fabric", "C2ME"),
            mod("vmp-fabric", "Very Many Players"),
            mod("scalablelux", "ScalableLux"),
            mod("threadtweak", "ThreadTweak"),
            mod("dynamic-fps", "Dynamic FPS"),
            mod("fastquit", "FastQuit"),
            mod("modernfix", "ModernFix"),
            mod("noisium", "Noisium"),
            mod("bobby", "Bobby"),
            mod("modmenu", "Mod Menu"),
            mod("reeses-sodium-options", "Reese's Sodium Options"),
            mod("zoomify", "Zoomify"),
            mod("appleskin", "AppleSkin"),
            mod("mouse-tweaks", "Mouse Tweaks"),
            mod("3dskinlayers", "3D Skin Layers"),
            mod("no-chat-reports", "No Chat Reports"),
            mod("simple-voice-chat", "Simple Voice Chat"),
            mod("controlify", "Controlify")
    });

    /**
     * The big adventure pack: biomes, animals, food, dungeons, furniture.
     *
     * Forge and 1.20.1 on purpose — nearly every mod in it is published for
     * Forge, and 1.20.1 is the version 86 of the 90 have a build for. Pieces the
     * original poster names but Modrinth does not carry (the first Twilight
     * Forest, MrCrayfish's Furniture Mod and Framework, and a few smaller ones)
     * are simply not here: better an honest 90 than a list that reports
     * failures on every run.
     */
    public static final Pack SWEETIE = new Pack(
            "sweetie-pack", "Sweetie Pack", "forge", "1.20.1", new Mod[]{
            // Dünya üretimi ve keşif
            mod("tectonic", "Tectonic"),
            mod("biomes-o-plenty", "Biomes O' Plenty"),
            mod("the-twilight-forest-dungeons-villages", "Twilight Forest - Dungeons & Villages"),
            mod("when-dungeons-arise", "When Dungeons Arise"),
            mod("lithostitched", "Lithostitched"),
            mod("terrablender", "TerraBlender"),
            mod("chunky", "Chunky"),
            mod("regions-unexplored", "Regions Unexplored"),
            mod("aures-farmers-structures", "Farmer's Structures"),
            mod("the-graveyard-forge", "The Graveyard"),
            mod("alexs-caves", "Alex's Caves"),

            // Hayvanlar ve yaratıklar
            mod("alexs-mobs", "Alex's Mobs"),
            mod("alexs-mobs-naturalist-compat", "Alex's Mobs - Naturalist Compat"),
            mod("naturalist", "Naturalist"),
            mod("inhabitants", "Inhabitants"),
            mod("ecologics", "Ecologics"),
            mod("ribbits", "Ribbits"),
            mod("guard-ribbits", "Guard Ribbits"),
            mod("useful-ribbits", "Useful Ribbits"),
            mod("faunify", "Faunify"),
            mod("dragns-bettas-aquatics", "Dragn's Bettas & Aquatics"),
            mod("whisperwoods", "Whisperwoods"),
            mod("zombie-awareness", "Zombie Awareness"),
            mod("doggy-talents-next", "Doggy Talents Next"),
            mod("callable-horses", "Callable Horses"),

            // Tarım, yemek ve pişirme
            essential("farmers-delight", "Farmer's Delight"),
            mod("farmers-respite", "Farmer's Respite"),
            mod("oceans-delight", "Ocean's Delight"),
            mod("naturalist-delight", "Naturalist Delight"),
            mod("aquaculture", "Aquaculture 2"),
            mod("aquaculture-delight", "Aquaculture Delight"),
            mod("large-meals", "Large Meals"),
            mod("incubation", "Incubation"),

            // Dövüş ve ilerleme
            mod("better-combat", "Better Combat"),
            mod("apotheosis", "Apotheosis"),
            mod("apothic-attributes", "Apothic Attributes"),
            mod("age-of-weapons-reforged", "Age of Weapons"),
            mod("darkquesting", "DarkQuesting"),
            mod("luminous-beasts", "LUMINOUS: BEASTS"),
            mod("yungs-better-dungeons", "YUNG's Better Dungeons"),
            mod("yungs-better-jungle-temples", "YUNG's Better Jungle Temples"),

            // Yapı, mobilya ve dekorasyon
            mod("amendments", "Amendments"),
            mod("supplementaries", "Supplementaries"),
            mod("rustic-engineer", "Rustic Engineer"),

            // Harita ve yön bulma
            mod("xaeros-world-map", "Xaero's World Map"),
            mod("xaeros-minimap", "Xaero's Minimap"),

            // Envanter, arayüz ve konfor
            mod("travelersbackpack", "Traveler's Backpack"),
            essential("jei", "Just Enough Items"),
            mod("inventory-profiles-next", "Inventory Profiles Next"),
            mod("inventory-hud+-by-soulspeed", "Inventory HUD+"),
            mod("mouse-tweaks", "Mouse Tweaks"),
            mod("jade", "Jade"),
            mod("jade-addons-forge", "Jade Addons"),
            mod("appleskin", "AppleSkin"),
            mod("configured", "Configured"),
            mod("polymorph", "Polymorph"),
            mod("gravestone-mod", "Gravestone Mod"),
            mod("gravestone-x-curios-api-compat", "Gravestone x Curios"),
            mod("patchouli", "Patchouli"),
            mod("tree-harvester", "Tree Harvester"),

            // Görsellik ve animasyon
            mod("oculus", "Oculus"),
            mod("embeddium", "Embeddium"),
            mod("playeranimator", "playerAnimator"),
            mod("not-enough-animations", "Not Enough Animations"),
            mod("3dskinlayers", "3D Skin Layers"),
            mod("pretty-rain", "Pretty Rain"),
            mod("vminus", "VMinus"),

            // Performans
            mod("modernfix", "ModernFix"),
            mod("ai-improvements", "AI Improvements"),
            mod("ferrite-core", "FerriteCore"),
            mod("libipn", "libIPN"),

            // Kütüphaneler
            mod("blueprint", "Blueprint"),
            mod("placebo", "Placebo"),
            mod("coroutil", "CoroUtil"),
            mod("glitchcore", "GlitchCore"),
            mod("cristel-lib", "Cristel Lib"),
            mod("collective", "Collective"),
            mod("architectury-api", "Architectury API"),
            mod("moonlight", "Moonlight Lib"),
            mod("caelus", "Caelus API"),
            mod("kotlin-for-forge", "Kotlin for Forge"),
            mod("cloth-config", "Cloth Config API"),
            mod("citadel", "Citadel"),
            mod("curios", "Curios API"),
            mod("yungs-api", "YUNG's API"),
            mod("baguettelib", "BaguetteLib"),

            // Doku paketleri
            mod("better-dogs-x-doggy-talents-next!", "Better Dogs X Doggy Talents Next"),
            mod("realistic-mobs-new", "Realistic Mobs"),
            mod("better-farm-animals", "Better Farm Animals"),
            mod("better-dogs", "Better Dogs")
    });

    /**
     * What Lunar and Badlion were on the old versions, out of Forge mods: Fabric
     * starts at 1.14. Their settings share one screen, OneConfig, which knows
     * launchers of this family and draws with the libraries they bring.
     */
    private static final Mod[] FORGE_1_8_9 = {
            essential("patcher", "PolyPatcher"),
            essential("entityculling", "Entity Culling"),
            mod("serverlistbufferfixer", "Server List Buffer Fixer"),
            mod("idletweaks", "IdleTweaks"),
            mod("crashpatch", "CrashPatch"),

            mod("evergreenhud", "EvergreenHUD"),
            mod("vanillahud", "VanillaHUD"),
            mod("polyblur", "PolyBlur"),
            mod("overflowparticles", "OverflowParticles"),
            mod("crosshair", "PolyCrosshair"),
            mod("damagetint", "DamageTint"),
            mod("hitbox", "PolyHitbox"),
            mod("animations", "OverflowAnimations"),
            mod("polysprint", "PolySprint"),
            mod("epiczoomer", "EpicZoomer"),
            mod("polytime", "PolyTime"),
            mod("polyweather", "PolyWeather"),
            mod("polynametag", "PolyNametag"),
            mod("glintcolorizer", "GlintColorizer"),
            mod("colorsaturation", "ColorSaturation"),
            mod("chatting", "Chatting"),
            mod("3dskinlayers", "3D Skin Layers"),

            mod("pvp-crosshair", "PvP Crosshair"),
            mod("short-pvp-swords", "PvP Swords"),
            mod("better-low-fire", "Better Low Fire")
    };

    private static final Mod[] FORGE_1_12_2 = {
            essential("mixinbooter", "MixinBooter"),
            essential("patcher", "PolyPatcher"),
            mod("entityculling", "Entity Culling"),
            mod("vanillafix", "VanillaFix"),
            mod("foamfix", "FoamFix"),
            mod("gnetum", "Gnetum"),
            mod("ai-improvements", "AI Improvements"),
            mod("ksyxis", "Ksyxis"),
            mod("asynclogger", "AsyncLogger"),
            mod("idletweaks", "IdleTweaks"),

            mod("evergreenhud", "EvergreenHUD"),
            mod("polyblur", "PolyBlur"),
            mod("polysprint", "PolySprint"),
            mod("zume", "Zume"),
            mod("polytime", "PolyTime"),
            mod("polyweather", "PolyWeather"),
            mod("glintcolorizer", "GlintColorizer"),
            mod("appleskin", "AppleSkin"),
            mod("controlling", "Controlling"),
            mod("3dskinlayers", "3D Skin Layers"),

            mod("pvp-crosshair", "PvP Crosshair"),
            mod("short-pvp-swords", "PvP Swords"),
            mod("better-low-fire", "Better Low Fire")
    };

    /**
     * The PvP pack: what the Lunar and Feather clients offer, and the texture
     * packs that go with it.
     *
     * Its menu is PisanKus Glass, which ships with this launcher instead of
     * coming from Modrinth. On a phone it opens from the pause screen, since
     * there is no Right Shift to press.
     */
    public static final Pack PISAN_PVP = new Pack(
            "pisanpvp-optimized", "PisanPvP Optimizet", "fabric", "26.2", "1.21.11",
            new String[]{"1.21.10", "1.21.8", "1.21.4", "1.21.1", "1.20.1", "1.16.5", "1.12.2", "1.8.9"},
            new String[]{PisanKusBundled.GLASS}, new Mod[]{
            essential("fabric-api", "Fabric API"),
            mod("cloth-config", "Cloth Config"),
            mod("yacl", "YetAnotherConfigLib"),

            essential("sodium", "Sodium"),
            // Android only, see PISAN_OPTIMIZED.
            mod("podium", "Podium"),
            mod("lithium", "Lithium"),
            mod("ferrite-core", "FerriteCore"),
            mod("immediatelyfast", "ImmediatelyFast"),
            mod("entityculling", "Entity Culling"),
            mod("moreculling", "More Culling"),
            mod("sodium-extra", "Sodium Extra"),
            mod("krypton", "Krypton"),
            mod("c2me-fabric", "C2ME"),
            mod("vmp-fabric", "Very Many Players"),
            mod("scalablelux", "ScalableLux"),
            mod("dynamic-fps", "Dynamic FPS"),
            mod("fastquit", "FastQuit"),

            mod("modmenu", "Mod Menu"),
            mod("reeses-sodium-options", "Reese’s Sodium Options"),
            mod("axolotlclient", "AxolotlClient"),
            new Mod("natural-motion-blur", "Natural Motion Blur", false, "1.20.1"),
            mod("raised", "Raised"),
            mod("appleskin", "AppleSkin"),
            mod("durability-tooltip", "Durability Tooltip"),
            mod("totemcounter", "TotemCounter"),
            mod("pvphitsound", "PvP Hit Sound"),
            new Mod("pvptweak", "PvP Tweaks", false, "1.21.10"),
            mod("mace-hitboxes", "Mace Hitboxes"),
            mod("mouse-tweaks", "Mouse Tweaks"),
            mod("3dskinlayers", "3D Skin Layers"),
            mod("no-chat-reports", "No Chat Reports"),

            mod("spunky-pvp-texture-pack", "Spunky PvP"),
            mod("pvp-essentials", "PvP Essentials"),
            mod("pvp-utils", "PvP Utils"),
            mod("pvp-crosshair", "PvP Crosshair"),
            mod("short-pvp-swords", "PvP Swords"),
            mod("crystal-pvp-perfect-pack", "Crystal PvP Perfect Pack"),
            mod("mace-fusion", "Mace Fusion"),
            mod("low-mace", "Low Mace")
    }, new Edition("1.12.2", "forge", FORGE_1_12_2), new Edition("1.8.9", "forge", FORGE_1_8_9));

    public static final Pack[] ALL = {PISAN_OPTIMIZED, PISAN_PVP, SWEETIE};

    public static Pack byId(String id) {
        for (Pack pack : ALL) {
            if (pack.id.equals(id)) return pack;
        }
        return PISAN_OPTIMIZED;
    }
}
