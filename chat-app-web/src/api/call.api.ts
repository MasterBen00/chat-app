import { http } from './http'
import type { IceServer } from '@/types'

export const callApi = {
  iceServers: () => http.get<IceServer[]>('/calls/ice-servers').then((r) => r.data),
}
