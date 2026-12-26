import assert from 'node:assert/strict'
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'
import test from 'node:test'
import { forgeInstallerUrl, readOldInstaller } from '../src/main/minecraft/loaders/forgeOld.ts'

const MAVEN = 'https://maven.minecraftforge.net/net/minecraftforge/forge'

test('the installer address repeats the game version only where Forge does', () => {
  assert.equal(
    forgeInstallerUrl('1.8.9', '1.8.9-11.15.1.2318'),
    `${MAVEN}/1.8.9-11.15.1.2318-1.8.9/forge-1.8.9-11.15.1.2318-1.8.9-installer.jar`
  )
  assert.equal(
    forgeInstallerUrl('1.12.2', '1.12.2-14.23.5.2859'),
    `${MAVEN}/1.12.2-14.23.5.2859/forge-1.12.2-14.23.5.2859-installer.jar`
  )
})

async function withInstaller(profile: unknown, run: (data: string, unpacked: string) => Promise<void>): Promise<void> {
  const root = await mkdtemp(path.join(os.tmpdir(), 'pk-forge-'))
  try {
    const unpacked = path.join(root, 'unpacked')
    await mkdir(unpacked)
    await writeFile(path.join(unpacked, 'install_profile.json'), JSON.stringify(profile))
    await writeFile(path.join(unpacked, 'forge-universal.jar'), 'jar')
    await run(path.join(root, 'data'), unpacked)
  } finally {
    await rm(root, { recursive: true, force: true })
  }
}

/** Forge 1.8.9 has no version.json; asking for one failed every install on it. */
test('an old installer gives its version and leaves the loader jar where it is looked for', () =>
  withInstaller(
    {
      install: { path: 'net.minecraftforge:forge:1.8.9-1-1.8.9', filePath: '../../forge-universal.jar' },
      versionInfo: {
        id: '1.8.9-forge',
        libraries: [{ name: 'a:client:1' }, { name: 'a:server:1', clientreq: false }, { name: 'a:both:1', clientreq: true }]
      }
    },
    async (data, unpacked) => {
      const json = await readOldInstaller(data, unpacked)
      assert.deepEqual(json?.libraries.map((library) => library.name), ['a:client:1', 'a:both:1'])
      const jar = path.join(data, 'libraries/net/minecraftforge/forge/1.8.9-1-1.8.9/forge-1.8.9-1-1.8.9.jar')
      assert.equal(await readFile(jar, 'utf8'), 'jar')
    }
  ))

test('a current installer is left to the usual path', () =>
  withInstaller({ spec: 1, path: 'net.minecraftforge:forge:1.20.1-47.4.0' }, async (data, unpacked) => {
    assert.equal(await readOldInstaller(data, unpacked), null)
  }))
