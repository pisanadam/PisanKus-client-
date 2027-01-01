import { test } from 'node:test'
import assert from 'node:assert/strict'
import { clashes, formerPack, pendingPackUpdate, planPackUpdate, renameInResourcePacks } from '../src/shared/packUpdate.ts'
import { bundledMods, PACKS } from '../src/shared/curatedPack.ts'
import type { InstalledContent } from '../src/shared/types'

const PISAN = PACKS[0]

const entry = (projectId: string, versionId: string, more: Partial<InstalledContent> = {}): InstalledContent =>
  ({ projectId, versionId, name: projectId, type: 'mod', filename: `${projectId}.jar`, enabled: true, ...more }) as InstalledContent
const build = (projectId: string, versionId: string) => ({ projectId, versionId, name: projectId })
const ids = (changes: { projectId: string }[]): string[] => changes.map((change) => change.projectId)

test('a pack update adds what the list gained, renews what it has and takes out what it dropped', () => {
  const plan = planPackUpdate({
    content: [entry('sodium', '1'), entry('lithium', '1'), entry('zoomify', '1')],
    given: ['sodium', 'lithium', 'zoomify'],
    builds: [build('sodium', '2'), build('lithium', '1'), build('bobby', '1')],
    named: ['sodium', 'lithium', 'bobby']
  })
  assert.deepEqual([ids(plan.added), ids(plan.updated), ids(plan.removed)], [['bobby'], ['sodium'], ['zoomify']])
})

test('a pack update leaves alone what the player deleted, added or pinned', () => {
  const plan = planPackUpdate({
    content: [entry('sodium', '1', { pinned: true }), entry('own', '1'), entry('dropped', '1', { pinned: true })],
    given: ['sodium', 'deleted', 'dropped'],
    builds: [build('sodium', '2'), build('deleted', '1')],
    named: ['sodium', 'deleted']
  })
  assert.deepEqual(plan, { added: [], updated: [], removed: [] })
})

test('PisanFPS only comes in when Sodium goes', () => {
  const fps = bundledMods().find((mod) => mod.id === 'pisanfps')!
  const sodium = (more: Partial<InstalledContent> = {}) =>
    entry('sodium', '1', { kind: 'mod', fileName: 'sodium-fabric-0.9.4+mc26.3.jar', ...more })
  const gone = [{ projectId: 'sodium', name: 'Sodium' }]
  assert.ok(clashes(fps, [sodium()]))
  assert.ok(!clashes(fps, [sodium()], gone))
  assert.ok(!clashes(fps, [sodium({ enabled: false })]))
  // Put there by hand, so no update takes it out.
  assert.ok(clashes(fps, [sodium({ projectId: undefined })], gone))
  assert.ok(!clashes(fps, [entry('lithium', '1', { kind: 'mod', fileName: 'lithium-fabric-0.26.6.jar' })]))
  assert.ok(!clashes(bundledMods().find((mod) => mod.id === 'pisankus-glass')!, [sodium()]))
})

test('a mod still on the list without a build for the version is not taken out', () => {
  const plan = planPackUpdate({ content: [entry('bobby', '1')], given: ['bobby'], builds: [], named: ['bobby'] })
  assert.deepEqual(plan.removed, [])
})

test('an update done by hand is no longer announced', () => {
  const update = planPackUpdate({
    content: [entry('sodium', '1'), entry('zoomify', '1')],
    given: ['sodium', 'zoomify'],
    builds: [build('sodium', '2'), build('bobby', '1')],
    named: ['sodium', 'bobby']
  })
  const pack = { id: PISAN.id, given: [], update } as never
  assert.ok(pendingPackUpdate({ pack, content: [entry('sodium', '1'), entry('zoomify', '1')] }))
  assert.equal(pendingPackUpdate({ pack, content: [entry('sodium', '2'), entry('bobby', '1')] }), undefined)
  assert.equal(pendingPackUpdate({ pack, preparing: true, content: [] }), undefined)
})

test('profiles of both former packs are recognised, a profile of the player\'s own is not', () => {
  const content = PISAN.mods.slice(0, 20).map((mod) => ({ name: mod.name }))
  const old = { gameVersion: '1.21.11', loader: 'fabric' as const, content }
  assert.equal(formerPack({ ...old, name: 'Pisan Optimized 1.21.11', icon: '🚀' }), PISAN)
  assert.equal(formerPack({ ...old, name: 'Benim PvP', icon: '⚔️' }), PISAN)
  assert.equal(formerPack({ ...old, name: 'Hayatta kalma', icon: '🌲' }), undefined)
  assert.equal(formerPack({ ...old, name: 'Pisan deneme', content: content.slice(0, 3) }), undefined)
})

test('a chosen texture pack stays chosen under its new file name', () => {
  const options = 'lang:tr_tr\nresourcePacks:["vanilla","file/A 1.zip","A 1.zip"]\nlastServer:"A 1.zip"'
  assert.equal(
    renameInResourcePacks(options, 'A 1.zip', 'A 2.zip'),
    'lang:tr_tr\nresourcePacks:["vanilla","file/A 2.zip","A 2.zip"]\nlastServer:"A 1.zip"'
  )
})
