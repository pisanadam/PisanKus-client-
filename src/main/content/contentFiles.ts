import type { ContentKind, InstalledContent } from '../../shared/types'

/** Disabled files keep a `.disabled` suffix, matching the convention every loader understands. */
const SUFFIX = '.disabled'

/**
 * An entry records its file without the suffix, whether the file is switched
 * off or not; `enabled` says which of the two is on disk. Older launchers wrote
 * the suffix into the entry when they found a disabled file, and those entries
 * could never be switched on again: the launcher looked for `.disabled.disabled`.
 */
export function plainName(fileName: string): string {
  return fileName.replace(/(\.disabled)+$/i, '')
}

export function disabledName(fileName: string): string {
  return plainName(fileName) + SUFFIX
}

/** The name the entry's file has on disk right now. */
export function diskName(entry: Pick<InstalledContent, 'fileName' | 'enabled'>): string {
  return entry.enabled ? plainName(entry.fileName) : disabledName(entry.fileName)
}

export interface FoundFile {
  kind: ContentKind
  /** As it is on disk, suffix included. */
  diskName: string
  fileName: string
  enabled: boolean
}

/** The mods and packs in a folder listing, each once: if both forms are there, the game loads the enabled one. */
export function contentFiles(kind: ContentKind, names: string[]): FoundFile[] {
  const found = new Map<string, FoundFile>()
  for (const name of names) {
    if (!/\.(jar|zip)(\.disabled)?$/i.test(name)) continue
    const enabled = !name.toLowerCase().endsWith(SUFFIX)
    const fileName = plainName(name)
    if (!enabled && found.has(fileName)) continue
    found.set(fileName, { kind, diskName: name, fileName, enabled })
  }
  return [...found.values()]
}

/**
 * Brings recorded entries in line with the files that are there: names lose
 * their suffix, `enabled` follows the disk, entries without a file go. Returns
 * the files no entry stands for as well.
 */
export function matchFiles(
  content: InstalledContent[],
  files: FoundFile[]
): { content: InstalledContent[]; unknown: FoundFile[]; changed: boolean } {
  const key = (kind: ContentKind, fileName: string): string => `${kind}/${fileName}`
  const byName = new Map(files.map((file) => [key(file.kind, file.fileName), file]))
  const taken = new Set<FoundFile>()
  const kept: InstalledContent[] = []
  let changed = false

  for (const entry of content) {
    // A modpack stands for the pack as a whole and has no file of its own, and
    // worlds are folders; neither is dropped for being missing from the listing.
    if (entry.kind === 'modpack' || entry.kind === 'world') {
      kept.push(entry)
      continue
    }
    const file = byName.get(key(entry.kind, plainName(entry.fileName)))
    if (!file) {
      changed = true
      continue
    }
    taken.add(file)
    if (entry.fileName === file.fileName && entry.enabled === file.enabled) {
      kept.push(entry)
    } else {
      changed = true
      kept.push({ ...entry, fileName: file.fileName, enabled: file.enabled })
    }
  }
  return { content: kept, unknown: files.filter((file) => !taken.has(file)), changed }
}
