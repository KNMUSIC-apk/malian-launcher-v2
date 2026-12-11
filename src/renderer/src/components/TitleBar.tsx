import { useEffect, useState } from 'react'
import { Minus, Square, X } from 'lucide-react'

export default function TitleBar() {
  const [maximized, setMaximized] = useState(false)

  useEffect(() => {
    window.malian.isMaximized().then(setMaximized)
  }, [])

  return (
    <div className="drag-region flex h-10 items-center justify-between border-b border-white/5 bg-[#0d1119] px-4 select-none">
      <div className="flex items-center gap-2">
        <div className="flex h-6 w-6 items-center justify-center rounded-md bg-emerald-500 font-bold text-xs text-white">
          M
        </div>
        <span className="text-sm font-semibold tracking-wide">Malian Launcher</span>
        <span className="rounded-full bg-emerald-500/15 px-2 py-0.5 text-[10px] font-medium text-emerald-300">
          v2.0
        </span>
      </div>
      <div className="no-drag flex items-center gap-1">
        <button
          onClick={() => window.malian.minimize()}
          className="flex h-7 w-9 items-center justify-center rounded-md text-slate-400 hover:bg-white/10 hover:text-white"
        >
          <Minus size={14} />
        </button>
        <button
          onClick={async () => {
            await window.malian.maximize()
            setMaximized(await window.malian.isMaximized())
          }}
          className="flex h-7 w-9 items-center justify-center rounded-md text-slate-400 hover:bg-white/10 hover:text-white"
        >
          <Square size={12} />
        </button>
        <button
          onClick={() => window.malian.close()}
          className="flex h-7 w-9 items-center justify-center rounded-md text-slate-400 hover:bg-red-500 hover:text-white"
        >
          <X size={14} />
        </button>
      </div>
    </div>
  )
}
