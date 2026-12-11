/**
 * Minecraft process launcher.
 * Builds the full JVM command line (classpath, natives, game args)
 * and spawns the game as a child process.
 */
import { spawn, type ChildProcess } from 'child_process'
import { existsSync, mkdirSync } from 'fs'
import { join } from 'path'
import type { Account, Instance } from '../../shared/types'
import type { PrepareResult, VersionJson } from './version'
import { rulesAllow } from './version'

function replacePlaceholders(template: string, vars: Record<string, string>): string {
  return template.replace(/\$\{([^}]+)\}/g, (_, key) => vars[key] ?? '')
}

export interface LaunchOptions {
  account: Account
  instance: Instance
  gameDir: string
  prepared: PrepareResult
  javaPath: string
  onLog: (line: string) => void
  onExit: (code: number | null) => void
}

let currentProcess: ChildProcess | null = null

export function isRunning(): boolean {
  return currentProcess !== null && !currentProcess.killed
}

export function killGame(): void {
  if (currentProcess && !currentProcess.killed) {
    currentProcess.kill()
    currentProcess = null
  }
}

export function buildCommand(opts: LaunchOptions): { command: string; args: string[] } {
  const { account, instance, gameDir, prepared, javaPath } = opts
  const v = prepared.versionJson
  const sep = process.platform === 'win32' ? ';' : ':'

  const vars: Record<string, string> = {
    version_name: v.id,
    game_directory: gameDir,
    assets_root: prepared.assetsDir,
    game_assets: join(prepared.assetsDir, 'objects'),
    assets_index_name: v.assetIndex.id,
    auth_player_name: account.username,
    auth_uuid: account.uuid.replace(/-/g, ''),
    auth_access_token: account.accessToken,
    auth_xuid: '0',
    user_type: account.accountType === 'microsoft' ? 'msa' : 'legacy',
    user_properties: '{}',
    version_type: v.type ?? 'release',
    clientid: '0',
    natives_directory: prepared.nativesDir,
    classpath_separator: sep,
    classpath: prepared.classpath.join(sep),
    library_directory: join(gameDir, 'libraries'),
    primary_jar_name: `${v.id}.jar`,
    natives: prepared.nativesDir,
    resolution_width: String(instance.width ?? 854),
    resolution_height: String(instance.height ?? 480),
    authlib: '',
    launch_data: '',
    file_separator: process.platform === 'win32' ? '\\' : '/',
    program_args: '',
    jvm_args: ''
  }

  const jvmArgs: string[] = []

  // Default JVM args
  jvmArgs.push('-Djava.library.path=' + prepared.nativesDir)
  jvmArgs.push('-Dminecraft.client.jar=' + prepared.clientJar)
  jvmArgs.push(`-Xmx${instance.maxMemory}M`)
  jvmArgs.push(`-Xms${instance.minMemory}M`)
  jvmArgs.push('-XX:+UseG1GC')
  jvmArgs.push('-XX:MaxGCPauseMillis=200')
  jvmArgs.push('-XX:+AlwaysPreTouch')
  jvmArgs.push('-XX:+UnlockExperimentalVMOptions')
  jvmArgs.push('-Dsun.java.command=' + v.mainClass)
  jvmArgs.push('-Djdk.lang.Process.launchMechanism=FORK')
  jvmArgs.push('-Dstdout.encoding=UTF-8')
  jvmArgs.push('-Dstderr.encoding=UTF-8')
  jvmArgs.push('-Dfile.encoding=UTF-8')
  jvmArgs.push('-Dsun.stdout.encoding=UTF-8')
  jvmArgs.push('-Dsun.stderr.encoding=UTF-8')

  // Version-defined JVM args
  const jvmArgList = v.arguments?.jvm ?? []
  for (const arg of jvmArgList) {
    if (!rulesAllow(arg.rules)) continue
    const values = Array.isArray(arg.value) ? arg.value : [arg.value]
    for (const val of values) {
      jvmArgs.push(replacePlaceholders(val, vars))
    }
  }

  // Custom JVM args from instance
  if (instance.jvmArgs) {
    for (const part of splitArgs(instance.jvmArgs)) jvmArgs.push(part)
  }

  jvmArgs.push('-cp', prepared.classpath.join(sep))
  jvmArgs.push(v.mainClass)

  // Game args
  const gameArgs: string[] = []
  const gameArgList = v.arguments?.game ?? []
  for (const arg of gameArgList) {
    if (!rulesAllow(arg.rules)) continue
    const values = Array.isArray(arg.value) ? arg.value : [arg.value]
    for (const val of values) {
      gameArgs.push(replacePlaceholders(val, vars))
    }
  }

  if (instance.fullscreen) gameArgs.push('--fullscreen')
  if (instance.gameArgs) {
    for (const part of splitArgs(instance.gameArgs)) gameArgs.push(part)
  }

  return { command: javaPath, args: [...jvmArgs, ...gameArgs] }
}

function splitArgs(input: string): string[] {
  const out: string[] = []
  const re = /"([^"]*)"|'([^']*)'|(\S+)/g
  let m: RegExpExecArray | null
  while ((m = re.exec(input)) !== null) {
    out.push(m[1] ?? m[2] ?? m[3])
  }
  return out
}

export function launchGame(opts: LaunchOptions): ChildProcess {
  const { gameDir, onLog, onExit } = opts
  mkdirSync(gameDir, { recursive: true })

  const { command, args } = buildCommand(opts)
  onLog(`[Malian] Launching: ${command} ${args.slice(0, 6).join(' ')} ...`)

  const child = spawn(command, args, {
    cwd: gameDir,
    env: { ...process.env },
    stdio: ['pipe', 'pipe', 'pipe']
  })
  currentProcess = child

  child.stdout?.on('data', (d: Buffer) => onLog(d.toString()))
  child.stderr?.on('data', (d: Buffer) => onLog(d.toString()))
  child.on('error', (err) => {
    onLog(`[Malian] Lỗi khởi động: ${err.message}`)
    currentProcess = null
    onExit(null)
  })
  child.on('exit', (code) => {
    onLog(`[Malian] Game exited with code ${code}`)
    currentProcess = null
    onExit(code)
  })
  return child
}

export function writeToGame(input: string): void {
  if (currentProcess?.stdin && !currentProcess.stdin.destroyed) {
    currentProcess.stdin.write(input + '\n')
  }
}

export function versionRequiresJava(v: VersionJson): number {
  return v.javaVersion?.majorVersion ?? 17
}

export function versionExists(gameDir: string, versionId: string): boolean {
  return existsSync(join(gameDir, 'versions', versionId, `${versionId}.jar`))
}
