import type { MalianApi } from '../../preload/index'

declare global {
  interface Window {
    malian: MalianApi
  }
}

export {}
