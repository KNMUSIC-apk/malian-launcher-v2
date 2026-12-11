import { execFile } from 'child_process'
import { existsSync, readdirSync } from 'fs'
import { join, delimiter } from 'path'
import type { JavaInfo } from '../../shared/types'

function parseJavaVersion(output: string): { version: string; major: number } | null {
  // openjdk version "17.0.9" 2023-10-17  /  java version "1.8.0_392"
  const m = output.match(/version\s+"([^"]+)"/)
  if (!m) return null
  const version = m[1]
  const parts = version.split('.').map((p) => parseInt(p, 10))
  let major = parts[0]
  if (major === 1 && parts[1] !== undefined) major = parts[1] // legacy 1.8
  return { version, major }
}

export function probeJava(javaPath: string): Promise<JavaInfo | null> {
  return new Promise((resolve) => {
    execFile(javaPath, ['-version'], { timeout: 8000 }, (err, stdout, stderr) => {
      if (err && !stderr) return resolve(null)
      const out = stderr || stdout
      const parsed = parseJavaVersion(out)
      if (!parsed) return resolve(null)
      resolve({
        path: javaPath,
        version: parsed.version,
        major: parsed.major,
        arch: process.arch === 'arm64' ? 'arm64' : 'x64'
      })
    })
  })
}

function candidatePaths(): string[] {
  const paths: string[] = []
  const home = process.env.HOME || ''
  const javaHome = process.env.JAVA_HOME

  if (javaHome) paths.push(join(javaHome, 'bin', 'java'))

  if (process.platform === 'win32') {
    const pf = process.env['ProgramFiles'] || 'C:\\Program Files'
    const pfx86 = process.env['ProgramFiles(x86)'] || 'C:\\Program Files (x86)'
    const localApp = process.env.LOCALAPPDATA || ''
    for (const base of [pf, pfx86]) {
      for (const sub of ['Java', 'Eclipse Adoptium', 'Microsoft', 'BellSoft', 'Zulu']) {
        const dir = join(base, sub)
        if (!existsSync(dir)) continue
        for (const entry of readdirSync(dir)) {
          paths.push(join(dir, entry, 'bin', 'java.exe'))
          paths.push(join(dir, entry, 'bin', 'java'))
        }
      }
    }
    if (localApp) {
      const mcRuntime = join(localApp, 'Packages', 'Microsoft.MinecraftUWP_8wekyb3d8bbwe', 'LocalState', 'game', 'runtime', 'java-runtime')
      if (existsSync(mcRuntime)) {
        for (const entry of readdirSync(mcRuntime)) {
          paths.push(join(mcRuntime, entry, 'bin', 'java.exe'))
        }
      }
    }
  } else if (process.platform === 'darwin') {
    const roots = ['/Library/Java/JavaVirtualMachines', join(home, 'Library', 'Java', 'JavaVirtualMachines')]
    for (const root of roots) {
      if (!existsSync(root)) continue
      for (const entry of readdirSync(root)) {
        paths.push(join(root, entry, 'Contents', 'Home', 'bin', 'java'))
      }
    }
    paths.push('/usr/bin/java')
  } else {
    const roots = ['/usr/lib/jvm', '/opt', join(home, '.jdks'), join(home, '.sdkman', 'candidates', 'java')]
    for (const root of roots) {
      if (!existsSync(root)) continue
      for (const entry of readdirSync(root)) {
        paths.push(join(root, entry, 'bin', 'java'))
      }
    }
    paths.push('/usr/bin/java')
  }

  // PATH lookup
  for (const dir of (process.env.PATH || '').split(delimiter)) {
    if (!dir) continue
    paths.push(join(dir, process.platform === 'win32' ? 'java.exe' : 'java'))
  }
  return paths
}

export async function detectJava(): Promise<JavaInfo[]> {
  const seen = new Set<string>()
  const results: JavaInfo[] = []
  for (const p of candidatePaths()) {
    if (seen.has(p)) continue
    seen.add(p)
    if (!existsSync(p)) continue
    const info = await probeJava(p)
    if (info) results.push(info)
  }
  // Dedupe by version+path, sort newest first
  results.sort((a, b) => b.major - a.major)
  return results
}

export async function pickJavaForVersion(requiredMajor: number, preferredPath?: string): Promise<JavaInfo | null> {
  if (preferredPath) {
    const info = await probeJava(preferredPath)
    if (info) return info
  }
  const all = await detectJava()
  if (all.length === 0) return null
  // Exact major first, then nearest newer, then any
  return (
    all.find((j) => j.major === requiredMajor) ??
    all.find((j) => j.major > requiredMajor) ??
    all[0]
  )
}
