import { useEffect, useState } from 'react'
import { FolderOpen, Loader2, RefreshCw } from 'lucide-react'
import type { JavaInfo, Settings } from '@shared/types'

interface Props {
  settings: Settings
  onChanged: () => void
}

export default function SettingsPage({ settings, onChanged }: Props) {
  const [form, setForm] = useState<Settings>(settings)
  const [javas, setJavas] = useState<JavaInfo[]>([])
  const [scanning, setScanning] = useState(false)
  const [saved, setSaved] = useState(false)

  useEffect(() => {
    setForm(settings)
  }, [settings])

  const scanJava = async () => {
    setScanning(true)
    try {
      const list = await window.malian.detectJava()
      setJavas(list)
    } finally {
      setScanning(false)
    }
  }

  useEffect(() => {
    scanJava()
  }, [])

  const save = async () => {
    await window.malian.setSettings(form)
    setSaved(true)
    setTimeout(() => setSaved(false), 1500)
    onChanged()
  }

  const pickDir = async () => {
    const dir = await window.malian.pickDirectory()
    if (dir) setForm({ ...form, gameDir: dir })
  }

  const pickJava = async () => {
    const file = await window.malian.pickJavaFile()
    if (file) setForm({ ...form, javaPath: file })
  }

  return (
    <div className="mx-auto max-w-2xl space-y-6 px-8 py-8">
      <div>
        <h1 className="text-2xl font-bold">Cài đặt</h1>
        <p className="mt-1 text-sm text-slate-400">Cấu hình thư mục game, Java và hiệu năng.</p>
      </div>

      <div className="card space-y-4">
        <div>
          <label className="mb-1 block text-xs font-medium uppercase tracking-wider text-slate-500">Thư mục game</label>
          <div className="flex gap-2">
            <input className="input flex-1" value={form.gameDir} onChange={(e) => setForm({ ...form, gameDir: e.target.value })} />
            <button onClick={pickDir} className="btn-ghost">
              <FolderOpen size={16} />
            </button>
          </div>
          <button onClick={() => window.malian.openGameDir()} className="mt-1.5 text-xs text-emerald-300 hover:underline">
            Mở thư mục trong Explorer
          </button>
        </div>

        <div>
          <label className="mb-1 block text-xs font-medium uppercase tracking-wider text-slate-500">Java</label>
          <div className="flex gap-2">
            <input
              className="input flex-1"
              placeholder="Để trống = tự động phát hiện"
              value={form.javaPath}
              onChange={(e) => setForm({ ...form, javaPath: e.target.value })}
            />
            <button onClick={pickJava} className="btn-ghost">
              Chọn file
            </button>
            <button onClick={scanJava} className="btn-ghost" disabled={scanning}>
              {scanning ? <Loader2 size={16} className="animate-spin" /> : <RefreshCw size={16} />}
            </button>
          </div>
          {javas.length > 0 && (
            <div className="mt-2 space-y-1">
              {javas.map((j) => (
                <button
                  key={j.path}
                  onClick={() => setForm({ ...form, javaPath: j.path })}
                  className={`flex w-full items-center justify-between rounded-lg border px-3 py-2 text-left text-sm transition ${
                    form.javaPath === j.path ? 'border-emerald-400/50 bg-emerald-500/10' : 'border-white/10 bg-white/[0.03] hover:bg-white/5'
                  }`}
                >
                  <span className="truncate">{j.path}</span>
                  <span className="ml-2 shrink-0 rounded-full bg-white/10 px-2 py-0.5 text-xs">Java {j.version}</span>
                </button>
              ))}
            </div>
          )}
          {javas.length === 0 && !scanning && (
            <p className="mt-2 text-xs text-amber-300">
              Không tìm thấy Java. Hãy cài Java 17+ (cho Minecraft 1.18+) hoặc Java 21 (cho 1.20.5+) rồi nhấn quét lại.
            </p>
          )}
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className="mb-1 block text-xs font-medium uppercase tracking-wider text-slate-500">RAM tối đa (MB)</label>
            <input className="input" type="number" value={form.defaultMaxMemory} onChange={(e) => setForm({ ...form, defaultMaxMemory: Number(e.target.value) })} />
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium uppercase tracking-wider text-slate-500">RAM tối thiểu (MB)</label>
            <input className="input" type="number" value={form.defaultMinMemory} onChange={(e) => setForm({ ...form, defaultMinMemory: Number(e.target.value) })} />
          </div>
        </div>

        <label className="flex items-center gap-2 text-sm text-slate-300">
          <input type="checkbox" checked={form.closeOnLaunch} onChange={(e) => setForm({ ...form, closeOnLaunch: e.target.checked })} className="h-4 w-4 accent-emerald-500" />
          Đóng launcher khi vào game
        </label>
        <label className="flex items-center gap-2 text-sm text-slate-300">
          <input type="checkbox" checked={form.showConsole} onChange={(e) => setForm({ ...form, showConsole: e.target.checked })} className="h-4 w-4 accent-emerald-500" />
          Hiện console game
        </label>

        <button onClick={save} className="btn-primary">
          {saved ? 'Đã lưu ✓' : 'Lưu cài đặt'}
        </button>
      </div>

      <div className="card">
        <h3 className="font-semibold">Về Malian Launcher</h3>
        <p className="mt-1 text-sm text-slate-400">
          Phiên bản 2.0.0 — xây dựng hoàn toàn mới từ đầu, không dựa trên cấu trúc của bất kỳ launcher nào khác.
          Dữ liệu game được tải trực tiếp từ máy chủ chính thức của Mojang.
        </p>
      </div>
    </div>
  )
}
