import { BrowserWindow, dialog, ipcMain, shell } from 'electron'
import { existsSync } from 'fs'
import { join } from 'path'
import type { AuthEvent, Instance, LaunchState } from '../shared/types'
import { cancelAuth, loginWithMicrosoft } from './auth/microsoft'
import { createOfflineAccount } from './auth/offline'
import {
  addAccount,
  deleteInstance,
  getAccounts,
  getActiveAccount,
  getInstances,
  getSettings,
  removeAccount,
  saveInstance,
  setActiveAccount,
  setSettings
} from './store'
import { detectJava, pickJavaForVersion, probeJava } from './minecraft/java'
import { isRunning, killGame, launchGame, versionRequiresJava, writeToGame } from './minecraft/launch'
import {
  fetchVersions,
  isVersionPrepared,
  prepareVersion
} from './minecraft/version'

function send(win: BrowserWindow | null, channel: string, payload: unknown): void {
  if (win && !win.isDestroyed()) win.webContents.send(channel, payload)
}

export function registerIpc(getWindow: () => BrowserWindow | null): void {
  // ── Accounts ─────────────────────────────────────────────────────────────
  ipcMain.handle('accounts:get', () => getAccounts())
  ipcMain.handle('accounts:active', () => getActiveAccount())
  ipcMain.handle('accounts:setActive', (_e, id: string) => setActiveAccount(id))
  ipcMain.handle('accounts:remove', (_e, id: string) => removeAccount(id))

  ipcMain.handle('auth:microsoft', async () => {
    const win = getWindow()
    try {
      const account = await loginWithMicrosoft(
        (dc) => send(win, 'auth:event', { type: 'device-code', data: dc } satisfies AuthEvent),
        () => send(win, 'auth:event', { type: 'waiting' } satisfies AuthEvent)
      )
      addAccount(account)
      send(win, 'auth:event', { type: 'success', account } satisfies AuthEvent)
    } catch (err) {
      const message = err instanceof Error ? err.message : String(err)
      if (message === 'cancelled') {
        send(win, 'auth:event', { type: 'cancelled' } satisfies AuthEvent)
      } else {
        send(win, 'auth:event', { type: 'error', message } satisfies AuthEvent)
      }
    }
  })

  ipcMain.handle('auth:cancel', () => cancelAuth())

  ipcMain.handle('auth:offline', (_e, username: string) => {
    const account = createOfflineAccount(username)
    addAccount(account)
    return account
  })

  // ── Instances ────────────────────────────────────────────────────────────
  ipcMain.handle('instances:get', () => getInstances())
  ipcMain.handle('instances:save', (_e, instance: Instance) => saveInstance(instance))
  ipcMain.handle('instances:delete', (_e, id: string) => deleteInstance(id))

  // ── Settings ─────────────────────────────────────────────────────────────
  ipcMain.handle('settings:get', () => getSettings())
  ipcMain.handle('settings:set', (_e, partial: Partial<import('../shared/types').Settings>) => setSettings(partial))

  // ── Versions ─────────────────────────────────────────────────────────────
  ipcMain.handle('versions:fetch', async () => {
    const versions = await fetchVersions()
    return versions
  })

  ipcMain.handle('versions:isPrepared', (_e, versionId: string) => {
    return isVersionPrepared(getSettings().gameDir, versionId)
  })

  ipcMain.handle('versions:prepare', async (_e, versionId: string) => {
    const win = getWindow()
    const versions = await fetchVersions()
    const entry = versions.find((v) => v.id === versionId)
    if (!entry) throw new Error(`Không tìm thấy version ${versionId}`)
    await prepareVersion(
      getSettings().gameDir,
      entry,
      (p) => send(win, 'download:progress', p),
      (stage) => send(win, 'prepare:stage', stage)
    )
  })

  // ── Java ─────────────────────────────────────────────────────────────────
  ipcMain.handle('java:detect', () => detectJava())
  ipcMain.handle('java:probe', (_e, path: string) => probeJava(path))

  // ── Launch ───────────────────────────────────────────────────────────────
  ipcMain.handle('game:launch', async (_e, instanceId: string) => {
    const win = getWindow()
    const setState = (s: LaunchState) => send(win, 'launch:state', s)
    const settings = getSettings()
    const instance = getInstances().find((i) => i.id === instanceId)
    if (!instance) throw new Error('Không tìm thấy instance')
    const account = getActiveAccount()
    if (!account) throw new Error('Chưa đăng nhập tài khoản')

    setState({ status: 'preparing', message: 'Đang chuẩn bị...' })

    // Ensure version files
    const versions = await fetchVersions()
    const entry = versions.find((v) => v.id === instance.versionId)
    if (!entry) throw new Error(`Không tìm thấy version ${instance.versionId}`)

    if (!isVersionPrepared(settings.gameDir, instance.versionId)) {
      setState({ status: 'downloading', message: 'Đang tải game...' })
    }
    // prepareVersion bỏ qua file đã có sẵn (kiểm tra SHA-1), nên gọi lại an toàn
    const prepared = await prepareVersion(
      settings.gameDir,
      entry,
      (p) => send(win, 'download:progress', p),
      (stage) => send(win, 'prepare:stage', stage)
    )

    // Pick Java
    const required = versionRequiresJava(prepared.versionJson)
    const java = await pickJavaForVersion(required, instance.javaPath || settings.javaPath)
    if (!java) {
      setState({ status: 'error', message: `Không tìm thấy Java ${required}+. Hãy cài Java hoặc chọn đường dẫn trong Cài đặt.` })
      throw new Error(`Không tìm thấy Java ${required}+`)
    }
    setState({ status: 'launching', message: `Đang khởi động với Java ${java.version}...` })

    launchGame({
      account,
      instance: { ...instance, lastPlayedAt: Date.now() },
      gameDir: settings.gameDir,
      prepared,
      javaPath: java.path,
      onLog: (line) => send(win, 'game:log', line),
      onExit: (code) => {
        setState({ status: 'idle', message: code === 0 ? 'Game đã thoát.' : `Game thoát với mã ${code}` })
      }
    })
    saveInstance({ ...instance, lastPlayedAt: Date.now() })
    setState({ status: 'running', message: 'Game đang chạy.' })
  })

  ipcMain.handle('game:kill', () => killGame())
  ipcMain.handle('game:isRunning', () => isRunning())
  ipcMain.handle('game:input', (_e, input: string) => writeToGame(input))

  // ── Shell / dialogs ──────────────────────────────────────────────────────
  ipcMain.handle('shell:openExternal', (_e, url: string) => shell.openExternal(url))
  ipcMain.handle('shell:openGameDir', () => {
    const dir = getSettings().gameDir
    if (existsSync(dir)) shell.openPath(dir)
  })
  ipcMain.handle('dialog:pickDirectory', async () => {
    const win = getWindow()
    const result = await dialog.showOpenDialog(win!, { properties: ['openDirectory'] })
    return result.canceled ? null : result.filePaths[0]
  })
  ipcMain.handle('dialog:pickJavaFile', async () => {
    const win = getWindow()
    const result = await dialog.showOpenDialog(win!, {
      properties: ['openFile'],
      filters: [{ name: 'Java executable', extensions: ['exe', ''] }]
    })
    return result.canceled ? null : result.filePaths[0]
  })
}
