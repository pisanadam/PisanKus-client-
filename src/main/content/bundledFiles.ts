import fsp from 'node:fs/promises'
import path from 'node:path'
import { compareVersions } from '../../shared/curatedPack.ts'
import { fileSha1 } from '../minecraft/downloader.ts'

/**
 * The jars the launcher ships itself, as files.
 *
 * Apart from the store and Electron so the copying can be tested on its own.
 * A jar is named `<id>-<version>+mc<minecraft>.jar`, one per Minecraft version.
 */

/** The shipped jar for one Minecraft version, or undefined when there is none. */
export async function findBundled(from: string, id: string, gameVersion: string): Promise<string | undefined> {
  const names = await fsp.readdir(from).catch(() => [] as string[])
  return names.find((name) => name.startsWith(`${id}-`) && name.endsWith(`+mc${gameVersion}.jar`))
}

/** Every copy of a shipped jar in a mods folder, switched off or not. */
export async function copiesOf(mods: string, id: string): Promise<string[]> {
  const names = await fsp.readdir(mods).catch(() => [] as string[])
  return names.filter((name) => name.startsWith(`${id}-`) && /\+mc[\d.]+\.jar(\.disabled)?$/.test(name))
}

/**
 * Puts the shipped jar into a mods folder and takes older copies out.
 *
 * Two builds of the same mod is a game that does not start, so the old ones go
 * — but only once the new one is in place.
 */
export async function placeBundled(from: string, mods: string, id: string, name: string, enabled = true): Promise<string> {
  const target = enabled ? name : `${name}.disabled`
  await fsp.mkdir(mods, { recursive: true })
  await fsp.copyFile(path.join(from, name), path.join(mods, target))
  for (const old of await copiesOf(mods, id)) {
    if (old !== target) await fsp.rm(path.join(mods, old), { force: true })
  }
  return target
}

export interface Renewed {
  id: string
  from: string
  to: string
}

/**
 * Brings the copies already in a mods folder up to the ones shipped now.
 *
 * Nothing on Modrinth would ever offer an update for these, so an update of the
 * launcher is how they get one. A jar the player removed stays removed, and one
 * they switched off is renewed but stays off.
 */
export async function renewBundled(from: string, mods: string, ids: string[], gameVersion: string): Promise<Renewed[]> {
  const renewed: Renewed[] = []
  for (const id of ids) {
    const present = await copiesOf(mods, id)
    if (present.length === 0) continue
    const name = await findBundled(from, id, gameVersion)
    if (!name) continue

    const current = present.find((entry) => !entry.endsWith('.disabled')) ?? present[0]
    const same =
      present.length === 1 &&
      current.replace(/\.disabled$/, '') === name &&
      (await fileSha1(path.join(mods, current))) === (await fileSha1(path.join(from, name)))
    if (same) continue

    const to = await placeBundled(from, mods, id, name, !current.endsWith('.disabled'))
    renewed.push({ id, from: current, to })
  }
  return renewed
}

/**
 * Switches off the mod a shipped jar has taken the place of, in a profile whose
 * copy is from before it did. Returns the files, without the suffix.
 *
 * Only that once, and off rather than away: a player who switches it on again
 * has decided that for themselves.
 */
export async function retireReplaced(mods: string, renewed: Renewed, replaces: { files: string; since: string }): Promise<string[]> {
  const before = renewed.from.slice(renewed.id.length + 1).split('+')[0]
  if (renewed.to.endsWith('.disabled') || compareVersions(before, replaces.since) >= 0) return []
  const names = await fsp.readdir(mods).catch(() => [] as string[])
  const old = names.filter((name) => name.toLowerCase().startsWith(replaces.files) && name.endsWith('.jar'))
  for (const name of old) await fsp.rename(path.join(mods, name), path.join(mods, `${name}.disabled`))
  return old
}
