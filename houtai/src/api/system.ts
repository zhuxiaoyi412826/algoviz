import request from './request'
import type {
  User,
  LoginLog,
  OperationLog,
  SystemConfig,
  AIServiceConfig,
  AIServiceConfigPayload,
  AIServiceConfigTestPayload,
  Changelog
} from '@/types'

export const changelogApi = {
  getPage: (params: {
    page?: number
    pageSize?: number
    type?: string
    status?: number
    version?: string
  }) =>
    request.get<{ list: Changelog[]; total: number }>('/changelog', { params }),

  getDetail: (id: number) =>
    request.get<Changelog>(`/changelog/${id}`),

  create: (data: Partial<Changelog>) =>
    request.post<Changelog>('/changelog', data),

  update: (id: number, data: Partial<Changelog>) =>
    request.put<Changelog>(`/changelog/${id}`, data),

  remove: (id: number) =>
    request.delete<void>(`/changelog/${id}`)
}

export const adminApi = {
  getList: (params?: any) =>
    request.get<{ list: User[]; total: number }>('/system/admin', { params }),

  create: (data: Partial<User>) =>
    request.post<User>('/system/admin', data),

  update: (id: string, data: Partial<User>) =>
    request.put<User>(`/system/admin/${id}`, data),

  delete: (id: string) =>
    request.delete<void>(`/system/admin/${id}`),

  resetPassword: (id: string) =>
    request.post<void>(`/system/admin/${id}/reset-password`),

  changeStatus: (id: string, status: string) =>
    request.put<void>(`/system/admin/${id}/status`, { status })
}

export const loginLogApi = {
  getList: (params?: any) =>
    request.get<{ list: LoginLog[]; total: number }>('/system/login-log', { params }),

  getStats: () =>
    request.get<{ todayCount: number; weekCount: number; failCount: number }>('/system/login-log/stats')
}

export const operationLogApi = {
  getList: (params?: any) =>
    request.get<{ list: OperationLog[]; total: number }>('/system/operation-log', { params }),

  getOperators: () =>
    request.get<string[]>('/system/operation-log/operators'),

  getDetail: (id: string) =>
    request.get<OperationLog>(`/system/operation-log/${id}`),

  export: (params: any) =>
    request.get<Blob>('/system/operation-log/export', { params, responseType: 'blob' })
}

export const systemConfigApi = {
  getAll: () =>
    request.get<SystemConfig[]>('/system/config'),

  update: (data: Record<string, any>) =>
    request.put<void>('/system/config', data),

  uploadLogo: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return request.post<{ downloadUrl?: string; fileName?: string }>('/file/upload', form, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  }
}

export const aiServiceConfigApi = {
  getList: () =>
    request.get<AIServiceConfig[]>('/system/ai-config'),

  create: (data: AIServiceConfigPayload) =>
    request.post<AIServiceConfig>('/system/ai-config', data),

  update: (id: string, data: AIServiceConfigPayload) =>
    request.put<AIServiceConfig>(`/system/ai-config/${id}`, data),

  delete: (id: string) =>
    request.delete<void>(`/system/ai-config/${id}`),

  activate: (id: string) =>
    request.put<void>(`/system/ai-config/${id}/activate`),

  test: (data: AIServiceConfigTestPayload) =>
    request.post<void>('/system/ai-config/test', data, {
      timeout: data.requestTimeout + 5000
    })
}
