import request from './request'

export interface AiUsageSummary {
  calls: number
  promptTokens: number
  completionTokens: number
  totalTokens: number
  failedCalls: number
  todayCalls: number
  todayTokens: number
}

export const aiUsageApi = {
  summary: (params?: any) =>
    request.get<AiUsageSummary>('/admin/ai-usage/summary', { params }),

  byUser: (params?: any) =>
    request.get<{ list: any[]; total: number }>('/admin/ai-usage/by-user', { params }),

  byModel: (params?: any) =>
    request.get<any[]>('/admin/ai-usage/by-model', { params }),

  logs: (params?: any) =>
    request.get<{ list: any[]; total: number }>('/admin/ai-usage/logs', { params }),

  changeUserStatus: (id: number, status: number) =>
    request.put<void>(`/admin/ai-usage/user/${id}/status`, { status })
}
