import http from '@/api/http'
import type { ApiResponse } from '@/types/common'

export interface PersonalProfile {
  userId: number
  username: string
  roles: string[]
  displayName: string
  bio: string
  risk: string
  target: string
  maxDD: string
  interest: string
  focus: string
  tickers: string
  scope: string
  range: string
  density: string
}

type ProfileChanges = Partial<Omit<PersonalProfile, 'userId' | 'username' | 'roles'>>

export async function loadProfile() {
  return (await http.get<unknown, ApiResponse<PersonalProfile>>('/api/me')).data
}

export async function updateProfile(changes: ProfileChanges) {
  return (await http.patch<unknown, ApiResponse<PersonalProfile>>('/api/me', changes)).data
}

export function changePassword(oldPassword: string, newPassword: string) {
  return http.post<unknown, ApiResponse<null>>('/api/me/password', { oldPassword, newPassword })
}
