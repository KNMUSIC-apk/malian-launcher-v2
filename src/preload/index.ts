import { contextBridge, ipcRenderer } from 'electron'
import type {
  Account,
  AuthEvent,
  DownloadProgress,
  Instance,
  JavaInfo,
  LaunchState,
  Settings,
  VersionEntry
} from '../shared/types'

const api = {
  // ── Accounts / auth ──────────────────────────────────────────────────────
  getAccounts: (): Promise<Account[]> => ipcRenderer.invoke('accounts:get'),
  getActiveAccount: (): Promise<Account | null> => ipcRenderer.invoke('accounts:active'),
  setActiveAccount: (id: string) => ipcRenderer.invoke('accounts:setActive', id),
  removeAccount: (id: string) => ipcRenderer.invoke('accounts:remove', id),
  loginMicrosoft: (): Promise<void> => ipcRenderer.invoke('auth:microsoft'),
  cancelAuth: () => ipcRenderer.invoke('auth:cancel'),
  loginOffline: (username: string): Promise<Account> => ipcRenderer.invoke('auth:offline', username),
  onAuthEvent: (cb: (e: AuthEvent) => void) => {
    const listener = (_: unknown, e: AuthEvent) => cb(e)
    ipcRenderer.on('auth:event', listener)
    return () => {
      ipcRenderer.removeListener('auth:event', listener)
    }
  },

  // ── Instances ────────────────────────────────────────────────────────────
  getInstances: (): Promise<Instance[]> => ipcRenderer.invoke('instances:get'),
  saveInstance: (instance: Instance): Promise<Instance[]> => ipcRenderer.invoke('instances:save', instance),
  deleteInstance: (id: string): Promise<Instance[]> => ipcRenderer.invoke('instances:delete', id),

  // ── Settings ─────────────────────────────────────────────────────────────
  getSettings: (): Promise<Settings> => ipcRenderer.invoke('settings:get'),
  setSettings: (partial: Partial<Settings>): Promise<Settings> => ipcRenderer.invoke('settings:set', partial),

  // ── Versions ─────────────────────────────────────────────────────────────
  fetchVersions: (): Promise<VersionEntry[]> => ipcRenderer.invoke('versions:fetch'),
  isPrepared: (versionId: string): Promise<boolean> => ipcRenderer.invoke('versions:isPrepared', versionId),
  prepareVersion: (versionId: string): Promise<void> => ipcRenderer.invoke('versions:prepare', versionId),
  onDownloadProgress: (cb: (p: DownloadProgress) => void) => {
    const listener = (_: unknown, p: DownloadProgress) => cb(p)
    ipcRenderer.on('download:progress', listener)
    return () => {
      ipcRenderer.removeListener('download:progress', listener)
    }
  },
  onPrepareStage: (cb: (stage: string) => void) => {
    const listener = (_: unknown, s: string) => cb(s)
    ipcRenderer.on('prepare:stage', listener)
    return () => {
      ipcRenderer.removeListener('prepare:stage', listener)
    }
  },

  // ── Java ─────────────────────────────────────────────────────────────────
  detectJava: (): Promise<JavaInfo[]> => ipcRenderer.invoke('java:detect'),
  probeJava: (path: string): Promise<JavaInfo | null> => ipcRenderer.invoke('java:probe', path),

  // ── Launch ───────────────────────────────────────────────────────────────
  launch: (instanceId: string): Promise<void> => ipcRenderer.invoke('game:launch', instanceId),
  killGame: (): Promise<void> => ipcRenderer.invoke('game:kill'),
  isGameRunning: (): Promise<boolean> => ipcRenderer.invoke('game:isRunning'),
  onLaunchState: (cb: (s: LaunchState) => void) => {
    const listener = (_: unknown, s: LaunchState) => cb(s)
    ipcRenderer.on('launch:state', listener)
    return () => {
      ipcRenderer.removeListener('launch:state', listener)
    }
  },
  onGameLog: (cb: (line: string) => void) => {
    const listener = (_: unknown, line: string) => cb(line)
    ipcRenderer.on('game:log', listener)
    return () => {
      ipcRenderer.removeListener('game:log', listener)
    }
  },
  sendGameInput: (input: string) => ipcRenderer.invoke('game:input', input),

  // ── Window ───────────────────────────────────────────────────────────────
  minimize: () => ipcRenderer.invoke('window:minimize'),
  maximize: () => ipcRenderer.invoke('window:maximize'),
  close: () => ipcRenderer.invoke('window:close'),
  isMaximized: (): Promise<boolean> => ipcRenderer.invoke('window:isMaximized'),

  // ── Misc ─────────────────────────────────────────────────────────────────
  openExternal: (url: string) => ipcRenderer.invoke('shell:openExternal', url),
  openGameDir: () => ipcRenderer.invoke('shell:openGameDir'),
  pickDirectory: (): Promise<string | null> => ipcRenderer.invoke('dialog:pickDirectory'),
  pickJavaFile: (): Promise<string | null> => ipcRenderer.invoke('dialog:pickJavaFile')
}

contextBridge.exposeInMainWorld('malian', api)

export type MalianApi = typeof api
