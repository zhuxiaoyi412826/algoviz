import request from './request'

/** 分页查询金币购买记录（支持关键词搜索） */
export function getCoinPurchases(params?: { keyword?: string; page?: number; pageSize?: number }) {
  return request.get('/coin/admin/purchases', { params })
}

/** 获取金币系统统计 */
export function getCoinStats() {
  return request.get('/coin/admin/stats')
}

/** 获取所有金币商品 */
export function getCoinProducts() {
  return request.get('/coin/admin/products')
}

/** 新增金币商品 */
export function createCoinProduct(data: any) {
  return request.post('/coin/admin/products', data)
}

/** 编辑金币商品 */
export function updateCoinProduct(productId: string, data: any) {
  return request.put(`/coin/admin/products/${productId}`, data)
}

/** 删除金币商品 */
export function deleteCoinProduct(productId: string) {
  return request.delete(`/coin/admin/products/${productId}`)
}

/** 分页查询金币流水（用户/业务类型/关键字/时间范围筛选） */
export function getCoinTransactions(params?: {
  userId?: number
  bizType?: string
  keyword?: string
  startDate?: string
  endDate?: string
  page?: number
  pageSize?: number
}) {
  return request.get('/coin/admin/transactions', { params })
}

/** 获取金币流水的业务类型列表 */
export function getCoinBizTypes() {
  return request.get('/coin/admin/transactions/biz-types')
}

/** 分页查询打赏记录 */
export function getCoinTransfers(params?: { keyword?: string; page?: number; pageSize?: number }) {
  return request.get('/coin/admin/transfers', { params })
}

/** 人工发放或扣减金币（正数发放、负数扣减） */
export function adjustUserCoins(data: { userId: number; amount: number; remark?: string }) {
  return request.post('/coin/admin/adjust', data)
}

/** 搜索用户（人工调整金币时选择用户） */
export function searchCoinUsers(params?: { keyword?: string; page?: number; pageSize?: number }) {
  return request.get('/coin/admin/users', { params })
}

/** 查询金币奖励规则 */
export function getCoinRules() {
  return request.get('/coin/admin/rules')
}

/** 保存金币奖励规则 */
export function updateCoinRules(data: Record<string, any>) {
  return request.put('/coin/admin/rules', data)
}
