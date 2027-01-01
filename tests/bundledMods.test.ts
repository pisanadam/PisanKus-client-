import assert from 'node:assert/strict'
import { mkdtemp, readFile, readdir, rm, writeFile } from 'node:fs/promises'
import { readFileSync, readdirSync } from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import test from 'node:test'
import { findBundled, placeBundled, renewBundled, retireReplaced } from '../src/main/content/bundledFiles.ts'
import { bundledMods, PACKS, packFor } from '../src/shared/curatedPack.ts'

const ID = 'pisankus-glass'

async function folders(run: (shipped: string, mods: string) => Promise<void>): Promise<void> {
  const shipped = await mkdtemp(path.join(os.tmpdir(), 'pisankus-shipped-'))
  const mods = await mkdtemp(path.join(os.tmpdir(), 'pisankus-mods-'))
  try {
    await writeFile(path.join(shipped, `${ID}-1.1.0+mc26.2.jar`), 'new 26.2')
    await writeFile(path.join(shipped, `${ID}-1.1.0+mc26.3.jar`), 'new 26.3')
    await writeFile(path.join(mods, 'sodium-fabric-0.9.4+mc26.3.jar'), 'sodium')
    await run(shipped, mods)
  } finally {
    await rm(shipped, { recursive: true, force: true })
    await rm(mods, { recursive: true, force: true })
  }
}

test('a shipped jar is picked by the exact Minecraft version', () =>
  folders(async (shipped) => {
    assert.equal(await findBundled(shipped, ID, '26.3'), `${ID}-1.1.0+mc26.3.jar`)
    // `26.1` is not `26.1.2`, and a version without a build gets nothing rather than a neighbour's.
    assert.equal(await findBundled(shipped, ID, '26'), undefined)
    assert.equal(await findBundled(shipped, ID, '26.4'), undefined)
    assert.equal(await findBundled(path.join(shipped, 'missing'), ID, '26.3'), undefined)
  }))

/** Two builds of one mod is a game that does not start. */
test('a newer shipped jar replaces the copy in the profile, and only that', () =>
  folders(async (shipped, mods) => {
    await writeFile(path.join(mods, `${ID}-1.0.0+mc26.3.jar`), 'old')
    const renewed = await renewBundled(shipped, mods, [ID], '26.3')
    assert.deepEqual(renewed, [{ id: ID, from: `${ID}-1.0.0+mc26.3.jar`, to: `${ID}-1.1.0+mc26.3.jar` }])
    assert.deepEqual((await readdir(mods)).sort(), [`${ID}-1.1.0+mc26.3.jar`, 'sodium-fabric-0.9.4+mc26.3.jar'])
    // The second launch has nothing left to do.
    assert.deepEqual(await renewBundled(shipped, mods, [ID], '26.3'), [])
  }))

test('a jar rebuilt under the same name is renewed too', () =>
  folders(async (shipped, mods) => {
    await writeFile(path.join(mods, `${ID}-1.1.0+mc26.3.jar`), 'first try')
    assert.equal((await renewBundled(shipped, mods, [ID], '26.3')).length, 1)
    assert.equal(await readFile(path.join(mods, `${ID}-1.1.0+mc26.3.jar`), 'utf8'), 'new 26.3')
  }))

test('a mod the player removed or switched off stays that way', () =>
  folders(async (shipped, mods) => {
    assert.deepEqual(await renewBundled(shipped, mods, [ID], '26.3'), [])
    assert.deepEqual(await readdir(mods), ['sodium-fabric-0.9.4+mc26.3.jar'])

    await writeFile(path.join(mods, `${ID}-1.0.0+mc26.3.jar.disabled`), 'old')
    await renewBundled(shipped, mods, [ID], '26.3')
    assert.deepEqual((await readdir(mods)).sort(), [
      `${ID}-1.1.0+mc26.3.jar.disabled`,
      'sodium-fabric-0.9.4+mc26.3.jar'
    ])
  }))

test('the mod ours took the place of is switched off once', () =>
  folders(async (shipped, mods) => {
    const replaces = bundledMods().find((mod) => mod.id === ID)!.replaces!
    const old = 'AxolotlClient-3.2.3+26.3.jar'
    await writeFile(path.join(shipped, `${ID}-1.2.0+mc26.3.jar`), 'without it')
    await rm(path.join(shipped, `${ID}-1.1.0+mc26.3.jar`))
    await writeFile(path.join(mods, `${ID}-1.1.0+mc26.3.jar`), 'with it')
    await writeFile(path.join(mods, old), 'the other')

    const [renewed] = await renewBundled(shipped, mods, [ID], '26.3')
    assert.deepEqual(await retireReplaced(mods, renewed, replaces), [old])
    const names = await readdir(mods)
    assert.ok(names.includes(`${old}.disabled`) && !names.includes(old))

    // Switched on again by the player, it stays on with the next build of ours.
    await writeFile(path.join(mods, old), 'the other')
    assert.deepEqual(await retireReplaced(mods, { ...renewed, from: `${ID}-1.2.0+mc26.3.jar` }, replaces), [])
    // Without our menu switched on it is the only one that does these things.
    assert.deepEqual(await retireReplaced(mods, { ...renewed, to: `${renewed.to}.disabled` }, replaces), [])
    assert.ok((await readdir(mods)).includes(old))
  }))

test('without a build for the version the copy is left alone', () =>
  folders(async (shipped, mods) => {
    await placeBundled(shipped, mods, ID, `${ID}-1.1.0+mc26.2.jar`)
    assert.deepEqual(await renewBundled(shipped, mods, [ID], '26.4'), [])
    assert.ok((await readdir(mods)).includes(`${ID}-1.1.0+mc26.2.jar`))
  }))

/** A pack that names a mod nobody packaged would skip it on every install, quietly. */
test('the launcher carries the mods its packs name, one version of each', () => {
  const jars = readdirSync('resources/mods')
  const version = /^mod_version\s*=\s*(\S+)/m.exec(readFileSync('glass-mod/gradle.properties', 'utf8'))?.[1]
  for (const pack of PACKS) {
    for (const mod of pack.bundled ?? []) {
      for (const game of [...pack.recommended.map((entry) => entry.version), ...(pack.also ?? [])]) {
        assert.ok(packFor(pack, game).bundled?.includes(mod))
        assert.ok(jars.includes(`${mod.id}-${version}+mc${game}.jar`), `${mod.id} ${game} için derlenmemiş`)
      }
      const games = jars.filter((jar) => jar.startsWith(`${mod.id}-`)).map((jar) => jar.split('+mc')[1])
      assert.equal(new Set(games).size, games.length)
    }
  }
  // PisanFPS comes as a finished jar, one for every version whose list has it.
  const withFps = bundledMods().find((mod) => mod.id === 'pisanfps')!
  for (const pack of PACKS) {
    for (const list of pack.editions ?? []) {
      if (!list.bundled?.includes(withFps)) continue
      for (const game of list.versions) assert.ok(jars.some((jar) => jar.startsWith('pisanfps-') && jar.endsWith(`+mc${game}.jar`)), game)
    }
  }
  assert.match(readFileSync('electron-builder.yml', 'utf8'), /from: resources\/mods\r?\n\s+to: mods/)
})

/** The Android launcher keeps its own copy of the list, in Java. */
test('the pack on Android installs what the desktop one does', () => {
  const java = readFileSync(
    path.join(import.meta.dirname, '../android/app_pojavlauncher/src/main/java/net/kdt/pojavlaunch/PisanKusPacks.java'),
    'utf8'
  )
  const pvp = PACKS.find((pack) => pack.id === 'pisan-optimized')!
  const slugsIn = (body: string): string[] =>
    [...body.matchAll(/(?:mod|essential|new Mod)\("([^"]+)"/g)].map((match) => match[1])

  const body = java.slice(java.indexOf('Pack PISAN_OPTIMIZED'), java.indexOf('Pack[] ALL'))
  const phone = slugsIn(body)
  // Podium takes away Sodium's refusal to start on a phone.
  assert.deepEqual(phone.filter((slug) => slug !== 'podium'), pvp.mods.map((mod) => mod.slug))
  assert.ok(phone.includes('podium'))

  for (const mod of pvp.mods.filter((entry) => entry.brokenOn)) {
    assert.ok(body.includes(`new Mod("${mod.slug}", "${mod.name}", false, "${mod.brokenOn!.join('", "')}")`), mod.slug)
  }
  assert.ok(body.includes(`new String[]{"${pvp.also!.join('", "')}"}`), 'eski sürümler farklı')

  // A phone has no PisanFPS and keeps the usual list on 26.3.
  for (const { versions, mods } of pvp.editions!.filter((edition) => edition.loader === 'forge')) {
    const name = `FORGE_${versions[0].replaceAll('.', '_')}`
    const start = java.indexOf(`Mod[] ${name}`)
    assert.ok(start > 0, name)
    const list = java.slice(start, java.indexOf('};', start))
    assert.deepEqual(slugsIn(list), mods.map((mod) => mod.slug))
    for (const mod of mods) assert.equal(list.includes(`essential("${mod.slug}"`), Boolean(mod.essential), mod.slug)
    assert.ok(body.includes(`new Edition("${versions[0]}", "forge", ${name})`))
  }
})
