import assert from 'node:assert/strict'
import test from 'node:test'
import { contentFiles, disabledName, diskName, matchFiles, plainName } from '../src/main/content/contentFiles.ts'
import type { InstalledContent } from '../src/shared/types.ts'

const entry = (fileName: string, enabled: boolean, more: Partial<InstalledContent> = {}): InstalledContent => ({
  id: `modrinth:${fileName}`,
  source: 'modrinth',
  kind: 'mod',
  name: fileName,
  fileName,
  enabled,
  installedAt: 1,
  ...more
})

test('a file name gets one suffix, however often it is switched off', () => {
  assert.equal(disabledName('sodium.jar'), 'sodium.jar.disabled')
  assert.equal(disabledName('sodium.jar.disabled'), 'sodium.jar.disabled')
  assert.equal(plainName('sodium.jar.disabled.disabled'), 'sodium.jar')
  assert.equal(diskName(entry('sodium.jar', false)), 'sodium.jar.disabled')
  assert.equal(diskName(entry('sodium.jar.disabled', false)), 'sodium.jar.disabled')
  assert.equal(diskName(entry('sodium.jar.disabled', true)), 'sodium.jar')
})

/** Opening the profile page used to make this mod impossible to switch on again. */
test('a mod switched off in the launcher keeps its entry when the folder is read', () => {
  const off = entry('sodium.jar', false, { pinned: true })
  const result = matchFiles([off], contentFiles('mod', ['sodium.jar.disabled']))
  assert.deepEqual(result, { content: [off], unknown: [], changed: false })
})

test('an entry an older launcher recorded with the suffix is repaired', () => {
  const result = matchFiles([entry('sodium.jar.disabled', false)], contentFiles('mod', ['sodium.jar.disabled']))
  assert.equal(result.changed, true)
  assert.equal(result.content[0].fileName, 'sodium.jar')
  assert.equal(result.content[0].enabled, false)
  assert.equal(diskName({ ...result.content[0], enabled: true }), 'sodium.jar')
})

test('a file renamed outside the launcher switches its entry', () => {
  const on = matchFiles([entry('sodium.jar', false)], contentFiles('mod', ['sodium.jar']))
  assert.deepEqual([on.changed, on.content[0].enabled], [true, true])
  const off = matchFiles([entry('sodium.jar', true)], contentFiles('mod', ['sodium.jar.disabled']))
  assert.deepEqual([off.changed, off.content[0].enabled], [true, false])
})

test('of a mod that is there in both forms, the one the game loads counts', () => {
  for (const names of [['a.jar', 'a.jar.disabled'], ['a.jar.disabled', 'a.jar']]) {
    assert.deepEqual(contentFiles('mod', names), [{ kind: 'mod', diskName: 'a.jar', fileName: 'a.jar', enabled: true }])
  }
})

test('missing files lose their entry, new files are reported, packs and worlds stay', () => {
  const pack = entry('pack-1', true, { kind: 'modpack' })
  const world = entry('Dünya', true, { kind: 'world' })
  const files = [
    ...contentFiles('mod', ['new.jar.disabled', 'notes.txt']),
    // The same name in another folder is another file.
    ...contentFiles('resourcepack', ['gone.jar'])
  ]
  const result = matchFiles([pack, world, entry('gone.jar', true)], files)
  assert.deepEqual(result.content, [pack, world])
  assert.equal(result.changed, true)
  assert.deepEqual(
    result.unknown.map((file) => [file.kind, file.diskName, file.fileName, file.enabled]),
    [
      ['mod', 'new.jar.disabled', 'new.jar', false],
      ['resourcepack', 'gone.jar', 'gone.jar', true]
    ]
  )
})
