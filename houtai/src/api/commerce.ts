import request from './request'

export interface MembershipPlan {
  id?: number
  code: string
  name: string
  durationDays: number
  priceCash: number
  priceCoin: number
  description: string
  status: string
  createdAt?: string
  updatedAt?: string
}

export interface CommerceOrder {
  id: number
  orderId: string
  userId: number
  itemType: string
  itemId: string
  itemName: string
  originalAmount: number
  promotionAmount: number
  couponAmount: number
  payAmount: number
  coinAmount: number
  promotionId?: number
  userCouponId?: number
  groupId?: number
  paymentMethod: string
  status: string
  expiresAt?: string
  paidAt?: string
  refundAmount?: number
  refundedAt?: string
  createdAt?: string
  updatedAt?: string
}

export interface CommerceInvoice {
  id: number
  invoiceNo: string
  orderId: string
  userId: number
  title: string
  taxNo?: string
  invoiceType: string
  amount: number
  email: string
  status: string
  fileUrl?: string
  rejectReason?: string
  appliedAt?: string
  handledAt?: string
}

const BASE_URL = '/admin/commerce'

export const commerceApi = {
  plans: () => request.get(`${BASE_URL}/plans`),
  createPlan: (data: MembershipPlan) => request.post(`${BASE_URL}/plans`, data),
  updatePlan: (id: number, data: MembershipPlan) => request.put(`${BASE_URL}/plans/${id}`, data),

  coupons: () => request.get(`${BASE_URL}/coupons`),
  createCoupon: (data: any) => request.post(`${BASE_URL}/coupons`, data),
  updateCoupon: (id: number, data: any) => request.put(`${BASE_URL}/coupons/${id}`, data),

  promotions: () => request.get(`${BASE_URL}/promotions`),
  createPromotion: (data: any) => request.post(`${BASE_URL}/promotions`, data),
  updatePromotion: (id: number, data: any) => request.put(`${BASE_URL}/promotions/${id}`, data),

  groups: () => request.get(`${BASE_URL}/groups`),
  groupMembers: (id: number) => request.get(`${BASE_URL}/groups/${id}/members`),

  orders: (params: { page: number; size: number }) => request.get(`${BASE_URL}/orders`, { params }),
  refundOrder: (orderId: string, reason: string) =>
    request.post(`${BASE_URL}/orders/${orderId}/refund`, { reason }),

  invoices: () => request.get(`${BASE_URL}/invoices`),
  handleInvoice: (id: number, data: { status: 'ISSUED' | 'REJECTED'; fileUrl?: string; rejectReason?: string }) =>
    request.put(`${BASE_URL}/invoices/${id}`, data),

  reconcile: (params: { start: string; end: string }) => request.get(`${BASE_URL}/reconcile`, { params }),
  exportReconcile: (params: { start: string; end: string }) =>
    request.get<Blob>(`${BASE_URL}/reconcile/export`, { params, responseType: 'blob' })
}
