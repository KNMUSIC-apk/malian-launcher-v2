import { useEffect, useState } from 'react'
import { Gamepad2, LayoutGrid, Settings as SettingsIcon, Terminal, User } from 'lucide-react'
import type { Account, Instance, LaunchState, Settings } from '@shared/types'
import TitleBar from './components/TitleBar'
import Sidebar from './components/Sidebar'
import HomePage from './pages/HomePage'
import LoginPage from './pages/LoginPage'
import InstancesPage from './pages/InstancesPage'
import SettingsPage from './pages/SettingsPage'
import ConsolePage from './pages/ConsolePage'

export type Page = 'home' | 'login' | 'instances' | 'settings' | 'console'

export default function App() {
  const [page, setPage] = useState<Page>('home')
  const [account, setAccount] = useState<Account | null>(null)
  const [accounts, setAccounts] = useState<Account[]>([])
  const [instances, setInstances] = useState<Instance[]>([])
  const [settings, setSettings] = useState<Settings | null>(null)
  const [launchState, setLaunchState] = useState<LaunchState>({ status: 'idle', message: '' })
  const [gameRunning, setGameRunning] = useState(false)

  const refresh = async () => {
    const [acc, list, inst, s] = await Promise.all([
      window.malian.getActiveAccount(),
      window.malian.getAccounts(),
      window.malian.getInstances(),
      window.malian.getSettings()
    ])
    setAccount(acc)
    setAccounts(list)
    setInstances(inst)
    setSettings(s)
  }

  useEffect(() => {
    refresh()
    const offState = window.malian.onLaunchState((s) => {
      setLaunchState(s)
      if (s.status === 'running') setGameRunning(true)
      if (s.status === 'idle') setGameRunning(false)
    })
    window.malian.isGameRunning().then(setGameRunning)
    return () => offState()
  }, [])

  if (!settings) {
    return (
      <div className="flex h-full items-center justify-center">
        <div className="h-8 w-8 animate-spin rounded-full border-2 border-emerald-400 border-t-transparent" />
      </div>
    )
  }

  return (
    <div className="flex h-full flex-col">
      <TitleBar />
      <div className="flex flex-1 overflow-hidden">
        <Sidebar
          page={page}
          setPage={setPage}
          account={account}
          gameRunning={gameRunning}
          launchState={launchState}
        />
        <main className="flex-1 overflow-y-auto">
          {page === 'home' && (
            <HomePage
              account={account}
              instances={instances}
              launchState={launchState}
              onGoLogin={() => setPage('login')}
              onGoInstances={() => setPage('instances')}
              onGoConsole={() => setPage('console')}
              refresh={refresh}
            />
          )}
          {page === 'login' && (
            <LoginPage
              accounts={accounts}
              active={account}
              onChanged={refresh}
              onBack={() => setPage('home')}
            />
          )}
          {page === 'instances' && (
            <InstancesPage instances={instances} onChanged={refresh} />
          )}
          {page === 'settings' && (
            <SettingsPage settings={settings} onChanged={refresh} />
          )}
          {page === 'console' && <ConsolePage />}
        </main>
      </div>
    </div>
  )
}

export const NAV = [
  { id: 'home' as Page, label: 'Trang chủ', icon: Gamepad2 },
  { id: 'instances' as Page, label: 'Instances', icon: LayoutGrid },
  { id: 'login' as Page, label: 'Tài khoản', icon: User },
  { id: 'console' as Page, label: 'Console', icon: Terminal },
  { id: 'settings' as Page, label: 'Cài đặt', icon: SettingsIcon }
]
