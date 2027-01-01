import fsp from 'node:fs/promises'
import path from 'node:path'
import { app } from 'electron'
import { loaderApplies, type InstalledContent, type PackUpdate, type Profile } from '../../shared/types'
import { packById, packFor, type BundledMod, type CuratedPack } from '../../shared/curatedPack'
import { clashes, formerPack, planPackUpdate, renameInResourcePacks, type PackBuild } from '../../shared/packUpdate'
import { listLoaderVersions } from '../minecraft/loaders'
import { store } from '../store'
import { hasBundled, installBundled } from './bundled'
import { resolvePack, type ResolvedMod } from './curated'
import { installContent, removeContent, replaceContent, type ProgressReporter } from './install'
import * as modrinth from './modrinth'

/**
 * Updates for the profiles made with the launcher's own packs.
 *
 * A pack moves in two ways: a new launcher carries a changed list, and the mods
 * on it publish new builds. A profile used to stay as it was on the day it was
 * made, and the only way to the current pack was a second profile.
 */

/** Mods publish all day long; asking more often than this only costs requests. */
const CHECK_EVERY = 6 * 60 * 60 * 1000

const bundledId = (mod: BundledMod): string => `bundled:${mod.id}`

const hasBundledFile = (content: InstalledContent[], mod: BundledMod): boolean =>
  content.some((entry) => entry.kind === 'mod' && entry.fileName.startsWith(`${mod.id}-`))

function packOf(profile: Profile): CuratedPack | undefined {
  return profile.pack ? packById(profile.pack.id) : formerPack(profile)
}

interface Found {
  pack: CuratedPack
  given: string[]
  update: PackUpdate
  ready: ResolvedMod[]
}

async function compare(profile: Profile): Promise<Found | undefined> {
  const listed = packOf(profile)
  if (!listed) return undefined
  const pack = packFor(listed, profile.gameVersion)
  const { ready, projects } = await resolvePack(pack, profile.gameVersion)
  const content = profile.content
  const present = new Set(content.map((entry) => entry.projectId))

  const inList = [...projects.values()].map((project) => project.id)
  let given = profile.pack?.given
  if (!given) {
    // Made before packs were remembered. What it has of the list counts as
    // given, and so do the mods older lists had and this one gave up.
    const withdrawn = pack.withdrawn?.length ? await modrinth.getProjects(pack.withdrawn) : []
    given = [...inList, ...withdrawn.map((project) => project.id)].filter((id) => present.has(id))
  }

  // A mod missing from Modrinth's answer has no id to compare by, and taking it
  // for one the list dropped would delete it. Nothing is removed on such a day.
  const whole = pack.mods.every((mod) => projects.has(mod.slug))
  const named = whole
    ? pack.mods
        .filter((mod) => !mod.brokenOn?.includes(profile.gameVersion))
        .map((mod) => projects.get(mod.slug)!.id)
    : given

  // Libraries the list does not name came along with the mods. A new build of a
  // mod can need a new build of its library, so those move first.
  const libraries: PackBuild[] = []
  const wanted = new Set(ready.flatMap((entry) => entry.requires))
  for (const entry of content) {
    if (!entry.projectId || !wanted.has(entry.projectId) || inList.includes(entry.projectId)) continue
    const version = await modrinth.bestVersion(
      entry.projectId,
      profile.gameVersion,
      loaderApplies(entry.kind) ? pack.modrinthLoaders[0] : undefined
    )
    if (version) libraries.push({ projectId: entry.projectId, name: entry.name, versionId: version.id })
  }

  const update = planPackUpdate({
    content,
    given,
    named: [...named, ...libraries.map((library) => library.projectId), ...(await stillNeeded(content, given, named))],
    builds: [
      ...libraries,
      ...ready.map((entry) => ({ projectId: entry.projectId, name: entry.mod.name, versionId: entry.versionId }))
    ]
  })

  // Newer builds of these arrive on every launch by themselves; only a profile
  // that never had one is missing something.
  for (const mod of pack.bundled ?? []) {
    if (hasBundledFile(content, mod) || given.includes(bundledId(mod)) || clashes(mod, content, update.removed)) continue
    if (await hasBundled(mod, profile.gameVersion)) update.added.push({ projectId: bundledId(mod), name: mod.name })
  }
  return { pack, given, update, ready }
}

/**
 * Mods the list dropped that one the player added cannot run without: Iris
 * needs Sodium, whoever put Sodium there.
 */
async function stillNeeded(content: InstalledContent[], given: string[], named: string[]): Promise<string[]> {
  const dropped = given.filter((id) => !named.includes(id) && content.some((entry) => entry.projectId === id))
  if (dropped.length === 0) return []
  const own = content.filter((entry) => entry.kind === 'mod' && entry.versionId && !given.includes(entry.projectId ?? ''))
  const needed = new Set<string>()
  for (const entry of own) {
    const version = await modrinth.getVersion(entry.versionId!).catch(() => undefined)
    // Nobody can tell what this one needs, so nothing is taken away from it.
    if (!version) return dropped
    for (const dependency of version.dependencies) {
      if (dependency.required && dependency.projectId) needed.add(dependency.projectId)
    }
  }
  return dropped.filter((id) => needed.has(id))
}

const isEmpty = (update: PackUpdate): boolean =>
  update.added.length + update.updated.length + update.removed.length === 0

/** Looks for an update of the pack one profile was made with. False when the profile has no pack. */
export async function checkPack(profileId: string): Promise<boolean> {
  const profile = store.profile(profileId)
  if (!profile || profile.preparing) return false
  const found = await compare(profile)
  // It may have been deleted while Modrinth was answering.
  const now = store.profile(profileId)
  if (!found || !now) return false

  store.updateProfile(profileId, {
    pack: {
      id: found.pack.id,
      given: found.given,
      update: isEmpty(found.update) ? undefined : found.update,
      checkedAt: Date.now(),
      checkedBy: app.getVersion()
    }
  })
  return true
}

/** Checks every pack profile that is due, one after another: each asks Modrinth about some forty mods. */
export async function checkAllPacks(onChecked: () => void): Promise<void> {
  for (const { id } of [...store.profiles]) {
    const profile = store.profile(id)
    if (!profile || !packOf(profile)) continue
    const { checkedAt = 0, checkedBy } = profile.pack ?? {}
    if (checkedBy === app.getVersion() && Date.now() - checkedAt < CHECK_EVERY) continue
    try {
      if (await checkPack(id)) onChecked()
    } catch {
      // Offline, or Modrinth is having a day. What was found before stays, and
      // the next round asks again.
    }
  }
}

/** Remembers that a pack was put into a profile, and what came with it. */
export function rememberPack(profileId: string, pack: CuratedPack, given: string[], bundled: BundledMod[]): void {
  const before = store.profile(profileId)?.pack
  store.updateProfile(profileId, {
    pack: {
      id: pack.id,
      given: [...new Set([...(before?.id === pack.id ? (before.given ?? []) : []), ...given, ...bundled.map(bundledId)])],
      checkedAt: Date.now(),
      checkedBy: app.getVersion()
    }
  })
}

/**
 * Brings a profile up to the current pack.
 *
 * All of it or nothing: Sodium at its new build and an add-on of it at the old
 * one is a game that does not start. The caller runs this under the rollback
 * transaction, so the first failure puts the profile back as it was.
 */
export async function updatePack(profileId: string, onProgress: ProgressReporter): Promise<PackUpdate> {
  const profile = store.profile(profileId)
  if (!profile) throw new Error('Profil bulunamadı.')
  const taskId = `pack-${profileId}`

  // Asked anew rather than taken from the last check, which can be hours old.
  onProgress({ id: taskId, label: 'Mod paketi güncelleniyor', progress: -1, state: 'running' })
  try {
    const found = await compare(profile)
    if (!found) throw new Error('Bu profil PisanKus paketiyle kurulmamış.')
    const { pack, update, ready } = found

    // New builds can ask for a newer loader than the one the profile was made
    // with, and the game then refuses to start naming the loader.
    if (profile.loader === pack.loader && profile.loaderVersion) {
      const newest = (await listLoaderVersions(pack.loader, profile.gameVersion))[0]?.version
      if (newest && newest !== profile.loaderVersion) store.updateProfile(profileId, { loaderVersion: newest })
    }

    const total = update.added.length + update.updated.length
    let done = 0
    const step = (name: string): void =>
      onProgress({
        id: taskId,
        label: 'Mod paketi güncelleniyor',
        progress: total ? done++ / total : -1,
        detail: name,
        state: 'running'
      })

    // First out with the old: a dropped mod may be the very one a new one clashes with.
    for (const change of update.removed) {
      const entry = store.profile(profileId)?.content.find((item) => item.projectId === change.projectId)
      if (entry) await removeContent(profileId, entry.id)
    }

    for (const change of update.updated) {
      step(change.name)
      const entry = store.profile(profileId)?.content.find((item) => item.projectId === change.projectId)
      if (!entry) continue
      const after = await replaceContent(profileId, entry, change.versionId!, () => undefined)
      if (entry.kind === 'resourcepack' && after) await followRename(profile, entry.fileName, after.fileName)
    }

    for (const change of update.added) {
      step(change.name)
      const bundled = pack.bundled?.find((mod) => bundledId(mod) === change.projectId)
      if (bundled) {
        await installBundled(profileId, bundled)
        continue
      }
      // A dependency of an earlier one, already in.
      if (store.profile(profileId)?.content.some((item) => item.projectId === change.projectId)) continue
      const kind = ready.find((entry) => entry.projectId === change.projectId)?.kind ?? 'mod'
      await installContent(
        { profileId, projectId: change.projectId, versionId: change.versionId, kind, name: change.name, withDependencies: true },
        () => undefined
      )
    }

    const dropped = new Set(update.removed.map((change) => change.projectId))
    store.updateProfile(profileId, {
      pack: {
        id: pack.id,
        given: [...new Set([...found.given, ...update.added.map((change) => change.projectId)])].filter((id) => !dropped.has(id)),
        checkedAt: Date.now(),
        checkedBy: app.getVersion()
      }
    })
    onProgress({ id: taskId, label: 'Mod paketi güncellendi', progress: 1, state: 'done' })
    return update
  } catch (error) {
    const message = error instanceof Error ? error.message : String(error)
    onProgress({ id: taskId, label: 'Mod paketi güncellenemedi', progress: 0, state: 'error', error: message })
    throw error
  }
}

/** The texture pack that was switched on stays on under its new file name. */
async function followRename(profile: Profile, from: string, to: string): Promise<void> {
  const file = path.join(profile.directory, 'options.txt')
  const text = await fsp.readFile(file, 'utf8').catch(() => undefined)
  if (text === undefined) return
  const next = renameInResourcePacks(text, from, to)
  if (next !== text) await fsp.writeFile(file, next)
}
