/**
 * Vanilla Minecraft version manager.
 *
 * Downloads from Mojang's official endpoints:
 *  - piston-meta.mojang.com  (version manifest + version json)
 *  - libraries.minecraft.net (libraries)
 *  - resources.download.minecraft.net (assets)
 */
import { createHash } from 'crypto'
import { createWriteStream, existsSync, mkdirSync, readFileSync, writeFileSync } from 'fs'
import { dirname, join } from 'path'
import type { DownloadProgress, VersionEntry } from '../../shared/types'

const MANIFEST_URL = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'

export interface LibraryRule {
  action: 'allow' | 'disallow'
  os?: { name?: string; arch?: string; version?: string }
  features?: Record<string, boolean>
}

export interface Library {
  name: string
  url?: string
  downloads?: {
    artifact?: { path: string; sha1: string; size: number; url: string }
    classifiers?: Record<string, { path: string; sha1: string; size: number; url: string }>
  }
  rules?: LibraryRule[]
  natives?: Record<string, string>
  extract?: { exclude?: string[] }
}

export interface VersionJson {
  id: string
  mainClass: string
  assets: string
  assetIndex: { id: string; sha1: string; size: number; totalSize: number; url: string }
  downloads: {
    client: { sha1: string; size: number; url: string }
    server?: { sha1: string; size: number; url: string }
  }
  libraries: Library[]
  arguments?: {
    game?: Argument[]
    jvm?: Argument[]
  }
  javaVersion?: { component: string; majorVersion: number }
  complianceLevel?: number
  type?: string
}

export interface Argument {
  rules?: LibraryRule[]
  value: string | string[]
}

export function rulesAllow(rules: LibraryRule[] | undefined): boolean {
  if (!rules || rules.length === 0) return true
  let allowed = false
  for (const rule of rules) {
    let applies = true
    if (rule.os) {
      if (rule.os.name && rule.os.name !== osName()) applies = false
      if (rule.os.arch && rule.os.arch !== osArch()) applies = false
    }
    if (rule.features) {
      // We don't enable any features (e.g. is_demo_user) — treat as not applying
      applies = false
    }
    if (applies) allowed = rule.action === 'allow'
  }
  return allowed
}

function osName(): string {
  return process.platform === 'win32' ? 'windows' : process.platform === 'darwin' ? 'osx' : 'linux'
}

function osArch(): string {
  return process.arch === 'arm64' ? 'arm64' : 'x86'
}

function classifierKey(): string {
  return `${osName()}-${osArch()}`
}

export async function fetchVersions(): Promise<VersionEntry[]> {
  const res = await fetch(MANIFEST_URL)
  if (!res.ok) throw new Error(`Không tải được danh sách version (${res.status})`)
  const data = (await res.json()) as { versions: VersionEntry[] }
  return data.versions.map((v) => ({ ...v }))
}

export async function fetchVersionJson(entry: VersionEntry): Promise<VersionJson> {
  const res = await fetch(entry.url)
  if (!res.ok) throw new Error(`Không tải được version ${entry.id} (${res.status})`)
  return (await res.json()) as VersionJson
}

export function versionDir(gameDir: string, versionId: string): string {
  return join(gameDir, 'versions', versionId)
}

export function librariesDir(gameDir: string): string {
  return join(gameDir, 'libraries')
}

export function assetsDir(gameDir: string): string {
  return join(gameDir, 'assets')
}

export function libraryPath(gameDir: string, lib: Library): string | null {
  const artifact = lib.downloads?.artifact
  if (artifact) return join(librariesDir(gameDir), artifact.path)
  // Derive from maven coordinates
  const parts = lib.name.split(':')
  if (parts.length < 3) return null
  const [group, name, version] = parts
  const file = `${name}-${version}.jar`
  return join(librariesDir(gameDir), ...group.split('.'), name, version, file)
}

export function nativeLibraryPath(gameDir: string, lib: Library): string | null {
  const classifiers = lib.downloads?.classifiers
  if (!classifiers) return null
  const key = classifierKey()
  const entry = classifiers[key]
  if (!entry) return null
  return join(librariesDir(gameDir), entry.path)
}

function sha1File(path: string): string {
  const data = readFileSync(path)
  return createHash('sha1').update(data).digest('hex')
}

async function downloadFile(
  url: string,
  dest: string,
  expectedSha1: string | undefined,
  onProgress?: (p: DownloadProgress) => void,
  label?: string
): Promise<void> {
  mkdirSync(dirname(dest), { recursive: true })
  if (existsSync(dest) && expectedSha1) {
    try {
      if (sha1File(dest) === expectedSha1) return
    } catch {
      /* re-download */
    }
  }
  const res = await fetch(url)
  if (!res.ok || !res.body) throw new Error(`Tải thất bại: ${url} (${res.status})`)
  const total = Number(res.headers.get('content-length') || 0)
  const writer = createWriteStream(dest)
  const reader = res.body.getReader()
  let downloaded = 0
  const start = Date.now()
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    writer.write(value)
    downloaded += value.length
    if (onProgress) {
      const elapsed = (Date.now() - start) / 1000
      onProgress({
        file: label ?? dest,
        downloaded,
        total,
        percent: total > 0 ? Math.round((downloaded / total) * 100) : 0,
        speed: elapsed > 0 ? Math.round(downloaded / elapsed) : 0
      })
    }
  }
  await new Promise<void>((resolve, reject) => {
    writer.end(() => resolve())
    writer.on('error', reject)
  })
  if (expectedSha1) {
    const actual = sha1File(dest)
    if (actual !== expectedSha1) {
      throw new Error(`Sai checksum cho ${label ?? dest}`)
    }
  }
}

export interface PrepareResult {
  versionJson: VersionJson
  clientJar: string
  classpath: string[]
  nativesDir: string
  assetIndexPath: string
  assetsDir: string
}

export async function prepareVersion(
  gameDir: string,
  entry: VersionEntry,
  onProgress?: (p: DownloadProgress) => void,
  onStage?: (stage: string) => void
): Promise<PrepareResult> {
  onStage?.(`Đang tải thông tin version ${entry.id}...`)
  const versionJson = await fetchVersionJson(entry)
  const vDir = versionDir(gameDir, entry.id)
  mkdirSync(vDir, { recursive: true })
  const versionJsonPath = join(vDir, `${entry.id}.json`)
  if (!existsSync(versionJsonPath)) {
    writeFileSync(versionJsonPath, JSON.stringify(versionJson, null, 2))
  }

  // Client jar
  onStage?.('Đang tải client...')
  const clientJar = join(vDir, `${entry.id}.jar`)
  await downloadFile(versionJson.downloads.client.url, clientJar, versionJson.downloads.client.sha1, onProgress, `${entry.id}.jar`)

  // Libraries
  onStage?.('Đang tải thư viện...')
  const classpath: string[] = [clientJar]
  const nativeJars: string[] = []
  for (const lib of versionJson.libraries) {
    if (!rulesAllow(lib.rules)) continue
    const path = libraryPath(gameDir, lib)
    if (path) {
      const artifact = lib.downloads?.artifact
      const url = artifact?.url ?? `https://libraries.minecraft.net/${artifact?.path ?? ''}`
      await downloadFile(url, path, artifact?.sha1, onProgress, lib.name)
      classpath.push(path)
    }
    if (lib.natives) {
      const nPath = nativeLibraryPath(gameDir, lib)
      if (nPath) {
        const classifiers = lib.downloads?.classifiers
        const entry2 = classifiers?.[classifierKey()]
        if (entry2) {
          await downloadFile(entry2.url, nPath, entry2.sha1, onProgress, `${lib.name} (natives)`)
          nativeJars.push(nPath)
        }
      }
    }
  }

  // Extract natives
  onStage?.('Đang giải nén natives...')
  const nativesDir = join(vDir, 'natives')
  mkdirSync(nativesDir, { recursive: true })
  const AdmZip = (await import('adm-zip')).default
  for (const jar of nativeJars) {
    try {
      const zip = new AdmZip(jar)
      zip.extractAllTo(nativesDir, true)
    } catch {
      /* some native jars may be empty/corrupt — ignore */
    }
  }

  // Asset index
  onStage?.('Đang tải assets...')
  const aDir = assetsDir(gameDir)
  const assetIndexPath = join(aDir, 'indexes', `${versionJson.assetIndex.id}.json`)
  await downloadFile(versionJson.assetIndex.url, assetIndexPath, versionJson.assetIndex.sha1, onProgress, 'asset index')

  // Asset objects
  const indexData = JSON.parse(readFileSync(assetIndexPath, 'utf-8'))
  const objects: Record<string, { hash: string; size: number }> = indexData.objects ?? {}
  const entries = Object.entries(objects)
  let done = 0
  for (const [key, obj] of entries) {
    const dest = join(aDir, 'objects', obj.hash.slice(0, 2), obj.hash)
    const url = `https://resources.download.minecraft.net/${obj.hash.slice(0, 2)}/${obj.hash}`
    await downloadFile(url, dest, obj.hash, (p) => {
      onProgress?.({
        ...p,
        file: key,
        percent: Math.round(((done + p.percent / 100) / entries.length) * 100)
      })
    }, key)
    done++
  }

  return { versionJson, clientJar, classpath, nativesDir, assetIndexPath, assetsDir: aDir }
}

export function isVersionPrepared(gameDir: string, versionId: string): boolean {
  return existsSync(join(versionDir(gameDir, versionId), `${versionId}.jar`))
}
