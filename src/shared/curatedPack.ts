import type { LoaderId } from './types'

/**
 * The launcher's own pack.
 *
 * It is not a Modrinth project or a .mrpack. It is a list this launcher
 * curates, resolved against Modrinth at install time, so a pack written today
 * still works on a Minecraft version that did not exist when it was written.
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
  /** A mod it took the place of: starts of its file names, and the first version of ours that did. */
  replaces?: { files: string; since: string }
  /** A mod the game does not start with next to this one: start of its file names. */
  clashes?: string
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
  /** What the pack is made of where the list above does not fit. */
  editions?: PackEdition[]
  /** Slugs older lists had. A pack update takes them out of profiles made back then. */
  withdrawn?: string[]
}

/**
 * The same pack on versions where its usual list does not fit.
 *
 * Fabric and the mods written for it start at 1.14. Before that the good mods
 * are Forge ones, by other people and under other names, so an old version is
 * not this list with holes in it: it is another list with the same purpose.
 * The versions with PisanFPS have one because it takes Sodium's place.
 */
export interface PackEdition {
  versions: string[]
  loader: LoaderId
  modrinthLoaders: string[]
  mods: PackMod[]
  note?: string
  /** In place of the pack's own, where the version has others. */
  bundled?: BundledMod[]
  withdrawn?: string[]
}

/** A pack as it is on one Minecraft version. */
export function packFor(pack: CuratedPack, gameVersion: string): CuratedPack {
  const edition = pack.editions?.find((entry) => entry.versions.includes(gameVersion))
  if (!edition) return pack
  const { loader, modrinthLoaders, mods, note, bundled = pack.bundled, withdrawn = pack.withdrawn } = edition
  return { ...pack, loader, modrinthLoaders, mods, note, bundled, withdrawn, editions: undefined }
}

/** Every mod the launcher ships for its packs, whichever version they are for. */
export function bundledMods(packs: CuratedPack[] = PACKS): BundledMod[] {
  return [...new Set(packs.flatMap((pack) => [pack, ...(pack.editions ?? [])]).flatMap((list) => list.bundled ?? []))]
}

/** Whether a pack's mods run in a profile. Quilt runs Fabric mods, and nothing else mixes. */
export function packFits(pack: CuratedPack, profile: { gameVersion: string; loader: LoaderId }): boolean {
  const { loader } = packFor(pack, profile.gameVersion)
  return profile.loader === loader || (loader === 'fabric' && profile.loader === 'quilt')
}

/** Whether a pack is made for a version: every one from `since` on, and the older ones it names. */
export function packOffers(pack: CuratedPack, gameVersion: string): boolean {
  return !pack.since || compareVersions(gameVersion, pack.since) >= 0 || (pack.also ?? []).includes(gameVersion)
}

export function compareVersions(left: string, right: string): number {
  const parse = (value: string): number[] => value.split('.').map((part) => Number.parseInt(part, 10) || 0)
  const a = parse(left)
  const b = parse(right)
  for (let i = 0; i < Math.max(a.length, b.length); i++) {
    const diff = (a[i] ?? 0) - (b[i] ?? 0)
    if (diff !== 0) return diff
  }
  return 0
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
 * One pack for everyday play and for pisanpvp and the servers like it.
 *
 * There used to be two, Pisan Optimized and PisanPvP Optimizet, and two thirds
 * of their lists were the same mods. Players had to choose between performance
 * and the PvP features and could not tell what they gave up, so the lists are
 * one now. Two deliberate decisions sit behind it.
 *
 * Nothing here removes a vanilla delay or acts for the player. Modrinth is full
 * of PvP mods that shorten the hit cooldown, place crystals with no delay or
 * swap a totem in automatically, and one of the better-known ones advertises
 * "anti-ban delays" outright. They would be the difference between winning and
 * losing, which is exactly why the servers this pack is made for ban them —
 * a launcher that installs them hands the player a ban, not an advantage. What
 * is left is the honest half: frames, latency and legibility.
 *
 * The texture side is deliberately a choice rather than a result. Resource packs
 * all paint the same textures, so enabling the lot of them would leave whichever
 * one happened to sort last on top. They are installed and left switched off,
 * and the player picks one in game — which is also why the kit packs for crystal
 * and mace can sit side by side here without fighting each other.
 *
 * What Lunar, Badlion and Feather add on top of the game — keystrokes, CPS, hit
 * colour, freelook, waypoints and the rest — comes from PisanClient, the
 * launcher's own mod in `glass-mod/`. It starts with everything switched off.
 * It has a zoom on C, so Zoomify is not in this pack: both would act at once,
 * and a 4x zoom came out as 16x. Neither is PvP Tweaks, whose 1.21.11 build has
 * a third zoom on the same key. There is no motion blur, on any version.
 */
/** Texture packs that still publish in the folder layout 1.8.9 and 1.12.2 read. */
const OLD_TEXTURES: PackMod[] = [
  { slug: 'pvp-crosshair', name: 'PvP Crosshair', role: 'PvP için nişangâh' },
  { slug: 'short-pvp-swords', name: 'PvP Swords', role: 'Kısa kılıç dokusu — ekranı kapatmaz' },
  { slug: 'better-low-fire', name: 'Better Low Fire', role: 'Ateşi alçaltan doku — ekranı kapatmaz' }
]

const OLD_NOTE =
  'Bu sürümde Fabric yok, paket Forge ile kurulur. Bütün ayarlar oyunda Sağ Shift ile açılan mod ' +
  'menüsündedir: parçacıklar, nişangâh, keystrokes ve diğerleri. Modların ortak kütüphanesi ' +
  'OneConfig ilk açılışta kendini internetten indirir. Doku paketleri kendiliğinden açılmaz; Seçenekler → Kaynak Paketleri’nden seçin.'

/**
 * What Lunar and Badlion were on the old versions, out of Forge mods.
 *
 * The Polyfrost family keeps its settings in one library, OneConfig, which each
 * of its mods fetches on first start. The bundled menu shows them in place of
 * OneConfig's own screen. Every entry was in the game together when the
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

/**
 * Libraries, then performance, then what the player sees, then the texture
 * packs — which is also the install order, so a dependency is already present
 * by the time something asks for it.
 */
const USUAL: PackMod[] = [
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
  { slug: 'raised', name: 'Raised', role: 'Arayüzü yukarı alır — can ve sayılar net görünür' },
  { slug: 'appleskin', name: 'AppleSkin', role: 'Açlık ve doygunluk bilgisini gösterir' },
  { slug: 'durability-tooltip', name: 'Durability Tooltip', role: 'Eşyanın kalan dayanıklılığını gösterir' },
  { slug: 'totemcounter', name: 'TotemCounter', role: 'Patlayan totemleri sayar' },
  { slug: 'pvphitsound', name: 'PvP Hit Sound', role: 'Tam vuruşta sesli geri bildirim' },
  { slug: 'mace-hitboxes', name: 'Mace Hitboxes', role: 'Mace elinizdeyken çarpışma kutularını açar' },
  { slug: 'mouse-tweaks', name: 'Mouse Tweaks', role: 'Envanterde fare ile hızlı taşıma' },
  { slug: '3dskinlayers', name: '3D Skin Layers', role: 'Skin’in üst katmanını üç boyutlu gösterir' },
  { slug: 'no-chat-reports', name: 'No Chat Reports', role: 'Sohbet mesajlarının imzalanmasını kapatır' },
  { slug: 'simple-voice-chat', name: 'Simple Voice Chat', role: 'Destekleyen sunucularda sesli konuşma' },
  { slug: 'controlify', name: 'Controlify', role: 'Oyun kolu desteği' },

  { slug: 'spunky-pvp-texture-pack', name: 'Spunky PvP', role: 'PvP için hazırlanmış doku paketi' },
  { slug: 'pvp-essentials', name: 'PvP Essentials', role: 'Görüşü kapatan efektleri kısan doku paketi' },
  { slug: 'pvp-utils', name: 'PvP Utils', role: 'Vanilla görünümü koruyan PvP düzenlemeleri' },
  { slug: 'pvp-crosshair', name: 'PvP Crosshair', role: 'PvP için nişangâh' },
  { slug: 'short-pvp-swords', name: 'PvP Swords', role: 'Kısa kılıç dokusu — ekranı kapatmaz' },
  { slug: 'crystal-pvp-perfect-pack', name: 'Crystal PvP Perfect Pack', role: 'Crystal PvP için doku paketi' },
  { slug: 'mace-fusion', name: 'Mace Fusion', role: 'Mace için üç boyutlu doku' },
  { slug: 'low-mace', name: 'Low Mace', role: 'Mace’i aşağı çeken doku — ekranı kapatmaz' }
]

const NOTE =
  'Doku paketleri profilin resourcepacks klasörüne kurulur, kendiliğinden açılmaz: oyun içinde ' +
  'Seçenekler → Kaynak Paketleri’nden birini seçin. Paketteki modlar vuruş gecikmesini kaldıran ya da ' +
  'yerinize oynayan modlar değil; o tür modlar PvP sunucularının çoğunda yasaklıdır. ' +
  'Lunar ve Feather tarzı özellikler oyunda Sağ Shift ile açılan mod menüsündedir ve kapalı gelir.'

const PISAN_CLIENT: BundledMod = {
  id: 'pisankus-glass',
  name: 'PisanClient',
  role: 'Cam görünümlü mod menüsü — Sağ Shift ile açılır',
  // That one did these things before, on the same keys: with both, a zoom acts twice.
  replaces: { files: 'axolotlclient-', since: '1.2.0' }
}

const PISAN_FPS: BundledMod = {
  id: 'pisanfps',
  name: 'PisanFPS',
  role: 'FPS’i artıran kendi modumuz — Sodium’un yerine geçer',
  clashes: 'sodium-fabric-'
}

// The first two zoom on the same key as PisanClient, which does what the third did. The last two are motion blur.
const WITHDRAWN = ['zoomify', 'pvptweak', 'axolotlclient', 'natural-motion-blur', 'polyblur']

/** What the pack keeps of the usual list next to PisanFPS. */
const BESIDE_PISAN_FPS = [
  'fabric-api', 'fabric-language-kotlin', 'cloth-config', 'yacl', 'placeholder-api',
  'lithium', 'krypton', 'bobby',
  'modmenu', 'appleskin', 'totemcounter', 'pvphitsound',
  'spunky-pvp-texture-pack', 'pvp-essentials', 'pvp-utils', 'pvp-crosshair', 'short-pvp-swords',
  'crystal-pvp-perfect-pack', 'mace-fusion', 'low-mace'
]

/**
 * The pack on the versions PisanFPS is written for.
 *
 * It draws the world in Sodium's place and the game does not start with both,
 * so Sodium, its add-ons and the other mods that change how things are drawn are
 * not in this list. They are withdrawn rather than just left out: a profile from
 * before has them, and PisanFPS can only come in once they are gone. Elsewhere
 * there is no build of it, and the usual list stays.
 *
 * For a build for another version, put it in `resources/mods` as
 * `pisanfps-<version>+mc<minecraft>.jar` and add the version here.
 */
const WITH_PISAN_FPS: PackEdition = {
  versions: ['26.3'],
  loader: 'fabric',
  modrinthLoaders: ['fabric'],
  mods: [
    ...USUAL.filter((mod) => BESIDE_PISAN_FPS.includes(mod.slug)),
    { slug: 'ukulib', name: 'ukulib', role: 'Ayar ekranı kütüphanesi' }
  ],
  bundled: [PISAN_FPS, PISAN_CLIENT],
  withdrawn: [...WITHDRAWN, ...USUAL.map((mod) => mod.slug).filter((slug) => !BESIDE_PISAN_FPS.includes(slug))],
  note: NOTE
}

const PISAN: CuratedPack = {
  id: 'pisan-optimized',
  name: 'Pisan Optimized',
  summary:
    'Performans modları, günlük oyunu rahatlatan eklentiler, Lunar ve Feather tarzı özellikler ve PvP doku ' +
    'paketleri tek pakette. Tek seferde kurulur, oyun ayarlarınıza dokunmaz.',
  icon: '🚀',
  loader: 'fabric',
  modrinthLoaders: ['fabric'],
  // From here on every version, and below it the ones server and mod statistics
  // show players on. A version nobody plays is one nobody has tried the pack on.
  since: '1.21.11',
  also: ['1.21.10', '1.21.8', '1.21.4', '1.21.1', '1.20.1', '1.16.5', '1.12.2', '1.8.9'],
  recommended: [
    // First, and so the one the dialog starts on: it is what the pack is built around.
    { version: '26.3', why: 'En optimize sürüm' },
    { version: '26.4.1', why: 'Güncel sürüm' },
    { version: '26.2', why: 'Sunucuların ve modların çoğu burada' },
    { version: '1.21.11', why: '1.21 serisinin sonu' },
    { version: '1.8.9', why: 'Klasik PvP sürümü, Forge ile' }
  ],
  editions: [WITH_PISAN_FPS, FORGE_1_12_2, FORGE_1_8_9],
  withdrawn: WITHDRAWN,
  mods: USUAL,
  bundled: [PISAN_CLIENT],
  note: NOTE
}

export const PACKS: CuratedPack[] = [PISAN]

export function packById(id: string): CuratedPack | undefined {
  return PACKS.find((pack) => pack.id === id)
}

