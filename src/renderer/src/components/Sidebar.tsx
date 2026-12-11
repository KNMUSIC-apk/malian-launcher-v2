import { Loader2, Play } from 'lucide-react'
import type { Account, LaunchState } from '@shared/types'
import type { Page } from '../App'
import { NAV } from '../App'

interface Props {
  page: Page
  setPage: (p: Page) => void
  account: Account | null
  gameRunning: boolean
  launchState: LaunchState
}

export default function Sidebar({ page, setPage, account, gameRunning, launchState }: Props) {
  return (
    <aside className="flex w-60 shrink-0 flex-col border-r border-white/5 bg-[#0d1119]">
      <div className="flex-1 space-y-1 p-3">
        {NAV.map((item) => {
          const active = page === item.id
          const Icon = item.icon
          return (
            <button
              key={item.id}
              onClick={() => setPage(item.id)}
              className={`flex w-full items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                active
                  ? 'bg-emerald-500/15 text-emerald-300'
                  : 'text-slate-400 hover:bg-white/5 hover:text-slate-200'
              }`}
            >
              <Icon size={18} />
              {item.label}
              {item.id === 'console' && gameRunning && (
                <span className="ml-auto flex h-2 w-2">
                  <span className="absolute h-2 w-2 animate-ping rounded-full bg-emerald-400 opacity-75" />
                  <span className="h-2 w-2 rounded-full bg-emerald-400" />
                </span>
              )}
            </button>
          )
        })}
      </div>

      <div className="border-t border-white/5 p-3">
        {gameRunning ? (
          <div className="flex items-center gap-2 rounded-xl bg-emerald-500/10 px-3 py-2.5 text-sm text-emerald-300">
            <Play size={16} className="animate-pulse" />
            Game đang chạy
          </div>
        ) : launchState.status !== 'idle' && launchState.status !== 'error' ? (
          <div className="flex items-center gap-2 rounded-xl bg-white/5 px-3 py-2.5 text-sm text-slate-300">
            <Loader2 size={16} className="animate-spin" />
            <span className="truncate">{launchState.message}</span>
          </div>
        ) : null}

        <button
          onClick={() => setPage('login')}
          className="mt-2 flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-left transition hover:bg-white/5"
        >
          {account ? (
            <>
              <img src={account.avatar} alt="" className="h-9 w-9 rounded-lg" />
              <div className="min-w-0 flex-1">
                <div className="truncate text-sm font-semibold">{account.username}</div>
                <div className="text-xs text-slate-500">
                  {account.accountType === 'microsoft' ? 'Microsoft' : 'Offline'}
                </div>
              </div>
            </>
          ) : (
            <>
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-white/10 text-slate-400">
                ?
              </div>
              <div>
                <div className="text-sm font-medium text-slate-300">Chưa đăng nhập</div>
                <div className="text-xs text-slate-500">Nhấn để đăng nhập</div>
              </div>
            </>
          )}
        </button>
      </div>
    </aside>
  )
}
