import { useEffect, useRef, useState } from 'react'
import { Send, Square, Trash2 } from 'lucide-react'

export default function ConsolePage() {
  const [lines, setLines] = useState<string[]>([])
  const [input, setInput] = useState('')
  const [running, setRunning] = useState(false)
  const bottomRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    const off = window.malian.onGameLog((line) => {
      setLines((prev) => [...prev.slice(-500), line])
    })
    window.malian.isGameRunning().then(setRunning)
    const offState = window.malian.onLaunchState((s) => {
      if (s.status === 'running') setRunning(true)
      if (s.status === 'idle') setRunning(false)
    })
    return () => {
      off()
      offState()
    }
  }, [])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [lines])

  const send = async () => {
    if (!input.trim()) return
    await window.malian.sendGameInput(input)
    setInput('')
  }

  const stop = async () => {
    await window.malian.killGame()
    setRunning(false)
  }

  return (
    <div className="flex h-full flex-col px-8 py-6">
      <div className="mb-4 flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold">Console</h1>
          <p className="mt-1 text-sm text-slate-400">
            {running ? 'Game đang chạy — log trực tiếp từ Minecraft.' : 'Chưa có game đang chạy.'}
          </p>
        </div>
        <div className="flex gap-2">
          <button onClick={() => setLines([])} className="btn-ghost">
            <Trash2 size={16} /> Xóa
          </button>
          {running && (
            <button onClick={stop} className="btn-ghost !border-red-500/30 !text-red-300">
              <Square size={16} /> Dừng game
            </button>
          )}
        </div>
      </div>

      <div className="flex-1 overflow-y-auto rounded-2xl border border-white/10 bg-black/40 p-4 font-mono text-xs leading-relaxed">
        {lines.length === 0 ? (
          <div className="text-slate-600">// Log game sẽ hiện ở đây khi bạn nhấn Play</div>
        ) : (
          lines.map((line, i) => (
            <div key={i} className="whitespace-pre-wrap break-words text-slate-300">
              {line}
            </div>
          ))
        )}
        <div ref={bottomRef} />
      </div>

      <div className="mt-3 flex gap-2">
        <input
          className="input flex-1 font-mono"
          placeholder="Nhập lệnh game (ví dụ: /gamemode creative)..."
          value={input}
          onChange={(e) => setInput(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && send()}
          disabled={!running}
        />
        <button onClick={send} disabled={!running} className="btn-primary">
          <Send size={16} /> Gửi
        </button>
      </div>
    </div>
  )
}
