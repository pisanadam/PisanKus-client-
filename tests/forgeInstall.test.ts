import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import { dropEmptyOptions } from '../src/main/minecraft/launchArgs.ts'
import { mavenPath } from '../src/main/minecraft/libraries.ts'
import { PACKS, packFits, packFor, packOffers } from '../src/shared/curatedPack.ts'

/**
 * Forge and NeoForge from 1.17 on do not ship a ready client. Their installer
 * ships a recipe — a chain of Java tools that turn Mojang's client jar into the
 * `-srg`, `-extra` and `-client` jars the loader launches from. The launcher
 * never ran it, so those three files were never created and every Forge profile
 * died before drawing a frame:
 *
 *   java.io.IOException: Invalid paths argument, contained no existing paths:
 *     [... client-1.20.1-20230612.114412-srg.jar, ... -extra.jar, ... -client.jar]
 */
test('the loader recipe runs before the game starts', () => {
  const launcher = readFileSync('src/main/minecraft/launcher.ts', 'utf8')

  const download = launcher.indexOf('await downloadAll(')
  const processors = launcher.indexOf('await runInstallerProcessors(')
  const spawn = launcher.indexOf('spawn(javaPath')

  assert.ok(download > 0 && processors > 0 && spawn > 0)
  // Mojang's client jar is the chain's input, so the download has to come first.
  assert.ok(download < processors, 'istemci jar’ı işlemcilerden önce inmeli')
  assert.ok(processors < spawn, 'işlemciler oyun başlamadan önce çalışmalı')
})

test('a version json without its recipe is not treated as installed', () => {
  const loaders = readFileSync('src/main/minecraft/loaders/index.ts', 'utf8')
  assert.match(loaders, /if \(loader !== 'forge' && loader !== 'neoforge'\) return versionId/)
  assert.match(loaders, /install_profile\.json/)
})

test('only the client half of the recipe runs, and only once', () => {
  const source = readFileSync('src/main/minecraft/loaders/forgeProcessors.ts', 'utf8')

  // A server-only step must not run for a client install.
  assert.match(source, /!processor\.sides \|\| processor\.sides\.includes\('client'\)/)
  // Already-built outputs mean the chain is skipped: it costs minutes.
  assert.match(source, /if \(outputs\.length > 0 && done\.every\(Boolean\)\) return/)
  // A tool that exits 0 without writing anything must fail here, not later as
  // the loader's own crash.
  assert.match(source, /şu dosyalar üretilemedi/)
  // Fabric, Quilt and OptiFine have no such file and must pass straight through.
  assert.match(source, /if \(!profile\?\.processors\?\.length\) return/)
})

/**
 * An option with an empty value is not the same as an absent one. `--xuid ""`
 * makes the client announce an Xbox identity of "", which servers refuse at the
 * join handshake — reported as "it stays on joining world, then disconnects",
 * with a launcher that said the launch succeeded.
 */
test('an argument with no value is left out rather than passed empty', () => {
  const launcher = readFileSync('src/main/minecraft/launcher.ts', 'utf8')
  assert.match(launcher, /dropEmptyOptions\(gameArgs, \['--xuid', '--clientId', '--userProperties'\]\)/)

  const args = ['--username', 'a', '--xuid', '', '--userType', 'msa', '--clientId', '']
  assert.deepEqual(dropEmptyOptions(args, ['--xuid', '--clientId']), ['--xuid', '--clientId'])
  assert.deepEqual(args, ['--username', 'a', '--userType', 'msa'])

  // A real value is never touched, and neither is an unlisted option.
  const kept = ['--xuid', '2535428', '--server', '']
  assert.deepEqual(dropEmptyOptions(kept, ['--xuid']), [])
  assert.deepEqual(kept, ['--xuid', '2535428', '--server', ''])
})

/**
 * A maven coordinate can name its file extension after an `@`, and Forge's
 * installer relies on it: `de.oceanlabs.mcp:mcp_config:1.20.1-…@zip` and
 * `net.minecraft:client:1.20.1-…:mappings@txt`. Treating the suffix as part of
 * the version built a path into a directory named `…@zip` holding a `.jar`
 * nothing had written, and the very first tool in the chain stopped with
 * "Input does not exist".
 */
test('a maven coordinate may name its own extension', () => {
  assert.equal(
    mavenPath('de.oceanlabs.mcp:mcp_config:1.20.1-20230612.114412@zip').replace(/\\/g, '/'),
    'de/oceanlabs/mcp/mcp_config/1.20.1-20230612.114412/mcp_config-1.20.1-20230612.114412.zip'
  )
  assert.equal(
    mavenPath('net.minecraft:client:1.20.1-20230612.114412:mappings@txt').replace(/\\/g, '/'),
    'net/minecraft/client/1.20.1-20230612.114412/client-1.20.1-20230612.114412-mappings.txt'
  )

  // Everything without an `@` keeps the jar it always had.
  assert.equal(
    mavenPath('net.minecraftforge:forge:1.20.1-47.4.10:client').replace(/\\/g, '/'),
    'net/minecraftforge/forge/1.20.1-47.4.10/forge-1.20.1-47.4.10-client.jar'
  )
  assert.equal(
    mavenPath('org.ow2.asm:asm:9.8').replace(/\\/g, '/'),
    'org/ow2/asm/asm/9.8/asm-9.8.jar'
  )
})

/**
 * Forge from 1.17 on launches from the jars its installer builds, not Mojang's.
 * Adding the untouched client jar alongside them put `net.minecraft.server` on
 * the module path twice, and Java refused to build the layer — with a message
 * that named neither Minecraft nor the loader:
 *
 *   java.lang.module.ResolutionException: Modules _1._20._1 and minecraft
 *   export package net.minecraft.server to module …kotlinforforge.kfflib
 *
 * (`_1._20._1` is what Java calls a jar named `1.20.1.jar`.)
 */
test('the vanilla client jar stays off a patched loader’s classpath', () => {
  const launcher = readFileSync('src/main/minecraft/launcher.ts', 'utf8')
  assert.match(
    launcher,
    /const classpath = patchedByLoader \? libraries\.classpath : \[\.\.\.libraries\.classpath, clientJar\]/
  )
  // Decided by whether the installer shipped a recipe, so old Forge — which does
  // run out of Mojang's jar — still gets it.
  assert.match(launcher, /profile\.loader === 'forge' \|\| profile\.loader === 'neoforge'/)

  const processors = readFileSync('src/main/minecraft/loaders/forgeProcessors.ts', 'utf8')
  assert.match(processors, /export async function loaderPatchesClient/)
  assert.match(processors, /return \(profile\?\.processors\?\.length \?\? 0\) > 0/)
})

/**
 * A curated list is written as names, and a name does not say which folder the
 * file belongs in. Installing everything as a mod put this pack's four texture
 * packs into `mods/`.
 */
test('a pack entry is installed as whatever Modrinth says it is', () => {
  const curated = readFileSync('src/main/content/curated.ts', 'utf8')
  assert.match(curated, /kind: entry\.kind,/)
  assert.doesNotMatch(curated, /kind: 'mod',/)
  // A resource pack lists `minecraft` as its loader, so the pack's mod loader
  // must not be used to narrow it.
  assert.match(curated, /if \(!loaderApplies\(kind\)\) \{/)

  const modrinth = readFileSync('src/main/content/modrinth.ts', 'utf8')
  assert.match(modrinth, /kind: kindOfProjectType\(project\.project_type\)/)
})

/**
 * Sweetie Pack was withdrawn: ninety-odd mods the launcher could not keep
 * standing from a list of Modrinth slugs. The launcher bugs it exposed are
 * fixed and stay fixed — every Forge profile was hitting them — but the pack
 * itself is not shipped half-working.
 */
test('only the packs that can be kept working are offered', () => {
  const pack = readFileSync('src/shared/curatedPack.ts', 'utf8')

  assert.match(pack, /export const PACKS: CuratedPack\[] = \[PISAN]/)
  assert.doesNotMatch(pack, /const SWEETIE/)
  assert.doesNotMatch(pack, /slug: 'the-twilight-forest-dungeons-villages'/)
  assert.doesNotMatch(pack, /slug: 'embeddiumplus'/)
})

/**
 * The PvP pack's promise is what it leaves out.
 *
 * Every slug below removes a vanilla delay or plays a part of the fight for the
 * player — no hit cooldown, instant crystals, automatic totems, inventory kits
 * with "anti-ban delays". They are banned on the servers the pack is named
 * after, so installing one would hand the player a ban rather than an edge.
 */
test('the pack ships nothing that plays for the player', () => {
  const pack = readFileSync('src/shared/curatedPack.ts', 'utf8')

  for (const slug of [
    'pvp-optmizer',
    'combo-pvp',
    'eron4us-pvp-utils',
    'fast-crystals',
    'g1axcrystaloptimizer',
    'shikarus-crystal-optimizer',
    'fleckycrystaloptimizer',
    'sillys-auto-totem',
    'autototem-plus'
  ]) {
    assert.doesNotMatch(pack, new RegExp(`slug: '${slug}'`), `${slug} must stay out of the pack`)
  }
})

/**
 * The Lunar and Feather style features come from PisanClient, the launcher's own
 * mod. AxolotlClient did that before; it and Zoomify zoom on the same key, so
 * neither may come back, and a pack update takes them out of older profiles.
 */
test('the pack carries the client features without the clash', () => {
  const pvp = PACKS.find((pack) => pack.id === 'pisan-optimized')
  assert.ok(pvp)
  const slugs = pvp.mods.map((mod) => mod.slug)

  assert.deepEqual(pvp.bundled?.map((mod) => mod.name), ['PisanClient'])
  for (const slug of ['zoomify', 'axolotlclient']) {
    assert.ok(!slugs.includes(slug), `${slug} zooms on C as well`)
    assert.ok(pvp.withdrawn?.includes(slug))
  }
  // No version has a motion blur, and a pack update takes the old ones out.
  for (const slug of ['natural-motion-blur', 'polyblur']) {
    assert.ok(![pvp, ...pvp.editions!].some((list) => list.mods.some((mod) => mod.slug === slug)), slug)
    assert.ok(pvp.withdrawn?.includes(slug))
  }
  assert.equal(new Set(slugs).size, slugs.length)
})

/**
 * The Turkish sentence is the translation key, so a note reworded here and not in
 * the tables quietly shows Turkish to everyone else.
 */
test('every sentence a pack shows has a translation', () => {
  const english = readFileSync('src/shared/i18n/en.ts', 'utf8')
  for (const pack of PACKS) {
    const editions = [pack, ...(pack.editions ?? [])]
    const shown = [
      pack.summary,
      ...pack.recommended.map((entry) => entry.why),
      ...editions.map((edition) => edition.note),
      ...editions.flatMap((edition) => edition.mods.map((mod) => mod.role)),
      ...editions.flatMap((edition) => edition.bundled ?? []).map((mod) => mod.role)
    ]
    for (const sentence of shown) {
      if (sentence) assert.ok(english.includes(`'${sentence}':`), `çevirisi yok: ${sentence}`)
    }
  }
})

/**
 * A pack built for what current servers run is not offered on versions nobody
 * plays it on, however far back Sodium and Fabric API still publish.
 */
test('a pack can declare the oldest version it is offered for', () => {
  const pack = readFileSync('src/shared/curatedPack.ts', 'utf8')
  assert.match(pack, /since: '1\.21\.11'/)

  const curated = readFileSync('src/main/content/curated.ts', 'utf8')
  assert.match(curated, /packOffers\(pack, version\)/)
  // Below the floor only the versions named one by one, never a range.
  const [pisan] = PACKS
  for (const version of ['1.21.11', '26.3', '26.4', '26.4.1', '27.1', '1.21.1', '1.8.9']) assert.ok(packOffers(pisan, version), version)
  for (const version of ['1.21.9', '1.20.4', '1.19.4', '1.7.10']) assert.ok(!packOffers(pisan, version), version)
})

/**
 * Fabric starts at 1.14, so 1.8.9 and 1.12.2 get a Forge list under the same
 * name. A Fabric jar in there would be a game that does not start.
 */
test('the pack turns into a Forge pack on the versions without Fabric', () => {
  const pvp = PACKS.find((pack) => pack.id === 'pisan-optimized')!

  for (const version of ['1.8.9', '1.12.2']) {
    assert.ok(pvp.also?.includes(version))
    const old = packFor(pvp, version)
    assert.equal(old.loader, 'forge')
    assert.deepEqual(old.modrinthLoaders, ['forge'])
    // The same menu as everywhere else, in a build for Forge.
    assert.deepEqual(old.bundled, pvp.bundled)
    assert.ok(old.mods.some((mod) => mod.essential))
    const slugs = old.mods.map((mod) => mod.slug)
    assert.equal(new Set(slugs).size, slugs.length)
    for (const slug of ['sodium', 'fabric-api']) assert.ok(!slugs.includes(slug))
    for (const slug of ['patcher', 'evergreenhud']) assert.ok(slugs.includes(slug))
  }

  // These bring a Mixin the 1.8.9 mods crash on.
  const oldest = packFor(pvp, '1.8.9').mods.map((mod) => mod.slug)
  for (const slug of ['mixinbooter', 'ksyxis', 'zume', 'modern-sound']) assert.ok(!oldest.includes(slug))

  for (const version of ['1.16.5', '1.20.1', '1.21.1', '26.2', '26.4.1', '27.1']) {
    assert.equal(packFor(pvp, version), pvp)
  }

  assert.ok(packFits(pvp, { gameVersion: '1.8.9', loader: 'forge' }))
  assert.ok(!packFits(pvp, { gameVersion: '1.8.9', loader: 'fabric' }))
  assert.ok(packFits(pvp, { gameVersion: '1.21.11', loader: 'quilt' }))
  assert.ok(!packFits(pvp, { gameVersion: '1.21.11', loader: 'forge' }))
})

/** PisanFPS and Sodium both replace the world renderer, and the game refuses to start with the two. */
test('on 26.3 the pack is built around PisanFPS, without Sodium', () => {
  const pvp = PACKS.find((pack) => pack.id === 'pisan-optimized')!
  const fps = packFor(pvp, '26.3')
  assert.deepEqual(fps.mods.map((mod) => mod.slug).sort(), [
    'appleskin', 'bobby', 'cloth-config', 'crystal-pvp-perfect-pack', 'fabric-api', 'fabric-language-kotlin',
    'krypton', 'lithium', 'low-mace', 'mace-fusion', 'modmenu', 'placeholder-api', 'pvp-crosshair',
    'pvp-essentials', 'pvp-utils', 'pvphitsound', 'short-pvp-swords', 'spunky-pvp-texture-pack',
    'totemcounter', 'ukulib', 'yacl'
  ])
  assert.deepEqual(fps.bundled?.map((mod) => mod.name), ['PisanFPS', 'PisanClient'])
  assert.equal(pvp.recommended[0].version, '26.3')
  // What an older profile has of the usual list is taken out, or PisanFPS could not come in.
  for (const mod of pvp.mods) {
    assert.notEqual(fps.mods.includes(mod), fps.withdrawn!.includes(mod.slug), mod.slug)
  }
  for (const version of ['26.2', '26.4.1', '1.21.11', '1.8.9']) {
    assert.deepEqual(packFor(pvp, version).bundled?.map((mod) => mod.name), ['PisanClient'], version)
  }
})

/** Modrinth lists these builds as fitting; starting the game with them says otherwise. */
test('a build that breaks one version is left out of it', () => {
  const pvp = PACKS.find((pack) => pack.id === 'pisan-optimized')!
  // Its zoom multiplies with PisanClient's, so it is in no version's list.
  assert.ok(![pvp, ...pvp.editions!].some((list) => list.mods.some((mod) => mod.slug === 'pvptweak')))

  const curated = readFileSync('src/main/content/curated.ts', 'utf8')
  assert.match(curated, /mod\.brokenOn\?\.includes\(gameVersion\)/)
})
