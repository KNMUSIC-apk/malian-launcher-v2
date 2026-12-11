import { useEffect, useState } from 'react'
import { AlertTriangle, Download, Loader2, Play, Plus, Square, User } from 'lucide-react'
import type { Account, DownloadProgress, Instance, LaunchState, VersionEntry } from '@shared/types'

interface Props {
  account: Account | null
  instances: Instance[]
  launchState: LaunchState
  onGoLogin: () => void
  onGoInstances: () => void
  onGoConsole: () => void
  refresh: () => void
}

export default function HomePage({ account, instances, launchState, onGoLogin, onGoInstances, onGoConsole, refresh }: Props) {
  const [versions, setVersions] = useState<VersionEntry[]>([])
  const [selectedVersion, setSelectedVersion] = useState('')
  const [selectedInstance, setSelectedInstance] = useState<Instance | null>(null)
  const [progress, setProgress] = useState<DownloadProgress | null>(null)
  const [stage, setStage] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    window.malian.fetchVersions().then((v) => {
      setVersions(v)
      const latest = v.find((x) => x.type === 'release')
      if (latest) setSelectedVersion(latest.id)
    }).catch(() => setError('Không tải được danh sách version. Kiểm tra kết nối mạng.'))
  }, [])

  useEffect(() => {
    if (instances.length > 0 && !selectedInstance) setSelectedInstance(instances[0])
  }, [instances, selectedInstance])

  useEffect(() => {
    const off1 = window.malian.onDownloadProgress(setProgress)
    const off2 = window.malian.onPrepareStage(setStage)
    return () => {
      off1()
      off2()
    }
  }, [])

  const busyState = busy || ['preparing', 'downloading', 'launching'].includes(launchState.status)

  const handlePlay = async () => {
    if (!account) {
      onGoLogin()
      return
    }
    setError('')
    setBusy(true)
    try {
      let instance = selectedInstance
      if (!instance) {
        if (!selectedVersion) throw new Error('Hãy chọn version')
        const created: Instance = {
          id: crypto.randomUUID(),
          name: `Minecraft ${selectedVersion}`,
          versionId: selectedVersion,
          maxMemory: 4096,
          minMemory: 512,
          createdAt: Date.now()
        }
        await window.malian.saveInstance(created)
        instance = created
        await refresh()
      }
      await window.malian.launch(instance.id)
      onGoConsole()
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e))
    } finally {
      setBusy(false)
    }
  }

  const handleDownload = async () => {
    if (!selectedVersion) return
    setError('')
    setBusy(true)
    try {
      await window.malian.prepareVersion(selectedVersion)
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e))
    } finally {
      setBusy(false)
    }
  }

  const handleStop = async () => {
    await window.malian.killGame()
  }

  const prepared = selectedInstance ? true : false

  return (
    <div className="relative flex min-h-full flex-col">
      {/* Hero */}
      <div className="relative overflow-hidden border-b border-white/5">
        <div className="absolute inset-0 bg-gradient-to-br from-emerald-600/25 via-[#0b0e14] to-[#0b0e14]" />
        <div className="absolute inset-0 opacity-20" style={{
          backgroundImage: 'radial-gradient(circle at 20% 30%, rgba(16,185,129,0.5) 0, transparent 40%), radial-gradient(circle at 80% 70%, rgba(59,130,246,0.4) 0, transparent 40%)'
        }} />
        <div className="relative px-8 py-10">
          <h1 className="text-3xl font-bold tracking-tight">
            Xin chào{account ? `, ${account.username}` : ''} 👋
          </h1>
          <p className="mt-2 max-w-xl text-sm text-slate-400">
            Malian Launcher v2 — launcher Minecraft tự xây dựng từ đầu. Chọn version, nhấn Play và chơi ngay.
          </p>

          {!account && (
            <button onClick={onGoLogin} className="btn-primary mt-5">
              <User size={18} /> Đăng nhập để chơi
            </button>
          )}
        </div>
      </div>

      <div className="flex-1 space-y-6 px-8 py-6">
        {/* Play card */}
        <div className="card">
          <div className="flex flex-wrap items-end gap-4">
            <div className="min-w-[220px] flex-1">
              <label className="mb-1.5 block text-xs font-medium uppercase tracking-wider text-slate-500">
                Instance
              </label>
              <div className="flex gap-2">
                <select
                  className="input flex-1"
                  value={selectedInstance?.id ?? ''}
                  onChange={(e) => setSelectedInstance(instances.find((i) => i.id === e.target.value) ?? null)}
                >
                  <option value="">— Tạo mới từ version —</option>
                  {instances.map((i) => (
                    <option key={i.id} value={i.id}>
                      {i.name} ({i.versionId})
                    </option>
                  ))}
                </select>
                <button onClick={onGoInstances} className="btn-ghost" title="Quản lý instances">
                  <Plus size={18} />
                </button>
              </div>
            </div>

            <div className="min-w-[220px] flex-1">
              <label className="mb-1.5 block text-xs font-medium uppercase tracking-wider text-slate-500">
                Version
              </label>
              <select
                className="input"
                value={selectedVersion}
                onChange={(e) => setSelectedVersion(e.target.value)}
                disabled={!!selectedInstance}
              >
                {versions.map((v) => (
                  <option key={v.id} value={v.id}>
                    {v.id} {v.type === 'snapshot' ? '(snapshot)' : ''}
                  </option>
                ))}
              </select>
            </div>

            <div className="flex gap-2">
              {launchState.status === 'running' ? (
                <button onClick={handleStop} className="btn-ghost !border-red-500/30 !text-red-300 hover:!bg-red-500/10">
                  <Square size={18} /> Dừng
                </button>
              ) : (
                <button onClick={handlePlay} disabled={busyState || !account} className="btn-primary !px-8 !py-3 text-base">
                  {busyState ? <Loader2 size={20} className="animate-spin" /> : <Play size={20} />}
                  Play
                </button>
              )}
              <button onClick={handleDownload} disabled={busyState || !selectedVersion} className="btn-ghost" title="Tải trước version">
                <Download size={18} />
              </button>
            </div>
          </div>

          {stage && busyState && <div className="mt-3 text-sm text-slate-400">{stage}</div>}

          {progress && busyState && (
            <div className="mt-4">
              <div className="mb-1 flex justify-between text-xs text-slate-400">
                <span className="truncate">{progress.file}</span>
                <span>
                  {progress.percent}% · {formatSpeed(progress.speed)}
                </span>
              </div>
              <div className="h-2 overflow-hidden rounded-full bg-white/10">
                <div className="h-full rounded-full bg-emerald-400 transition-all" style={{ width: `${progress.percent}%` }} />
              </div>
            </div>
          )}

          {launchState.message && (
            <div className={`mt-4 rounded-xl px-4 py-3 text-sm ${launchState.status === 'error' ? 'bg-red-500/10 text-red-300' : 'bg-white/5 text-slate-300'}`}>
              {launchState.message}
            </div>
          )}

          {error && (
            <div className="mt-4 flex items-start gap-2 rounded-xl bg-red-500/10 px-4 py-3 text-sm text-red-300">
              <AlertTriangle size={16} className="mt-0.5 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          {!account && (
            <p className="mt-3 text-xs text-slate-500">Đăng nhập bằng Microsoft hoặc Offline để bắt đầu chơi.</p>
          )}
        </div>

        {/* Quick stats */}
        <div className="grid grid-cols-3 gap-4">
          <div className="card">
            <div className="text-2xl font-bold">{versions.length}</div>
            <div className="text-sm text-slate-500">Versions khả dụng</div>
          </div>
          <div className="card">
            <div className="text-2xl font-bold">{instances.length}</div>
            <div className="text-sm text-slate-500">Instances đã tạo</div>
          </div>
          <div className="card">
            <div className="text-2xl font-bold">{account ? account.username : '—'}</div>
            <div className="text-sm text-slate-500">Người chơi</div>
          </div>
        </div>
      </div>
    </div>
  )
}

function formatSpeed(bps: number): string {
  if (bps <= 0) return '—'
  if (bps < 1024) return `${bps} B/s`
  if (bps < 1024 * 1024) return `${(bps / 1024).toFixed(1)} KB/s`
  return `${(bps / 1024 / 1024).toFixed(1)} MB/s`
}
