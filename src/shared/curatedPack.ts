import type { LoaderId } from './types'

/**
 * The launcher's own packs.
 *
 * Neither of these is a Modrinth project or a .mrpack. They are lists this
 * launcher curates, resolved against Modrinth at install time, so a pack
 * written today still works on a Minecraft version that did not exist when it
 * was written.
 *
 * That resolution is the whole point. Mods do not move in step: some follow
 * Minecraft within days, others sit on an old version for a year. A frozen list
 * would install a broken profile the day one of them fell behind, so the
 * installer takes whichever entries have a build for the chosen version and
 * reports the rest instead of failing.
 *
 * A pack installs mods and nothing else. It does not write options.txt and does
 * not touch the profile's memory or JVM flags — those stay wherever the player
 * put them.
 */

export interface PackMod {
  /** Modrinth slug — stable, and readable in the code. */
  slug: string
  name: string
  /** Shown while installing, so the player sees what each piece is for. */
  role: string
  /**
   * A pack without this mod is not worth installing. Missing an essential entry
   * aborts; missing an optional one is just reported.
   */
  essential?: boolean
  /**
   * Versions that have a build which breaks the game. Modrinth says the build
   * fits, so only starting the game finds these.
   */
  brokenOn?: string[]
}

/** A mod that ships inside the launcher rather than on Modrinth, built from `glass-mod/`. */
export interface BundledMod {
  /** Start of the jar's file name in `resources/mods`. */
  id: string
  name: string
  role: string
}

export interface CuratedPack {
  id: string
  name: string
  summary: string
  /** Emoji used as the created profile's icon. */
  icon: string
  /** Loader the profile is created with. */
  loader: LoaderId
  /**
   * Modrinth loader facets to try when resolving a version, in order.
   *
   * A list rather than one value because a project may publish under more than
   * one facet; they are tried in order and the first hit wins.
   */
  modrinthLoaders: string[]
  /**
   * The oldest Minecraft version the pack is offered for.
   *
   * Without it a pack is offered for every version its essential mods still
   * publish for, which for Sodium and Fabric API reaches years back. A pack
   * built around what current servers run has no business being installed on
   * 1.20, so it says where it starts and the dialog lists nothing older.
   */
  since?: string
  /** Older versions the pack is offered for as well, each one tried by starting the game. */
  also?: string[]
  /** Versions worth defaulting to, newest first. Others stay selectable. */
  recommended: { version: string; why: string }[]
  mods: PackMod[]
  /** Installed after the rest, on the versions the launcher carries a build for. */
  bundled?: BundledMod[]
  /** Extra sentence shown in the dialog, when the pack needs explaining. */
  note?: string
  /** What the pack is made of where the list above does not exist. */
  editions?: PackEdition[]
}

/**
 * The same pack on versions too old for its usual loader.
 *
 * Fabric and the mods written for it start at 1.14. Before that the good mods
 * are Forge ones, by other people and under other names, so an old version is
 * not this list with holes in it: it is another list with the same purpose.
 */
export interface PackEdition {
  versions: string[]
  loader: LoaderId
  modrinthLoaders: string[]
  mods: PackMod[]
  note?: string
}

/** A pack as it is on one Minecraft version. */
export function packFor(pack: CuratedPack, gameVersion: string): CuratedPack {
  const edition = pack.editions?.find((entry) => entry.versions.includes(gameVersion))
  if (!edition) return pack
  const { loader, modrinthLoaders, mods, note } = edition
  return { ...pack, loader, modrinthLoaders, mods, note, bundled: undefined, editions: undefined }
}

/** Whether a pack's mods run in a profile. Quilt runs Fabric mods, and nothing else mixes. */
export function packFits(pack: CuratedPack, profile: { gameVersion: string; loader: LoaderId }): boolean {
  const { loader } = packFor(pack, profile.gameVersion)
  return profile.loader === loader || (loader === 'fabric' && profile.loader === 'quilt')
}

/** The versions named on the pack's card, newest first: the recommended ones and the older ones it covers. */
export function packVersionsShown(pack: CuratedPack): string[] {
  return [...new Set([...pack.recommended.map((entry) => entry.version), ...(pack.also ?? [])])].sort(
    (left, right) => right.localeCompare(left, 'en', { numeric: true })
  )
}

/** Every loader a pack is made for, the usual one first. */
export function packLoaders(pack: CuratedPack): LoaderId[] {
  return [...new Set([pack.loader, ...(pack.editions ?? []).map((edition) => edition.loader)])]
}

const MODERN: CuratedPack = {
  id: 'pisan-optimized',
  name: 'Pisan Optimized',
  summary:
    'PisanKus ekibinin derlediği Fabric paketi: performans modları ve günlük oyunu rahatlatan eklentiler. ' +
    'Tek seferde kurulur, oyun ayarlarınıza dokunmaz.',
  icon: '🚀',
  loader: 'fabric',
  modrinthLoaders: ['fabric'],
  recommended: [
    { version: '26.3', why: 'Güncel sürüm' },
    { version: '1.21.11', why: '1.21 serisinin sonu' },
    { version: '1.21.1', why: 'Sunucuların ve modların çoğu burada' }
  ],
  /**
   * Ordered by what depends on what, then by how much each one matters — which
   * is also the order they install in.
   *
   * Libraries come first on purpose. Every one of them is a required dependency
   * of something further down, and installing them up front means the
   * dependency resolver finds them already present instead of fetching them a
   * second time.
   */
  mods: [
    { slug: 'fabric-api', name: 'Fabric API', role: 'Diğer modların dayandığı temel', essential: true },
    { slug: 'fabric-language-kotlin', name: 'Fabric Language Kotlin', role: 'Kotlin ile yazılmış modların çalışma ortamı' },
    { slug: 'cloth-config', name: 'Cloth Config', role: 'Ayar ekranı kütüphanesi' },
    { slug: 'yacl', name: 'YetAnotherConfigLib', role: 'Ayar ekranı kütüphanesi' },
    { slug: 'placeholder-api', name: 'Placeholder API', role: 'Metin yer tutucu kütüphanesi' },

    { slug: 'sodium', name: 'Sodium', role: 'Render motorunu baştan yazar — en büyük FPS kazancı', essential: true },
    { slug: 'lithium', name: 'Lithium', role: 'Oyun mantığını hızlandırır, davranışı değiştirmeden' },
    { slug: 'ferrite-core', name: 'FerriteCore', role: 'Bellek kullanımını ciddi ölçüde düşürür' },
    { slug: 'immediatelyfast', name: 'ImmediatelyFast', role: 'Arayüz ve HUD çizimini toplu hale getirir' },
    { slug: 'entityculling', name: 'Entity Culling', role: 'Görünmeyen varlıkları hiç çizmez' },
    { slug: 'moreculling', name: 'More Culling', role: 'Görünmeyen blok yüzeylerini eler' },
    { slug: 'sodium-extra', name: 'Sodium Extra', role: 'Sodium’a ek görsel/performans ayarları' },
    { slug: 'krypton', name: 'Krypton', role: 'Ağ katmanını hafifletir — sunucularda gecikme' },
    { slug: 'c2me-fabric', name: 'C2ME', role: 'Chunk yüklemeyi çok çekirdeğe yayar' },
    { slug: 'vmp-fabric', name: 'Very Many Players', role: 'Kalabalık sunucularda kare hızını korur' },
    { slug: 'scalablelux', name: 'ScalableLux', role: 'Işık hesabını ayrı çekirdeklere taşır' },
    { slug: 'threadtweak', name: 'ThreadTweak', role: 'İş parçacığı önceliklerini düzenler' },
    { slug: 'dynamic-fps', name: 'Dynamic FPS', role: 'Pencere arkadayken güç harcamaz' },
    { slug: 'fastquit', name: 'FastQuit', role: 'Dünyadan çıkışı bekletmez' },
    { slug: 'modernfix', name: 'ModernFix', role: 'Açılışı kısaltır, bellek sızıntılarını kapatır' },
    { slug: 'noisium', name: 'Noisium', role: 'Dünya üretimini hızlandırır' },
    { slug: 'bobby', name: 'Bobby', role: 'Sunucunun izin verdiğinden uzağı görmenizi sağlar' },

    { slug: 'modmenu', name: 'Mod Menu', role: 'Kurulu modları ve ayarlarını oyun içinden yönetir' },
    { slug: 'reeses-sodium-options', name: 'Reese’s Sodium Options', role: 'Sodium ayar ekranını kullanışlı hale getirir' },
    { slug: 'zoomify', name: 'Zoomify', role: 'Yakınlaştırma tuşu' },
    { slug: 'appleskin', name: 'AppleSkin', role: 'Açlık ve doygunluk bilgisini gösterir' },
    { slug: 'mouse-tweaks', name: 'Mouse Tweaks', role: 'Envanterde fare ile hızlı taşıma' },
    { slug: '3dskinlayers', name: '3D Skin Layers', role: 'Skin’in üst katmanını üç boyutlu gösterir' },
    { slug: 'no-chat-reports', name: 'No Chat Reports', role: 'Sohbet mesajlarının imzalanmasını kapatır' },
    { slug: 'simple-voice-chat', name: 'Simple Voice Chat', role: 'Destekleyen sunucularda sesli konuşma' },
    { slug: 'controlify', name: 'Controlify', role: 'Oyun kolu desteği' }
  ]
}

/**
 * 1.8.9 was tried and dropped, loader and all.
 *
 * Legacy Fabric API is distributed two ways and neither works unattended: the
 * Modrinth file is one jar carrying modules for 1.3.2 through 1.12.2, which
 * Fabric rejects because most declare the wrong Minecraft version, while the
 * maven artifact for 1.8.9 is an empty 5 KB marker with no modules at all, so
 * mods needing them refuse to load. Two attempts reached the player and neither
 * started the game, so the whole thing came out rather than shipping a third
 * guess.
 */

/**
 * Sweetie Pack was here and was withdrawn.
 *
 * Ninety-odd mods held together by libraries, and the launcher could not keep
 * it standing: an addon whose base mod is not on Modrinth at all, four texture
 * packs that had to be told apart from mods, entries with no build for the one
 * Minecraft version the pack targets. Each was fixed, and the next launch found
 * the next one. A curated pack is a promise that it works; this one could not
 * be made to keep it from a list of Modrinth slugs, so it is gone rather than
 * shipped half-working.
 *
 * The fixes it forced are worth keeping and stay in place — the Forge installer
 * chain, the client jar kept off a patched loader's classpath, entries
 * installed as whatever Modrinth says they are, and the mod jar checks. Those
 * were launcher bugs that this pack merely happened to expose; every Forge
 * profile was hitting them.
 */

/**
 * The PvP pack, built for pisanpvp and the servers like it.
 *
 * Two deliberate decisions sit behind the list.
 *
 * Nothing here removes a vanilla delay or acts for the player. Modrinth is full
 * of PvP mods that shorten the hit cooldown, place crystals with no delay or
 * swap a totem in automatically, and one of the better-known ones advertises
 * "anti-ban delays" outright. They would be the difference between winning and
 * losing, which is exactly why the servers this pack is named after ban them —
 * a launcher that installs them hands the player a ban, not an advantage. What
 * is left is the honest half: frames, latency and legibility.
 *
 * The texture side is deliberately a choice rather than a result. Resource packs
 * all paint the same textures, so enabling the lot of them would leave whichever
 * one happened to sort last on top. They are installed and left switched off,
 * and the player picks one in game — which is also why the kit packs for crystal
 * and mace can sit side by side here without fighting each other.
 *
 * What Lunar, Badlion and Feather add on top of the game — particles,
 * keystrokes, CPS, hit colour, freelook and the rest — comes from AxolotlClient,
 * where those modules start switched off. Two things about it were found by
 * running the pack rather than by reading about it:
 *
 *  - Its zoom and Zoomify both sit on C and multiply, so a 4x zoom came out as
 *    16x. AxolotlClient brings its own, so Zoomify is not in this pack. On
 *    1.21.11 PvP Tweaks has a third zoom on the same key, which it only turns off
 *    by itself when Zoomify is present; there the player switches it off in PvP
 *    Tweaks. Its 26.x builds do not register the key.
 *  - Its motion blur does not compile on 26.3 (3.2.2 and 3.2.3 both): turning it
 *    on fails the resource reload and drops the player out of the server. Motion
 *    blur therefore comes from Natural Motion Blur, which works on every version
 *    the pack is offered for, and the note says to leave the other one alone.
 */
/** Texture packs that still publish in the folder layout 1.8.9 and 1.12.2 read. */
const OLD_TEXTURES: PackMod[] = [
  { slug: 'pvp-crosshair', name: 'PvP Crosshair', role: 'PvP için nişangâh' },
  { slug: 'short-pvp-swords', name: 'PvP Swords', role: 'Kısa kılıç dokusu — ekranı kapatmaz' },
  { slug: 'better-low-fire', name: 'Better Low Fire', role: 'Ateşi alçaltan doku — ekranı kapatmaz' }
]

const OLD_NOTE =
  'Bu sürümde Fabric yok, paket Forge ile kurulur. Bütün ayarlar oyunda Sağ Shift ile açılan OneConfig ' +
  'menüsündedir: motion blur, parçacıklar, nişangâh, keystrokes ve diğerleri. OneConfig ilk açılışta kendini ' +
  'internetten indirir. Doku paketleri kendiliğinden açılmaz; Seçenekler → Kaynak Paketleri’nden seçin.'

/**
 * What Lunar and Badlion were on the old versions, out of Forge mods.
 *
 * The Polyfrost family shares one settings screen, OneConfig, which each of its
 * mods fetches on first start. Every entry was in the game together when the
 * list was made. Some well known ones are missing on purpose: MixinBooter,
 * Ksyxis and Zume bring a newer Mixin that 1.8.9 dies on, and Modern Sound does
 * not find its own library there.
 */
const FORGE_1_8_9: PackEdition = {
  versions: ['1.8.9'],
  loader: 'forge',
  modrinthLoaders: ['forge'],
  mods: [
    { slug: 'patcher', name: 'PolyPatcher', role: 'Hata düzeltmeleri, performans ve ses ayarları', essential: true },
    { slug: 'entityculling', name: 'Entity Culling', role: 'Görünmeyen varlıkları hiç çizmez', essential: true },
    { slug: 'serverlistbufferfixer', name: 'Server List Buffer Fixer', role: 'Sunucu listesini hızlı açar' },
    { slug: 'idletweaks', name: 'IdleTweaks', role: 'Pencere arkadayken güç harcamaz' },
    { slug: 'crashpatch', name: 'CrashPatch', role: 'Çökmede oyunu kapatmak yerine menüye döner' },

    { slug: 'evergreenhud', name: 'EvergreenHUD', role: 'Keystrokes, CPS, FPS, ping ve zırh göstergeleri' },
    { slug: 'vanillahud', name: 'VanillaHUD', role: 'Oyunun kendi göstergelerini taşır ve boyutlandırır' },
    { slug: 'polyblur', name: 'PolyBlur', role: 'Motion blur' },
    { slug: 'overflowparticles', name: 'OverflowParticles', role: 'Parçacık türü, boyutu ve rengi' },
    { slug: 'crosshair', name: 'PolyCrosshair', role: 'Nişangâhı kendiniz çizersiniz' },
    { slug: 'damagetint', name: 'DamageTint', role: 'Vuruş rengini değiştirir' },
    { slug: 'hitbox', name: 'PolyHitbox', role: 'Çarpışma kutularının görünümü' },
    { slug: 'animations', name: 'OverflowAnimations', role: '1.7 vuruş ve blok animasyonları' },
    { slug: 'polysprint', name: 'PolySprint', role: 'Koşmayı ve eğilmeyi basılı tutmadan sürdürür' },
    { slug: 'epiczoomer', name: 'EpicZoomer', role: 'Zoom' },
    { slug: 'polytime', name: 'PolyTime', role: 'Günün saatini yalnızca sizde değiştirir' },
    { slug: 'polyweather', name: 'PolyWeather', role: 'Havayı yalnızca sizde değiştirir' },
    { slug: 'polynametag', name: 'PolyNametag', role: 'İsim etiketlerinin görünümü' },
    { slug: 'glintcolorizer', name: 'GlintColorizer', role: 'Büyü parıltısının rengi' },
    { slug: 'colorsaturation', name: 'ColorSaturation', role: 'Renk doygunluğu' },
    { slug: 'chatting', name: 'Chatting', role: 'Sohbet penceresini düzenler' },
    { slug: '3dskinlayers', name: '3D Skin Layers', role: 'Skin’in üst katmanını üç boyutlu gösterir' },

    ...OLD_TEXTURES
  ],
  note: OLD_NOTE
}

const FORGE_1_12_2: PackEdition = {
  versions: ['1.12.2'],
  loader: 'forge',
  modrinthLoaders: ['forge'],
  mods: [
    { slug: 'mixinbooter', name: 'MixinBooter', role: 'Diğer modların dayandığı temel', essential: true },
    { slug: 'patcher', name: 'PolyPatcher', role: 'Hata düzeltmeleri, performans ve ses ayarları', essential: true },
    { slug: 'entityculling', name: 'Entity Culling', role: 'Görünmeyen varlıkları hiç çizmez' },
    { slug: 'vanillafix', name: 'VanillaFix', role: 'Çökmede oyunu kapatmak yerine menüye döner' },
    { slug: 'foamfix', name: 'FoamFix', role: 'Bellek kullanımını ciddi ölçüde düşürür' },
    { slug: 'gnetum', name: 'Gnetum', role: 'Arayüz ve HUD çizimini toplu hale getirir' },
    { slug: 'ai-improvements', name: 'AI Improvements', role: 'Oyun mantığını hızlandırır, davranışı değiştirmeden' },
    { slug: 'ksyxis', name: 'Ksyxis', role: 'Dünyaları daha hızlı açar' },
    { slug: 'asynclogger', name: 'AsyncLogger', role: 'Günlük yazımını ayrı çekirdeğe taşır' },
    { slug: 'idletweaks', name: 'IdleTweaks', role: 'Pencere arkadayken güç harcamaz' },

    { slug: 'evergreenhud', name: 'EvergreenHUD', role: 'Keystrokes, CPS, FPS, ping ve zırh göstergeleri' },
    { slug: 'polyblur', name: 'PolyBlur', role: 'Motion blur' },
    { slug: 'polysprint', name: 'PolySprint', role: 'Koşmayı ve eğilmeyi basılı tutmadan sürdürür' },
    { slug: 'zume', name: 'Zume', role: 'Zoom' },
    { slug: 'polytime', name: 'PolyTime', role: 'Günün saatini yalnızca sizde değiştirir' },
    { slug: 'polyweather', name: 'PolyWeather', role: 'Havayı yalnızca sizde değiştirir' },
    { slug: 'glintcolorizer', name: 'GlintColorizer', role: 'Büyü parıltısının rengi' },
    { slug: 'appleskin', name: 'AppleSkin', role: 'Açlık ve doygunluk bilgisini gösterir' },
    { slug: 'controlling', name: 'Controlling', role: 'Tuş ayarlarında arama yapar' },
    { slug: '3dskinlayers', name: '3D Skin Layers', role: 'Skin’in üst katmanını üç boyutlu gösterir' },

    ...OLD_TEXTURES
  ],
  note: OLD_NOTE
}

const PVP: CuratedPack = {
  id: 'pisanpvp-optimized',
  name: 'PisanPvP Optimizet',
  summary:
    'pisanpvp ve diğer PvP sunucuları için paket: gecikmeyi ve kare düşmesini azaltan performans ' +
    'modları, bir de crystal ve mace dahil PvP kitlerine hazırlanmış doku paketleri. Doku paketleri kurulur ' +
    'ama açılmaz; hangisini kullanacağınızı oyun içinden siz seçersiniz.',
  icon: '⚔️',
  loader: 'fabric',
  modrinthLoaders: ['fabric'],
  // A PvP pack for versions nobody plays PvP on is a pack for nobody. From here on
  // every version, and below it the ones server and mod statistics show players on.
  since: '1.21.11',
  also: ['1.21.10', '1.21.8', '1.21.4', '1.21.1', '1.20.1', '1.16.5', '1.12.2', '1.8.9'],
  recommended: [
    { version: '26.3', why: 'Güncel sürüm' },
    { version: '26.2', why: 'Sunucuların ve modların çoğu burada' },
    { version: '1.21.11', why: '1.21 serisinin sonu' },
    { version: '1.8.9', why: 'Klasik PvP sürümü, Forge ile' }
  ],
  editions: [FORGE_1_12_2, FORGE_1_8_9],
  /**
   * Libraries, then performance, then what the player sees, then the texture
   * packs — which is also the install order, so a dependency is already present
   * by the time something asks for it.
   */
  mods: [
    { slug: 'fabric-api', name: 'Fabric API', role: 'Diğer modların dayandığı temel', essential: true },
    { slug: 'cloth-config', name: 'Cloth Config', role: 'Ayar ekranı kütüphanesi' },
    { slug: 'yacl', name: 'YetAnotherConfigLib', role: 'Ayar ekranı kütüphanesi' },

    { slug: 'sodium', name: 'Sodium', role: 'Render motorunu baştan yazar — en büyük FPS kazancı', essential: true },
    { slug: 'lithium', name: 'Lithium', role: 'Oyun mantığını hızlandırır, davranışı değiştirmeden' },
    { slug: 'ferrite-core', name: 'FerriteCore', role: 'Bellek kullanımını ciddi ölçüde düşürür' },
    { slug: 'immediatelyfast', name: 'ImmediatelyFast', role: 'Arayüz ve HUD çizimini toplu hale getirir' },
    { slug: 'entityculling', name: 'Entity Culling', role: 'Görünmeyen varlıkları hiç çizmez' },
    { slug: 'moreculling', name: 'More Culling', role: 'Görünmeyen blok yüzeylerini eler' },
    { slug: 'sodium-extra', name: 'Sodium Extra', role: 'Sodium’a ek görsel/performans ayarları' },
    { slug: 'krypton', name: 'Krypton', role: 'Ağ katmanını hafifletir — sunucularda gecikme' },
    { slug: 'c2me-fabric', name: 'C2ME', role: 'Chunk yüklemeyi çok çekirdeğe yayar' },
    { slug: 'vmp-fabric', name: 'Very Many Players', role: 'Kalabalık sunucularda kare hızını korur' },
    { slug: 'scalablelux', name: 'ScalableLux', role: 'Işık hesabını ayrı çekirdeklere taşır' },
    { slug: 'dynamic-fps', name: 'Dynamic FPS', role: 'Pencere arkadayken güç harcamaz' },
    { slug: 'fastquit', name: 'FastQuit', role: 'Dünyadan çıkışı bekletmez' },

    { slug: 'modmenu', name: 'Mod Menu', role: 'Kurulu modları ve ayarlarını oyun içinden yönetir' },
    { slug: 'reeses-sodium-options', name: 'Reese’s Sodium Options', role: 'Sodium ayar ekranını kullanışlı hale getirir' },
    { slug: 'axolotlclient', name: 'AxolotlClient', role: 'Lunar ve Feather’daki özellikler tek modda: parçacıklar, keystrokes, CPS, hit color, zoom' },
    {
      slug: 'natural-motion-blur',
      name: 'Natural Motion Blur',
      role: 'Motion blur — /mb komutuyla ayarlanır',
      // Its 1.20.1 file is the 1.19.4 build, whose library stops the game from
      // starting. AxolotlClient's own motion blur works there.
      brokenOn: ['1.20.1']
    },
    { slug: 'raised', name: 'Raised', role: 'Arayüzü yukarı alır — can ve sayılar net görünür' },
    { slug: 'appleskin', name: 'AppleSkin', role: 'Açlık ve doygunluk bilgisini gösterir' },
    { slug: 'durability-tooltip', name: 'Durability Tooltip', role: 'Eşyanın kalan dayanıklılığını gösterir' },
    { slug: 'totemcounter', name: 'TotemCounter', role: 'Patlayan totemleri sayar' },
    { slug: 'pvphitsound', name: 'PvP Hit Sound', role: 'Tam vuruşta sesli geri bildirim' },
    {
      slug: 'pvptweak',
      name: 'PvP Tweaks',
      role: 'PvP seslerini ve görsellerini ayarlamanızı sağlar',
      // One of its mixins looks for something 1.21.10 no longer has.
      brokenOn: ['1.21.10']
    },
    { slug: 'mace-hitboxes', name: 'Mace Hitboxes', role: 'Mace elinizdeyken çarpışma kutularını açar' },
    { slug: 'mouse-tweaks', name: 'Mouse Tweaks', role: 'Envanterde fare ile hızlı taşıma' },
    { slug: '3dskinlayers', name: '3D Skin Layers', role: 'Skin’in üst katmanını üç boyutlu gösterir' },
    { slug: 'no-chat-reports', name: 'No Chat Reports', role: 'Sohbet mesajlarının imzalanmasını kapatır' },

    { slug: 'spunky-pvp-texture-pack', name: 'Spunky PvP', role: 'PvP için hazırlanmış doku paketi' },
    { slug: 'pvp-essentials', name: 'PvP Essentials', role: 'Görüşü kapatan efektleri kısan doku paketi' },
    { slug: 'pvp-utils', name: 'PvP Utils', role: 'Vanilla görünümü koruyan PvP düzenlemeleri' },
    { slug: 'pvp-crosshair', name: 'PvP Crosshair', role: 'PvP için nişangâh' },
    { slug: 'short-pvp-swords', name: 'PvP Swords', role: 'Kısa kılıç dokusu — ekranı kapatmaz' },
    { slug: 'crystal-pvp-perfect-pack', name: 'Crystal PvP Perfect Pack', role: 'Crystal PvP için doku paketi' },
    { slug: 'mace-fusion', name: 'Mace Fusion', role: 'Mace için üç boyutlu doku' },
    { slug: 'low-mace', name: 'Low Mace', role: 'Mace’i aşağı çeken doku — ekranı kapatmaz' }
  ],
  bundled: [
    { id: 'pisankus-glass', name: 'PisanKus Glass', role: 'Cam görünümlü mod menüsü — Sağ Shift ile açılır' }
  ],
  note:
    'Doku paketleri profilin resourcepacks klasörüne kurulur, kendiliğinden açılmaz: oyun içinde ' +
    'Seçenekler → Kaynak Paketleri’nden birini seçin. Paketteki modlar vuruş gecikmesini kaldıran ya da ' +
    'yerinize oynayan modlar değil; o tür modlar PvP sunucularının çoğunda yasaklıdır. ' +
    'Lunar ve Feather tarzı özellikler oyunda Sağ Shift ile açılan mod menüsündedir ve kapalı gelir; ' +
    'motion blur da oradan ayarlanır.'
}

export const PACKS: CuratedPack[] = [MODERN, PVP]

export function packById(id: string): CuratedPack | undefined {
  return PACKS.find((pack) => pack.id === id)
}

