import http from '@/api/http'
import type { ApiResponse } from '@/types/common'
import type { LoginResponse, UserInfoResponse } from '@/types/system'

export interface LoginRequest {
  username: string
  password: string
}

export function login(payload: LoginRequest) {
  return http.post<unknown, ApiResponse<LoginResponse>>('/api/auth/login', payload)
}

export function register(payload: LoginRequest & { realName: string }) {
  return http.post<unknown, ApiResponse<null>>('/api/auth/register', payload)
}

export function logout() {
  return http.post<unknown, ApiResponse<null>>('/api/auth/logout')
}

export function getUserInfo() {
  return http.get<unknown, ApiResponse<UserInfoResponse>>('/api/auth/user-info')
}
