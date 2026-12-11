import { useEffect, useState } from 'react'
import { AlertTriangle, Check, Copy, ExternalLink, Loader2, LogOut, X } from 'lucide-react'
import type { Account, AuthEvent, DeviceCodeResponse } from '@shared/types'

interface Props {
  accounts: Account[]
  active: Account | null
  onChanged: () => void
  onBack: () => void
}

type Phase = 'idle' | 'device-code' | 'waiting' | 'error'

export default function LoginPage({ accounts, active, onChanged, onBack }: Props) {
  const [phase, setPhase] = useState<Phase>('idle')
  const [deviceCode, setDeviceCode] = useState<DeviceCodeResponse | null>(null)
  const [error, setError] = useState('')
  const [offlineName, setOfflineName] = useState('')
  const [offlineError, setOfflineError] = useState('')
  const [copied, setCopied] = useState(false)

  useEffect(() => {
    const off = window.malian.onAuthEvent((e: AuthEvent) => {
      if (e.type === 'device-code') {
        setDeviceCode(e.data)
        setPhase('device-code')
      } else if (e.type === 'waiting') {
        setPhase('waiting')
      } else if (e.type === 'success') {
        setPhase('idle')
        setDeviceCode(null)
        onChanged()
        onBack()
      } else if (e.type === 'error') {
        setPhase('error')
        setError(e.message)
      } else if (e.type === 'cancelled') {
        setPhase('idle')
        setDeviceCode(null)
      }
    })
    return () => off()
  }, [onChanged, onBack])

  const startMicrosoft = async () => {
    setError('')
    setPhase('waiting')
    await window.malian.loginMicrosoft()
  }

  const cancel = async () => {
    await window.malian.cancelAuth()
    setPhase('idle')
    setDeviceCode(null)
  }

  const copyCode = async () => {
    if (!deviceCode) return
    await navigator.clipboard.writeText(deviceCode.userCode)
    setCopied(true)
    setTimeout(() => setCopied(false), 1500)
  }

  const loginOffline = async () => {
    setOfflineError('')
    try {
      await window.malian.loginOffline(offlineName)
      onChanged()
      onBack()
    } catch (e) {
      setOfflineError(e instanceof Error ? e.message : String(e))
    }
  }

  const switchAccount = async (id: string) => {
    await window.malian.setActiveAccount(id)
    onChanged()
  }

  const remove = async (id: string) => {
    await window.malian.removeAccount(id)
    onChanged()
  }

  return (
    <div className="mx-auto max-w-2xl space-y-6 px-8 py-8">
      <div>
        <h1 className="text-2xl font-bold">Tài khoản</h1>
        <p className="mt-1 text-sm text-slate-400">Đăng nhập bằng Microsoft để chơi online, hoặc dùng Offline cho server tự host.</p>
      </div>

      {/* Microsoft login */}
      <div className="card">
        <h2 className="font-semibold">Microsoft / Xbox</h2>
        <p className="mt-1 text-sm text-slate-400">
          Đăng nhập bằng tài khoản Microsoft sở hữu Minecraft Java Edition.
        </p>

        {phase === 'idle' && (
          <button onClick={startMicrosoft} className="btn-primary mt-4">
            Đăng nhập với Microsoft
          </button>
        )}

        {(phase === 'waiting' || phase === 'device-code') && deviceCode && (
          <div className="mt-4 space-y-4">
            <div className="rounded-xl bg-white/5 p-4">
              <div className="text-sm text-slate-400">Mở trang xác thực và nhập mã:</div>
              <a
                href={deviceCode.verificationUri}
                onClick={(e) => {
                  e.preventDefault()
                  window.malian.openExternal(deviceCode.verificationUri)
                }}
                className="mt-1 inline-flex items-center gap-1 text-emerald-300 hover:underline"
              >
                {deviceCode.verificationUri} <ExternalLink size={14} />
              </a>
              <div className="mt-3 flex items-center gap-3">
                <code className="rounded-lg bg-black/40 px-4 py-2 text-2xl font-bold tracking-[0.3em] text-emerald-300">
                  {deviceCode.userCode}
                </code>
                <button onClick={copyCode} className="btn-ghost !px-3 !py-2">
                  {copied ? <Check size={16} className="text-emerald-300" /> : <Copy size={16} />}
                </button>
              </div>
            </div>
            <div className="flex items-center gap-2 text-sm text-slate-400">
              <Loader2 size={16} className="animate-spin" />
              Đang chờ xác thực trên trình duyệt...
            </div>
            <button onClick={cancel} className="btn-ghost">
              <X size={16} /> Hủy
            </button>
          </div>
        )}

        {phase === 'waiting' && !deviceCode && (
          <div className="mt-4 flex items-center gap-2 text-sm text-slate-400">
            <Loader2 size={16} className="animate-spin" /> Đang kết nối Microsoft...
            <button onClick={cancel} className="btn-ghost ml-2 !px-3 !py-1.5">
              Hủy
            </button>
          </div>
        )}

        {phase === 'error' && (
          <div className="mt-4 flex items-start gap-2 rounded-xl bg-red-500/10 px-4 py-3 text-sm text-red-300">
            <AlertTriangle size={16} className="mt-0.5 shrink-0" />
            <span className="flex-1">{error}</span>
            <button onClick={() => setPhase('idle')} className="text-red-200 hover:text-white">
              <X size={16} />
            </button>
          </div>
        )}
      </div>

      {/* Offline login */}
      <div className="card">
        <h2 className="font-semibold">Offline (không cần Microsoft)</h2>
        <p className="mt-1 text-sm text-slate-400">
          Chỉ chơi được trên server offline / LAN. Không chơi được Hypixel và các server yêu cầu xác thực.
        </p>
        <div className="mt-4 flex gap-2">
          <input
            className="input flex-1"
            placeholder="Tên người chơi (3–16 ký tự)"
            value={offlineName}
            onChange={(e) => setOfflineName(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && loginOffline()}
          />
          <button onClick={loginOffline} className="btn-ghost">
            Đăng nhập Offline
          </button>
        </div>
        {offlineError && <div className="mt-2 text-sm text-red-300">{offlineError}</div>}
      </div>

      {/* Account list */}
      {accounts.length > 0 && (
        <div className="card">
          <h2 className="font-semibold">Tài khoản đã lưu</h2>
          <div className="mt-3 space-y-2">
            {accounts.map((a) => (
              <div
                key={a.id}
                className={`flex items-center gap-3 rounded-xl border px-3 py-2.5 ${
                  active?.id === a.id ? 'border-emerald-400/40 bg-emerald-500/10' : 'border-white/10 bg-white/[0.03]'
                }`}
              >
                <img src={a.avatar} alt="" className="h-9 w-9 rounded-lg" />
                <div className="min-w-0 flex-1">
                  <div className="truncate text-sm font-semibold">{a.username}</div>
                  <div className="text-xs text-slate-500">{a.accountType === 'microsoft' ? 'Microsoft' : 'Offline'}</div>
                </div>
                {active?.id !== a.id && (
                  <button onClick={() => switchAccount(a.id)} className="btn-ghost !px-3 !py-1.5 text-xs">
                    Dùng
                  </button>
                )}
                <button onClick={() => remove(a.id)} className="btn-ghost !px-3 !py-1.5 text-xs !text-red-300">
                  <LogOut size={14} />
                </button>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  )
}
