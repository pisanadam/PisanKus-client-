import fsp from 'node:fs/promises'
import path from 'node:path'
import { mavenPath } from '../libraries.ts'
import type { Library, VersionJson } from '../versions.ts'

/**
 * Where a Forge build's installer lives.
 *
 * The builds for 1.7.10, 1.8.9 and 1.9.4 carry the Minecraft version a second time, at
 * the end (`1.8.9-11.15.1.2318-1.8.9`), and the promotions list does not say so.
 * Every Forge profile on 1.8.9 stopped here with a 404.
 */
export function forgeInstallerUrl(gameVersion: string, loaderVersion: string): string {
  const doubled = ['1.7.10', '1.8.9', '1.9.4'].includes(gameVersion)
  const build = doubled ? `${loaderVersion}-${gameVersion}` : loaderVersion
  return `https://maven.minecraftforge.net/net/minecraftforge/forge/${build}/forge-${build}-installer.jar`
}

/**
 * The installer Forge used up to 1.12.2.
 *
 * It has no `version.json`: the same content sits in `install_profile.json`
 * under `versionInfo`, and the loader's own jar lies next to it under a name the
 * maven repository does not serve, so it has to be put where the version json
 * points. Returns null for a newer installer.
 */
export async function readOldInstaller(dataDir: string, unpacked: string): Promise<VersionJson | null> {
  const profile = JSON.parse(await fsp.readFile(path.join(unpacked, 'install_profile.json'), 'utf8')) as {
    install?: { path: string; filePath: string }
    versionInfo?: VersionJson
  }
  if (!profile.install || !profile.versionInfo) return null

  // The name comes out of a downloaded file, so it may not point anywhere else.
  const jar = path.join(unpacked, path.basename(profile.install.filePath))
  const target = path.join(dataDir, 'libraries', mavenPath(profile.install.path))
  await fsp.mkdir(path.dirname(target), { recursive: true })
  await fsp.copyFile(jar, target)

  const json = profile.versionInfo
  // An entry marked for the server only is not published for the client to fetch.
  json.libraries = json.libraries.filter((library: Library & { clientreq?: boolean }) => library.clientreq !== false)
  return json
}
