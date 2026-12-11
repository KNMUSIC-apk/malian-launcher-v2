import Store from 'electron-store'
import { app } from 'electron'
import { join } from 'path'
import type { Account, Instance, Settings } from '../shared/types'

interface StoreSchema {
  accounts: Account[]
  activeAccountId: string | null
  instances: Instance[]
  settings: Settings
}

const defaultSettings: Settings = {
  gameDir: join(app.getPath('documents'), 'MalianLauncher'),
  javaPath: '',
  defaultMaxMemory: 4096,
  defaultMinMemory: 512,
  downloadThreads: 8,
  autoUpdate: true,
  theme: 'dark',
  closeOnLaunch: false,
  showConsole: false
}

export const store = new Store<StoreSchema>({
  name: 'malian-launcher',
  defaults: {
    accounts: [],
    activeAccountId: null,
    instances: [],
    settings: defaultSettings
  }
})

export function getSettings(): Settings {
  return store.get('settings')
}

export function setSettings(partial: Partial<Settings>): Settings {
  const next = { ...getSettings(), ...partial }
  store.set('settings', next)
  return next
}

export function getAccounts(): Account[] {
  return store.get('accounts')
}

export function addAccount(account: Account): Account[] {
  const accounts = [...getAccounts(), account]
  store.set('accounts', accounts)
  store.set('activeAccountId', account.id)
  return accounts
}

export function removeAccount(id: string): Account[] {
  const accounts = getAccounts().filter((a) => a.id !== id)
  store.set('accounts', accounts)
  if (store.get('activeAccountId') === id) {
    store.set('activeAccountId', accounts[0]?.id ?? null)
  }
  return accounts
}

export function getActiveAccount(): Account | null {
  const id = store.get('activeAccountId')
  if (!id) return null
  return getAccounts().find((a) => a.id === id) ?? null
}

export function setActiveAccount(id: string): void {
  store.set('activeAccountId', id)
}

export function getInstances(): Instance[] {
  return store.get('instances')
}

export function saveInstance(instance: Instance): Instance[] {
  const instances = getInstances()
  const idx = instances.findIndex((i) => i.id === instance.id)
  if (idx >= 0) instances[idx] = instance
  else instances.push(instance)
  store.set('instances', instances)
  return instances
}

export function deleteInstance(id: string): Instance[] {
  const instances = getInstances().filter((i) => i.id !== id)
  store.set('instances', instances)
  return instances
}
