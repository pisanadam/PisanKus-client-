import assert from 'node:assert/strict'
import test from 'node:test'
import { createOfflineAccount, offlineUuid } from '../src/main/auth/offline.ts'

test('offline UUID matches the one vanilla gives the same name', () => {
  // UUID.nameUUIDFromBytes("OfflinePlayer:Notch")
  assert.equal(offlineUuid('Notch'), 'b50ad385829d3141a2167e7d7539ba7f')
})

test('offline accounts accept only names Minecraft accepts', () => {
  const account = createOfflineAccount('  Pisan_Kus  ')
  assert.equal(account.name, 'Pisan_Kus')
  assert.equal(account.offline, true)
  assert.equal(account.id, offlineUuid('Pisan_Kus'))
  for (const bad of ['ab', 'a'.repeat(17), 'has space', 'çılgın', '']) {
    assert.throws(() => createOfflineAccount(bad))
  }
})
