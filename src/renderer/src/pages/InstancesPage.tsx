import { useEffect, useState } from 'react'
import { Download, Loader2, Play, Plus, Trash2 } from 'lucide-react'
import type { DownloadProgress, Instance, VersionEntry } from '@shared/types'

interface Props {
  instances: Instance[]
  onChanged: () => void
}

export default function InstancesPage({ instances, onChanged }: Props) {
  const [versions, setVersions] = useState<VersionEntry[]>([])
  const [showCreate, setShowCreate] = useState(false)
  const [name, setName] = useState('')
  const [versionId, setVersionId] = useState('')
  const [editing, setEditing] = useState<Instance | null>(null)
  const [progress, setProgress] = useState<DownloadProgress | null>(null)
  const [stage, setStage] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    window.malian.fetchVersions().then((v) => {
      setVersions(v)
      const latest = v.find((x) => x.type === 'release')
      if (latest && !versionId) setVersionId(latest.id)
    })
    const off1 = window.malian.onDownloadProgress(setProgress)
    const off2 = window.malian.onPrepareStage(setStage)
    return () => {
      off1()
      off2()
    }
  }, [])

  const create = async () => {
    if (!versionId) return
    const instance: Instance = {
      id: crypto.randomUUID(),
      name: name.trim() || `Minecraft ${versionId}`,
      versionId,
      maxMemory: 4096,
      minMemory: 512,
      createdAt: Date.now()
    }
    await window.malian.saveInstance(instance)
    setName('')
    setShowCreate(false)
    onChanged()
  }

  const remove = async (id: string) => {
    if (!confirm('Xóa instance này?')) return
    await window.malian.deleteInstance(id)
    onChanged()
  }

  const play = async (instance: Instance) => {
    setError('')
    setBusy(true)
    try {
      await window.malian.launch(instance.id)
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e))
    } finally {
      setBusy(false)
    }
  }

  const download = async (instance: Instance) => {
    setError('')
    setBusy(true)
    try {
      await window.malian.prepareVersion(instance.versionId)
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e))
    } finally {
      setBusy(false)
    }
  }

  const saveEdit = async () => {
    if (!editing) return
    await window.malian.saveInstance(editing)
    setEditing(null)
    onChanged()
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6 px-8 py-8">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold">Instances</h1>
          <p className="mt-1 text-sm text-slate-400">Mỗi instance là một cấu hình chơi riêng (version + RAM + tùy chỉnh).</p>
        </div>
        <button onClick={() => setShowCreate(!showCreate)} className="btn-primary">
          <Plus size={18} /> Tạo mới
        </button>
      </div>

      {showCreate && (
        <div className="card space-y-3">
          <input className="input" placeholder="Tên instance" value={name} onChange={(e) => setName(e.target.value)} />
          <select className="input" value={versionId} onChange={(e) => setVersionId(e.target.value)}>
            {versions.map((v) => (
              <option key={v.id} value={v.id}>
                {v.id} {v.type === 'snapshot' ? '(snapshot)' : ''}
              </option>
            ))}
          </select>
          <div className="flex gap-2">
            <button onClick={create} className="btn-primary">
              Tạo
            </button>
            <button onClick={() => setShowCreate(false)} className="btn-ghost">
              Hủy
            </button>
          </div>
        </div>
      )}

      {busy && (
        <div className="card">
          <div className="flex items-center gap-2 text-sm text-slate-300">
            <Loader2 size={16} className="animate-spin" /> {stage}
          </div>
          {progress && (
            <div className="mt-3">
              <div className="mb-1 flex justify-between text-xs text-slate-400">
                <span className="truncate">{progress.file}</span>
                <span>{progress.percent}%</span>
              </div>
              <div className="h-2 overflow-hidden rounded-full bg-white/10">
                <div className="h-full rounded-full bg-emerald-400" style={{ width: `${progress.percent}%` }} />
              </div>
            </div>
          )}
        </div>
      )}

      {error && <div className="rounded-xl bg-red-500/10 px-4 py-3 text-sm text-red-300">{error}</div>}

      <div className="grid gap-4 sm:grid-cols-2">
        {instances.map((inst) => (
          <div key={inst.id} className="card">
            <div className="flex items-start justify-between gap-3">
              <div>
                <div className="font-semibold">{inst.name}</div>
                <div className="mt-0.5 text-xs text-slate-500">
                  {inst.versionId} · {inst.maxMemory} MB RAM
                </div>
              </div>
              <button onClick={() => remove(inst.id)} className="text-slate-500 hover:text-red-300">
                <Trash2 size={16} />
              </button>
            </div>
            <div className="mt-4 flex gap-2">
              <button onClick={() => play(inst)} disabled={busy} className="btn-primary flex-1 !py-2">
                <Play size={16} /> Play
              </button>
              <button onClick={() => download(inst)} disabled={busy} className="btn-ghost !py-2" title="Tải game">
                <Download size={16} />
              </button>
              <button onClick={() => setEditing(inst)} className="btn-ghost !py-2">
                Sửa
              </button>
            </div>
          </div>
        ))}
        {instances.length === 0 && (
          <div className="card col-span-2 text-center text-sm text-slate-500">
            Chưa có instance nào. Tạo mới để bắt đầu.
          </div>
        )}
      </div>

      {editing && (
        <div className="card space-y-3">
          <h3 className="font-semibold">Chỉnh sửa: {editing.name}</h3>
          <input className="input" value={editing.name} onChange={(e) => setEditing({ ...editing, name: e.target.value })} />
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs text-slate-500">RAM tối đa (MB)</label>
              <input
                className="input"
                type="number"
                value={editing.maxMemory}
                onChange={(e) => setEditing({ ...editing, maxMemory: Number(e.target.value) })}
              />
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-500">RAM tối thiểu (MB)</label>
              <input
                className="input"
                type="number"
                value={editing.minMemory}
                onChange={(e) => setEditing({ ...editing, minMemory: Number(e.target.value) })}
              />
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-500">Độ phân giải rộng</label>
              <input
                className="input"
                type="number"
                value={editing.width ?? 854}
                onChange={(e) => setEditing({ ...editing, width: Number(e.target.value) })}
              />
            </div>
            <div>
              <label className="mb-1 block text-xs text-slate-500">Độ phân giải cao</label>
              <input
                className="input"
                type="number"
                value={editing.height ?? 480}
                onChange={(e) => setEditing({ ...editing, height: Number(e.target.value) })}
              />
            </div>
          </div>
          <div>
            <label className="mb-1 block text-xs text-slate-500">JVM args tùy chỉnh</label>
            <input
              className="input"
              placeholder="-XX:+UseZGC"
              value={editing.jvmArgs ?? ''}
              onChange={(e) => setEditing({ ...editing, jvmArgs: e.target.value })}
            />
          </div>
          <div>
            <label className="mb-1 block text-xs text-slate-500">Game args tùy chỉnh</label>
            <input
              className="input"
              placeholder="--server localhost --port 25565"
              value={editing.gameArgs ?? ''}
              onChange={(e) => setEditing({ ...editing, gameArgs: e.target.value })}
            />
          </div>
          <label className="flex items-center gap-2 text-sm text-slate-300">
            <input
              type="checkbox"
              checked={editing.fullscreen ?? false}
              onChange={(e) => setEditing({ ...editing, fullscreen: e.target.checked })}
              className="h-4 w-4 accent-emerald-500"
            />
            Toàn màn hình khi khởi động
          </label>
          <div className="flex gap-2">
            <button onClick={saveEdit} className="btn-primary">
              Lưu
            </button>
            <button onClick={() => setEditing(null)} className="btn-ghost">
              Hủy
            </button>
          </div>
        </div>
      )}
    </div>
  )
}
