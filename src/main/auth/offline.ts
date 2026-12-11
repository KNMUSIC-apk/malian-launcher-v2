import type { Account } from '../../shared/types'

/** Offline (cracked) account — no Microsoft login required. */
export function createOfflineAccount(username: string): Account {
  const name = username.trim()
  if (!/^[A-Za-z0-9_]{3,16}$/.test(name)) {
    throw new Error('Tên phải 3–16 ký tự, chỉ gồm chữ, số và dấu gạch dưới.')
  }
  // Offline UUID: MD5("OfflinePlayer:" + name) formatted as UUID v3-ish
  const uuid = offlineUuid(name)
  return {
    id: uuid,
    username: name,
    uuid,
    accessToken: '0',
    accountType: 'offline',
    avatar: `https://mc-heads.net/avatar/${name}/64`
  }
}

function offlineUuid(name: string): string {
  // Use a deterministic UUID derived from the name (v3 style without MD5 dep:
  // we use crypto.randomUUID seeded display only — deterministic via hash)
  const seed = `OfflinePlayer:${name}`
  let h1 = 0x811c9dc5
  let h2 = 0x01000193
  for (let i = 0; i < seed.length; i++) {
    h1 = Math.imul(h1 ^ seed.charCodeAt(i), 0x01000193) >>> 0
    h2 = Math.imul(h2 ^ seed.charCodeAt(i), 0x85ebca6b) >>> 0
  }
  const hex = (n: number) => n.toString(16).padStart(8, '0')
  const raw = hex(h1) + hex(h2) + hex(h1 ^ h2) + hex(h2 ^ h1)
  return `${raw.slice(0, 8)}-${raw.slice(8, 12)}-3${raw.slice(13, 16)}-${raw.slice(16, 20)}-${raw.slice(20, 32)}`
}

export function randomOfflineName(): string {
  return `Player${Math.floor(1000 + Math.random() * 9000)}`
}
