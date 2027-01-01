import { PACKS, packFits, packFor, packOffers, type BundledMod, type CuratedPack } from './curatedPack.ts'
import type { InstalledContent, LoaderId, PackChange, PackUpdate, ProfilePack } from './types'

/**
 * What it takes to bring a profile made from one of the launcher's packs up to
 * the pack as it is today: mods the list gained, newer builds of the ones it
 * has, and mods the list dropped. Kept apart from the disk and the network so
 * the rules can be tested on their own.
 */

/** A mod the pack has for the profile's version, resolved to its newest build. */
export type PackBuild = PackChange & { versionId: string }

/**
 * The marks the pack's profiles carried before profiles remembered their pack.
 * There were two packs then, each with its own picture.
 */
const FORMER_ICONS = ['🚀', '⚔️']
const FORMER_NAME = /pisan/i
/** Enough shared mods that nobody ends up here by picking a few good ones in the store. */
const FORMER_MODS = 12

interface Candidate {
  name: string
  gameVersion: string
  loader: LoaderId
  icon?: string
  content: Pick<InstalledContent, 'name'>[]
}

/** The pack a profile from an older launcher was made with, or undefined when it is the player's own. */
export function formerPack(profile: Candidate): CuratedPack | undefined {
  if (!FORMER_ICONS.includes(profile.icon ?? '') && !FORMER_NAME.test(profile.name)) return undefined
  const names = new Set(profile.content.map((entry) => entry.name))
  return PACKS.find(
    (pack) =>
      packFits(pack, profile) &&
      packOffers(pack, profile.gameVersion) &&
      packFor(pack, profile.gameVersion).mods.filter((mod) => names.has(mod.name)).length >= FORMER_MODS
  )
}

/**
 * Compares a profile with the pack.
 *
 * `given` is what the pack has put into this profile so far. It is what tells
 * a mod the list gained from one the player deleted, and a mod the list dropped
 * from one the player added: the first of each pair is the pack's business, the
 * second never is.
 */
export function planPackUpdate(input: {
  content: InstalledContent[]
  given: string[]
  /** Newest builds, in install order. */
  builds: PackBuild[]
  /** Everything the pack still names for this version, whether or not it has a build. */
  named: string[]
}): PackUpdate {
  const given = new Set(input.given)
  const named = new Set(input.named)
  const installed = new Map(input.content.filter((entry) => entry.projectId).map((entry) => [entry.projectId!, entry]))

  const added: PackChange[] = []
  const updated: PackChange[] = []
  for (const { projectId, name, versionId } of input.builds) {
    const entry = installed.get(projectId)
    if (!entry) {
      if (!given.has(projectId)) added.push({ projectId, name, versionId })
    } else if (entry.versionId && entry.versionId !== versionId && !entry.pinned) {
      updated.push({ projectId, name: entry.name, versionId })
    }
  }

  const removed = [...installed.values()]
    .filter((entry) => given.has(entry.projectId!) && !named.has(entry.projectId!) && !entry.pinned)
    .map((entry) => ({ projectId: entry.projectId!, name: entry.name }))

  return { added, updated, removed }
}

/** Whether a profile has, and keeps, a mod the game does not start with next to this one of ours. */
export function clashes(mod: BundledMod, content: InstalledContent[], removed: PackChange[] = []): boolean {
  const gone = new Set(removed.map((change) => change.projectId))
  return content.some(
    (entry) =>
      entry.kind === 'mod' &&
      entry.enabled &&
      Boolean(mod.clashes && entry.fileName.toLowerCase().startsWith(mod.clashes)) &&
      !gone.has(entry.projectId ?? '')
  )
}

/**
 * What is still open of the update that was found. The player may have updated
 * or removed some of the mods by hand since, and those are no longer news.
 */
export function pendingPackUpdate(profile: {
  pack?: ProfilePack
  preparing?: boolean
  content: InstalledContent[]
}): PackUpdate | undefined {
  const update = profile.pack?.update
  if (!update || profile.preparing) return undefined
  const installed = new Map(profile.content.filter((entry) => entry.projectId).map((entry) => [entry.projectId!, entry]))

  const pending: PackUpdate = {
    added: update.added.filter((change) => !installed.has(change.projectId)),
    updated: update.updated.filter((change) => {
      const entry = installed.get(change.projectId)
      return entry && !entry.pinned && entry.versionId !== change.versionId
    }),
    removed: update.removed.filter((change) => installed.has(change.projectId))
  }
  return pending.added.length + pending.updated.length + pending.removed.length > 0 ? pending : undefined
}

/**
 * Keeps a texture pack switched on when an update gives its file another name.
 *
 * The game remembers the chosen packs by file name, so without this an update
 * quietly turns off the texture pack the player plays with. Older versions write
 * the bare name, newer ones put `file/` in front of it.
 */
export function renameInResourcePacks(options: string, from: string, to: string): string {
  if (from === to) return options
  const quoted = (name: string): string => JSON.stringify(name)
  return options
    .split('\n')
    .map((line) =>
      /^(resourcePacks|incompatibleResourcePacks):/.test(line)
        ? line.replaceAll(quoted(`file/${from}`), () => quoted(`file/${to}`)).replaceAll(quoted(from), () => quoted(to))
        : line
    )
    .join('\n')
}
