import http from '@/api/http'
import type { ApiResponse, PageResult } from '@/types/common'
import type { Customer, CustomerQuery } from '@/types/customer'

export function getCustomers(params?: CustomerQuery) {
  return http.get<unknown, ApiResponse<PageResult<Customer>>>('/api/customers', { params })
}

export function getCustomer(customerId: number) {
  return http.get<unknown, ApiResponse<Customer>>(`/api/customers/${customerId}`)
}

export function createCustomer(data: Partial<Customer>) {
  return http.post<unknown, ApiResponse<number>>('/api/customers', data)
}

