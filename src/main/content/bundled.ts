import path from 'node:path'
import { app } from 'electron'
import { CONTENT_DIRS, type InstalledContent, type Profile } from '../../shared/types'
import { PACKS, type BundledMod } from '../../shared/curatedPack'
import { store } from '../store'
import { plainName } from './contentFiles'
import { findBundled, placeBundled, renewBundled } from './bundledFiles'

function shippedDir(): string {
  return app.isPackaged
    ? path.join(process.resourcesPath, 'mods')
    : path.join(__dirname, '../../resources/mods')
}

/** Installs a mod that comes with the launcher. False when it has no build for the profile's version. */
export async function installBundled(profileId: string, mod: BundledMod): Promise<boolean> {
  const profile = store.profile(profileId)
  if (!profile) throw new Error('Profil bulunamadı.')
  const name = await findBundled(shippedDir(), mod.id, profile.gameVersion)
  if (!name) return false

  const fileName = await placeBundled(shippedDir(), path.join(profile.directory, CONTENT_DIRS.mod), mod.id, name)
  const entry: InstalledContent = {
    id: `bundled:${mod.id}`,
    source: 'local',
    kind: 'mod',
    name: mod.name,
    fileName,
    enabled: true,
    installedAt: Date.now()
  }
  store.updateProfile(profileId, {
    content: [...profile.content.filter((item) => !item.fileName.startsWith(`${mod.id}-`)), entry]
  })
  return true
}

/** Whether the launcher carries a build of this mod for a Minecraft version. */
export async function hasBundled(mod: BundledMod, gameVersion: string): Promise<boolean> {
  return Boolean(await findBundled(shippedDir(), mod.id, gameVersion))
}

/** Before a launch: a newer launcher carries newer jars than the ones it once copied into a profile. */
export async function refreshBundled(profile: Profile): Promise<void> {
  const mods = path.join(profile.directory, CONTENT_DIRS.mod)
  const ids = PACKS.flatMap((pack) => pack.bundled ?? []).map((mod) => mod.id)
  const renewed = await renewBundled(shippedDir(), mods, ids, profile.gameVersion)
  if (renewed.length === 0) return

  const content = (store.profile(profile.id) ?? profile).content.map((entry) => {
    const match = renewed.find((item) => entry.kind === 'mod' && entry.fileName.startsWith(`${item.id}-`))
    return match ? { ...entry, fileName: plainName(match.to) } : entry
  })
  store.updateProfile(profile.id, { content })
}
