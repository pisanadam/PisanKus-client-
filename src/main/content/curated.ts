import { loaderApplies, type ContentKind, type ProjectVersion } from '../../shared/types'
import { compareVersions, packById, packFor, packOffers, type BundledMod, type CuratedPack, type PackMod } from '../../shared/curatedPack'
import { store } from '../store'
import { installContent, type ProgressReporter } from './install'
import { installBundled } from './bundled'
import { rememberPack } from './packUpdates'
import { clashes } from '../../shared/packUpdate'
import * as modrinth from './modrinth'

export interface PackReport {
  installed: { name: string; role: string }[]
  /** Entries with no build for this Minecraft version, and why. */
  skipped: { name: string; reason: string }[]
}

/** One entry, resolved to the exact build that fits this profile. */
export interface ResolvedMod {
  mod: PackMod
  projectId: string
  versionId: string
  /** What Modrinth says it is, which decides the folder it lands in. */
  kind: ContentKind
  /** Project ids this build cannot run without. */
  requires: string[]
}

function requirePack(packId: string): CuratedPack {
  const pack = packById(packId)
  if (!pack) throw new Error(`Paket bulunamadı: ${packId}`)
  return pack
}

/**
 * The newest build of one project for this version, trying each of the pack's
 * loader facets in turn.
 *
 * A mod may be published under `legacy-fabric`, under plain `fabric`, or both;
 * insisting on one of them would drop half a 1.8.9 pack over a tagging detail.
 */
async function resolveOne(
  pack: CuratedPack,
  projectId: string,
  gameVersion: string,
  kind: ContentKind
): Promise<ProjectVersion | undefined> {
  // A resource pack lists `minecraft` as its loader and a shader lists `iris`,
  // so narrowing those by the pack's mod loader matches nothing at all.
  if (!loaderApplies(kind)) {
    return modrinth.bestVersion(projectId, gameVersion).catch(() => undefined)
  }
  for (const loader of pack.modrinthLoaders) {
    const version = await modrinth.bestVersion(projectId, gameVersion, loader).catch(() => undefined)
    if (version) return version
  }
  return undefined
}

/**
 * Resolves a pack against Modrinth for one Minecraft version.
 *
 * Slugs are turned into project ids in a single bulk request, then each project
 * is asked for its newest build. A mod with nothing for this version is
 * reported rather than guessed at — installing a build for the wrong version
 * would produce a profile that crashes on launch.
 */
export async function resolvePack(
  pack: CuratedPack,
  gameVersion: string
): Promise<{
  ready: ResolvedMod[]
  missing: PackReport['skipped']
  /** What Modrinth knows of the list, by slug. */
  projects: Map<string, { id: string }>
}> {
  const projects = await modrinth.getProjects(pack.mods.map((mod) => mod.slug))
  const bySlug = new Map(projects.map((project) => [project.slug, project]))

  const ready: ResolvedMod[] = []
  const missing: PackReport['skipped'] = []

  // Sequential on purpose: Modrinth rate-limits, and a pack install that trips
  // the limit halfway through is worse than one that takes a few seconds longer.
  for (const mod of pack.mods) {
    if (mod.brokenOn?.includes(gameVersion)) {
      missing.push({ name: mod.name, reason: 'Bu sürümde oyunu bozuyor' })
      continue
    }
    const project = bySlug.get(mod.slug)
    if (!project) {
      missing.push({ name: mod.name, reason: 'Modrinth’te bulunamadı' })
      continue
    }
    const projectId = project.id

    const version = await resolveOne(pack, projectId, gameVersion, project.kind)
    if (!version) {
      // A fixed sentence rather than one built around the version: the report's
      // own header already names it, and a sentence assembled here could not be
      // translated in the window that shows it.
      missing.push({ name: mod.name, reason: 'Bu sürüme yayınlanmamış' })
      continue
    }
    ready.push({
      mod,
      projectId,
      versionId: version.id,
      kind: project.kind,
      requires: version.dependencies.flatMap((entry) => (entry.required && entry.projectId ? [entry.projectId] : []))
    })
  }

  const blocked = missing.find((entry) =>
    pack.mods.some((mod) => mod.essential && mod.name === entry.name)
  )
  if (blocked) {
    throw new Error(
      `${pack.name} bu sürüme kurulamıyor: ${blocked.name} ${gameVersion} için yayınlanmamış. ` +
        'Başka bir Minecraft sürümü seçin.'
    )
  }

  return { ready, missing, projects: bySlug }
}

/** Which Minecraft versions a pack can be installed on, newest first. */
export async function packVersions(packId: string): Promise<string[]> {
  const pack = requirePack(packId)
  const lists = [pack.mods, ...(pack.editions ?? []).map((edition) => edition.mods)]
  const slugs = new Set(lists.flat().filter((mod) => mod.essential).map((mod) => mod.slug))
  const projects = await modrinth.getProjects([...slugs])
  const supported = new Map(projects.map((project) => [project.slug, new Set(project.gameVersions)]))

  // Only the versions every essential mod of that version's list supports — the
  // rest of the pack is allowed to be missing, these are not.
  const complete = (version: string): boolean => {
    const essentials = packFor(pack, version).mods.filter((mod) => mod.essential)
    return essentials.length > 0 && essentials.every((mod) => supported.get(mod.slug)?.has(version))
  }

  return [...new Set(projects.flatMap((project) => project.gameVersions))]
    .filter((version) => /^\d+\.\d+(\.\d+)?$/.test(version) && packOffers(pack, version) && complete(version))
    .sort(compareVersions)
    .reverse()
}

/**
 * Fills an already-created profile with a pack.
 *
 * The profile is made by the caller so a failure here can delete it whole —
 * a half-populated profile looks installed and is not.
 */
export async function installPackInto(
  packId: string,
  profileId: string,
  onProgress: ProgressReporter
): Promise<PackReport> {
  return installPack(requirePack(packId), profileId, onProgress)
}

async function installPack(
  chosen: CuratedPack,
  profileId: string,
  onProgress: ProgressReporter
): Promise<PackReport> {
  const profile = store.profile(profileId)
  if (!profile) throw new Error('Profil bulunamadı.')
  const pack = packFor(chosen, profile.gameVersion)

  const taskId = `pack-${profileId}`
  onProgress({ id: taskId, label: `${pack.name} hazırlanıyor`, progress: -1, state: 'running' })

  const { ready, missing } = await resolvePack(pack, profile.gameVersion)
  const installed: PackReport['installed'] = []
  const given: string[] = []
  const bundled: BundledMod[] = []

  for (const [index, entry] of ready.entries()) {
    onProgress({
      id: taskId,
      label: `${pack.name} kuruluyor`,
      progress: index / ready.length,
      detail: `${entry.mod.name} — ${entry.mod.role}`,
      state: 'running'
    })

    try {
      await installContent(
        {
          profileId,
          projectId: entry.projectId,
          versionId: entry.versionId,
          // Whatever Modrinth says it is. Installing everything as a mod put
          // this pack's four texture packs into `mods/`, where Forge tried to
          // load a resource pack as a module and the game refused to start.
          kind: entry.kind,
          name: entry.mod.name,
          // The libraries the pack knows about are listed and installed first,
          // so this normally finds them already there. It stays on for the ones
          // nobody anticipated — a missing library is a profile that will not
          // start, which is far worse than an extra jar.
          withDependencies: true
        },
        // The per-mod progress would fight the pack's own bar for the same tray
        // slot, so only failures are worth surfacing from inside.
        () => undefined
      )
      installed.push({ name: entry.mod.name, role: entry.mod.role })
      given.push(entry.projectId)
    } catch (error) {
      missing.push({ name: entry.mod.name, reason: error instanceof Error ? error.message : 'kurulamadı' })
    }
  }

  for (const mod of pack.bundled ?? []) {
    // A profile the player had before can have one.
    if (clashes(mod, store.profile(profileId)?.content ?? [])) {
      missing.push({ name: mod.name, reason: 'Profildeki Sodium ile birlikte çalışmaz' })
      continue
    }
    try {
      if (await installBundled(profileId, mod)) {
        installed.push({ name: mod.name, role: mod.role })
        bundled.push(mod)
      } else missing.push({ name: mod.name, reason: 'Bu sürüme yayınlanmamış' })
    } catch (error) {
      missing.push({ name: mod.name, reason: error instanceof Error ? error.message : 'kurulamadı' })
    }
  }

  rememberPack(profileId, pack, given, bundled)

  onProgress({
    id: taskId,
    label: `${pack.name} kuruldu`,
    progress: 1,
    detail: `${installed.length} mod`,
    state: 'done'
  })

  return { installed, skipped: missing }
}
