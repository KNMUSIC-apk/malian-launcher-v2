// ── Shared types between main & renderer ────────────────────────────────────

export interface Account {
  id: string
  username: string
  uuid: string
  accessToken: string
  refreshToken?: string
  accountType: 'microsoft' | 'offline'
  avatar?: string
}

export interface Instance {
  id: string
  name: string
  versionId: string
  javaPath?: string
  maxMemory: number // MB
  minMemory: number // MB
  jvmArgs?: string
  gameArgs?: string
  width?: number
  height?: number
  fullscreen?: boolean
  createdAt: number
  lastPlayedAt?: number
  icon?: string
}

export interface Settings {
  gameDir: string
  javaPath: string
  defaultMaxMemory: number
  defaultMinMemory: number
  downloadThreads: number
  autoUpdate: boolean
  theme: 'dark' | 'light' | 'system'
  closeOnLaunch: boolean
  showConsole: boolean
}

export interface VersionEntry {
  id: string
  type: 'release' | 'snapshot'
  url: string
  releaseTime: string
}

export interface DownloadProgress {
  file: string
  downloaded: number
  total: number
  percent: number
  speed: number // bytes/sec
}

export interface LaunchState {
  status: 'idle' | 'preparing' | 'downloading' | 'launching' | 'running' | 'error'
  message: string
  progress?: DownloadProgress
  log?: string
}

export interface JavaInfo {
  path: string
  version: string
  major: number
  arch: string
}

export interface DeviceCodeResponse {
  deviceCode: string
  userCode: string
  verificationUri: string
  expiresIn: number
  interval: number
}

export type AuthEvent =
  | { type: 'device-code'; data: DeviceCodeResponse }
  | { type: 'waiting' }
  | { type: 'success'; account: Account }
  | { type: 'error'; message: string }
  | { type: 'cancelled' }
