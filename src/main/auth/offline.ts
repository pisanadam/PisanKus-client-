import { createHash } from 'node:crypto'
import type { Account } from '../../shared/types'

/** The names Minecraft itself accepts: 3–16 letters, digits or underscores. */
export const OFFLINE_NAME = /^[A-Za-z0-9_]{3,16}$/

/**
 * The UUID vanilla gives an offline player: a version-3 UUID of
 * `OfflinePlayer:<name>`. Using the same one keeps worlds, inventories and
 * server-side data tied to the name, exactly as a vanilla offline launch would.
 */
export function offlineUuid(name: string): string {
  const bytes = createHash('md5').update(`OfflinePlayer:${name}`, 'utf8').digest()
  bytes[6] = (bytes[6] & 0x0f) | 0x30
  bytes[8] = (bytes[8] & 0x3f) | 0x80
  return bytes.toString('hex')
}

/** An account that never signs in anywhere: it only carries the chosen name. */
export function createOfflineAccount(rawName: string): Account {
  const name = rawName.trim()
  if (!OFFLINE_NAME.test(name)) {
    throw new Error('Kullanıcı adı 3–16 karakter olmalı ve yalnızca harf, rakam ve alt çizgi içermeli.')
  }
  return {
    id: offlineUuid(name),
    name,
    accessToken: '',
    refreshToken: '',
    // Never expires: there is no session to renew.
    expiresAt: Number.MAX_SAFE_INTEGER,
    // Unused for an offline account; kept so the stored shape stays the same.
    authMode: 'legacy',
    offline: true,
    addedAt: Date.now()
  }
}
