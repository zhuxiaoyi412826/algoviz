<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import dayjs from 'dayjs'
import { commerceApi } from '@/api/commerce'
import type { CommerceInvoice, CommerceOrder, MembershipPlan } from '@/api/commerce'

type TabName = 'plans' | 'coupons' | 'promotions' | 'groups' | 'orders' | 'invoices' | 'reconcile'
type TagType = 'primary' | 'success' | 'warning' | 'info' | 'danger'

const activeTab = ref<TabName>('plans')
const route = useRoute()
const tabNames: TabName[] = ['plans', 'coupons', 'promotions', 'groups', 'orders', 'invoices', 'reconcile']
const loading = reactive<Record<TabName, boolean>>({
  plans: false,
  coupons: false,
  promotions: false,
  groups: false,
  orders: false,
  invoices: false,
  reconcile: false
})
const activeLoading = computed(() => loading[activeTab.value])

const plans = ref<MembershipPlan[]>([])
const coupons = ref<any[]>([])
const promotions = ref<any[]>([])
const groups = ref<any[]>([])
const orders = ref<CommerceOrder[]>([])
const invoices = ref<CommerceInvoice[]>([])
const orderPage = ref(1)
const orderSize = 50

const saving = ref(false)
const planDialogVisible = ref(false)
const couponDialogVisible = ref(false)
const promotionDialogVisible = ref(false)

const planForm = reactive<MembershipPlan>({
  code: '', name: '', durationDays: 30, priceCash: 0, priceCoin: 0, description: '', status: 'ACTIVE'
})
const couponForm = reactive<any>({})
const promotionForm = reactive<any>({})

const membersVisible = ref(false)
const membersLoading = ref(false)
const currentGroup = ref<any>(null)
const groupMembers = ref<any[]>([])

const refundVisible = ref(false)
const currentOrder = ref<CommerceOrder | null>(null)
const refundReason = ref('管理员全额退款')

const invoiceVisible = ref(false)
const currentInvoice = ref<CommerceInvoice | null>(null)
const invoiceAction = ref<'ISSUED' | 'REJECTED'>('ISSUED')
const invoiceForm = reactive({ fileUrl: '', rejectReason: '' })
const invoiceDialogTitle = computed(() => invoiceAction.value === 'ISSUED' ? '开具发票' : '驳回发票申请')

const reconcileRange = ref<[string, string]>([
  dayjs().subtract(6, 'day').format('YYYY-MM-DD'),
  dayjs().format('YYYY-MM-DD')
])
const reconcileReport = ref<any>(null)
const exporting = ref(false)
const reconcileSummary = computed(() => reconcileReport.value?.summary || {})
const reconcileDifferences = computed(() => reconcileReport.value?.differences || [])
const reconcileOrders = computed(() => reconcileReport.value?.orders || [])
const differenceAmount = computed(() => reconcileDifferences.value.reduce((total: number, row: any) => {
  return total + Number(mapValue(row, 'commerceAmount') || 0) - Number(mapValue(row, 'legacyAmount') || 0)
}, 0))

function mapValue(row: any, key: string) {
  if (!row || !key) return undefined
  if (row[key] !== undefined && row[key] !== null) return row[key]
  const actualKey = Object.keys(row).find(item => item.toLowerCase() === key.toLowerCase())
  return actualKey ? row[actualKey] : undefined
}

function field(row: any, camelKey: string, snakeKey: string) {
  return mapValue(row, camelKey) ?? mapValue(row, snakeKey)
}

function formatMoney(value: any) {
  return (Number(value || 0) / 100).toFixed(2)
}

function formatDateTime(value: any) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 19)
}

function toDateTimeLocal(value: any) {
  return value ? String(value).replace(' ', 'T').slice(0, 16) : ''
}

function toBackendDateTime(value: string) {
  return value.length === 16 ? `${value}:00` : value
}

function defaultPeriod(days = 7) {
  return {
    startsAt: dayjs().format('YYYY-MM-DDTHH:mm'),
    endsAt: dayjs().add(days, 'day').format('YYYY-MM-DDTHH:mm')
  }
}

function validPeriod(form: any) {
  if (!form.startsAt || !form.endsAt) {
    ElMessage.warning('请设置活动有效期')
    return false
  }
  if (!dayjs(form.endsAt).isAfter(dayjs(form.startsAt))) {
    ElMessage.warning('结束时间必须晚于开始时间')
    return false
  }
  return true
}

function statusText(status: string) {
  const map: Record<string, string> = {
    ACTIVE: '启用',
    INACTIVE: '停用',
    PENDING: '待支付',
    PAID: '已支付',
    GROUPING: '拼团中',
    FULFILLED: '已完成',
    REFUNDED: '已退款',
    CLOSED: '已关闭',
    OPEN: '待成团',
    EXPIRED: '已过期',
    APPLIED: '待处理',
    ISSUED: '已开票',
    REJECTED: '已驳回',
    CANCELLED: '已取消'
  }
  return map[status] || status || '-'
}

function statusType(status: string): TagType {
  const map: Record<string, TagType> = {
    ACTIVE: 'success',
    PAID: 'success',
    FULFILLED: 'success',
    ISSUED: 'success',
    PENDING: 'warning',
    GROUPING: 'warning',
    OPEN: 'warning',
    APPLIED: 'warning',
    REFUNDED: 'info',
    CLOSED: 'info',
    EXPIRED: 'info',
    CANCELLED: 'info',
    INACTIVE: 'info',
    REJECTED: 'danger'
  }
  return map[status] || 'info'
}

function itemTypeText(type: string) {
  const map: Record<string, string> = {
    ALL: '全部内容',
    MEMBERSHIP: '会员套餐',
    PROBLEM: '算法题目',
    PATH: '学习计划'
  }
  return map[type] || type || '-'
}

function paymentMethodText(method: string) {
  const map: Record<string, string> = { WECHAT: '微信支付', COIN: '金币支付' }
  return map[method] || method || '-'
}

function invoiceTypeText(type: string) {
  const map: Record<string, string> = { PERSONAL: '个人', ENTERPRISE: '企业', NORMAL: '普通发票', SPECIAL: '专用发票' }
  return map[type] || type || '-'
}

async function loadData(tab: TabName) {
  if (tab === 'reconcile') {
    await loadReconcile()
    return
  }
  loading[tab] = true
  try {
    if (tab === 'plans') {
      const data: any = await commerceApi.plans()
      plans.value = Array.isArray(data) ? data : []
    } else if (tab === 'coupons') {
      const data: any = await commerceApi.coupons()
      coupons.value = Array.isArray(data) ? data : []
    } else if (tab === 'promotions') {
      const data: any = await commerceApi.promotions()
      promotions.value = Array.isArray(data) ? data : []
    } else if (tab === 'groups') {
      const data: any = await commerceApi.groups()
      groups.value = Array.isArray(data) ? data : []
    } else if (tab === 'orders') {
      const data: any = await commerceApi.orders({ page: orderPage.value, size: orderSize })
      orders.value = Array.isArray(data) ? data : []
    } else if (tab === 'invoices') {
      const data: any = await commerceApi.invoices()
      invoices.value = Array.isArray(data) ? data : []
    }
  } catch (error) {
    console.error('加载商业管理数据失败:', error)
  } finally {
    loading[tab] = false
  }
}

function handleTabChange(name: string | number) {
  loadData(String(name) as TabName)
}

function refreshActive() {
  loadData(activeTab.value)
}

function openPlan(row?: MembershipPlan) {
  Object.assign(planForm, row ? {
    id: row.id,
    code: row.code || '',
    name: row.name || '',
    durationDays: Number(row.durationDays || 30),
    priceCash: Number(row.priceCash || 0),
    priceCoin: Number(row.priceCoin || 0),
    description: row.description || '',
    status: row.status || 'ACTIVE'
  } : {
    id: undefined,
    code: '', name: '', durationDays: 30, priceCash: 0, priceCoin: 0, description: '', status: 'ACTIVE'
  })
  planDialogVisible.value = true
}

async function savePlan() {
  if (!planForm.name.trim()) {
    ElMessage.warning('请填写套餐名称')
    return
  }
  if (!planForm.id && !planForm.code.trim()) {
    ElMessage.warning('请填写套餐编码')
    return
  }
  saving.value = true
  try {
    const payload = { ...planForm, code: planForm.code.trim().toUpperCase(), name: planForm.name.trim() }
    if (planForm.id) await commerceApi.updatePlan(planForm.id, payload)
    else await commerceApi.createPlan(payload)
    ElMessage.success('会员套餐已保存')
    planDialogVisible.value = false
    await loadData('plans')
  } catch (error) {
    console.error('保存会员套餐失败:', error)
  } finally {
    saving.value = false
  }
}

function openCoupon(row?: any) {
  Object.assign(couponForm, row ? {
    id: Number(mapValue(row, 'id')),
    code: mapValue(row, 'code') || '',
    name: mapValue(row, 'name') || '',
    couponType: field(row, 'couponType', 'coupon_type') || 'AMOUNT',
    discountAmount: Number(field(row, 'discountAmount', 'discount_amount') || 0),
    discountPercent: Number(field(row, 'discountPercent', 'discount_percent') || 0),
    minAmount: Number(field(row, 'minAmount', 'min_amount') || 0),
    totalCount: Number(field(row, 'totalCount', 'total_count') || 0),
    perUserLimit: Number(field(row, 'perUserLimit', 'per_user_limit') || 1),
    startsAt: toDateTimeLocal(field(row, 'startsAt', 'starts_at')),
    endsAt: toDateTimeLocal(field(row, 'endsAt', 'ends_at')),
    status: mapValue(row, 'status') || 'ACTIVE'
  } : {
    id: null,
    code: '', name: '', couponType: 'AMOUNT', discountAmount: 0, discountPercent: 20,
    minAmount: 0, totalCount: 0, perUserLimit: 1, ...defaultPeriod(), status: 'ACTIVE'
  })
  couponDialogVisible.value = true
}

async function saveCoupon() {
  if (!couponForm.code.trim() || !couponForm.name.trim()) {
    ElMessage.warning('请填写券码和优惠券名称')
    return
  }
  if (!validPeriod(couponForm)) return
  if (couponForm.couponType === 'AMOUNT' && Number(couponForm.discountAmount) <= 0) {
    ElMessage.warning('金额券的优惠金额必须大于 0')
    return
  }
  if (couponForm.couponType === 'PERCENT' && (Number(couponForm.discountPercent) <= 0 || Number(couponForm.discountPercent) >= 100)) {
    ElMessage.warning('折扣券的减免比例必须为 1 至 99')
    return
  }
  saving.value = true
  try {
    const payload = {
      ...couponForm,
      code: couponForm.code.trim().toUpperCase(),
      name: couponForm.name.trim(),
      discountAmount: couponForm.couponType === 'AMOUNT' ? Number(couponForm.discountAmount) : 0,
      discountPercent: couponForm.couponType === 'PERCENT' ? Number(couponForm.discountPercent) : 0,
      startsAt: toBackendDateTime(couponForm.startsAt),
      endsAt: toBackendDateTime(couponForm.endsAt)
    }
    if (couponForm.id) await commerceApi.updateCoupon(couponForm.id, payload)
    else await commerceApi.createCoupon(payload)
    ElMessage.success('优惠券已保存')
    couponDialogVisible.value = false
    await loadData('coupons')
  } catch (error) {
    console.error('保存优惠券失败:', error)
  } finally {
    saving.value = false
  }
}

function openPromotion(row?: any) {
  Object.assign(promotionForm, row ? {
    id: Number(mapValue(row, 'id')),
    name: mapValue(row, 'name') || '',
    promotionType: field(row, 'promotionType', 'promotion_type') || 'DISCOUNT',
    itemType: field(row, 'itemType', 'item_type') || 'ALL',
    itemId: String(field(row, 'itemId', 'item_id') || 'ALL'),
    discountAmount: Number(field(row, 'discountAmount', 'discount_amount') || 0),
    discountPercent: Number(field(row, 'discountPercent', 'discount_percent') || 0),
    groupPrice: Number(field(row, 'groupPrice', 'group_price') || 0),
    groupSize: Number(field(row, 'groupSize', 'group_size') || 2),
    groupHours: Number(field(row, 'groupHours', 'group_hours') || 24),
    priority: Number(mapValue(row, 'priority') || 0),
    startsAt: toDateTimeLocal(field(row, 'startsAt', 'starts_at')),
    endsAt: toDateTimeLocal(field(row, 'endsAt', 'ends_at')),
    status: mapValue(row, 'status') || 'ACTIVE'
  } : {
    id: null,
    name: '', promotionType: 'DISCOUNT', itemType: 'ALL', itemId: 'ALL',
    discountAmount: 0, discountPercent: 20, groupPrice: 0, groupSize: 2, groupHours: 24,
    priority: 0, ...defaultPeriod(), status: 'ACTIVE'
  })
  promotionDialogVisible.value = true
}

function handlePromotionItemTypeChange(value: string) {
  if (value === 'ALL') promotionForm.itemId = 'ALL'
}

async function savePromotion() {
  if (!promotionForm.name.trim()) {
    ElMessage.warning('请填写活动名称')
    return
  }
  if (!String(promotionForm.itemId || '').trim()) {
    ElMessage.warning('请填写适用内容 ID，全部内容可填写 ALL')
    return
  }
  if (!validPeriod(promotionForm)) return
  if (promotionForm.promotionType === 'GROUP') {
    if (Number(promotionForm.groupSize) < 2 || Number(promotionForm.groupSize) > 5) {
      ElMessage.warning('拼团人数必须为 2 至 5 人')
      return
    }
    if (Number(promotionForm.groupPrice) <= 0) {
      ElMessage.warning('拼团价格必须大于 0')
      return
    }
  } else if (Number(promotionForm.discountAmount) <= 0 && Number(promotionForm.discountPercent) <= 0) {
    ElMessage.warning('普通促销必须设置优惠金额或减免比例')
    return
  }
  saving.value = true
  try {
    const isGroup = promotionForm.promotionType === 'GROUP'
    const payload = {
      ...promotionForm,
      name: promotionForm.name.trim(),
      itemId: promotionForm.itemType === 'ALL' ? 'ALL' : String(promotionForm.itemId).trim(),
      discountAmount: isGroup ? 0 : Number(promotionForm.discountAmount || 0),
      discountPercent: isGroup ? 0 : Number(promotionForm.discountPercent || 0),
      groupPrice: isGroup ? Number(promotionForm.groupPrice) : 0,
      groupSize: isGroup ? Number(promotionForm.groupSize) : 0,
      groupHours: Number(promotionForm.groupHours || 24),
      startsAt: toBackendDateTime(promotionForm.startsAt),
      endsAt: toBackendDateTime(promotionForm.endsAt)
    }
    if (promotionForm.id) await commerceApi.updatePromotion(promotionForm.id, payload)
    else await commerceApi.createPromotion(payload)
    ElMessage.success('促销活动已保存')
    promotionDialogVisible.value = false
    await loadData('promotions')
  } catch (error) {
    console.error('保存促销活动失败:', error)
  } finally {
    saving.value = false
  }
}

async function openGroupMembers(row: any) {
  currentGroup.value = row
  membersVisible.value = true
  membersLoading.value = true
  groupMembers.value = []
  try {
    const data: any = await commerceApi.groupMembers(Number(mapValue(row, 'id')))
    groupMembers.value = Array.isArray(data) ? data : []
  } catch (error) {
    console.error('加载拼团成员失败:', error)
  } finally {
    membersLoading.value = false
  }
}

function changeOrderPage(page: number) {
  orderPage.value = page
  loadData('orders')
}

function canRefund(row: CommerceOrder) {
  return ['PAID', 'GROUPING', 'FULFILLED'].includes(row.status)
    && row.paymentMethod === 'WECHAT' && Number(row.payAmount) > 0
}

function openRefund(row: CommerceOrder) {
  currentOrder.value = row
  refundReason.value = '管理员全额退款'
  refundVisible.value = true
}

async function confirmRefund() {
  if (!currentOrder.value) return
  if (!refundReason.value.trim()) {
    ElMessage.warning('请填写退款原因')
    return
  }
  saving.value = true
  try {
    const data: any = await commerceApi.refundOrder(currentOrder.value.orderId, refundReason.value.trim())
    ElMessage.success(data?.refundId ? `全额退款已发起，退款单号：${data.refundId}` : '全额退款已发起')
    refundVisible.value = false
    await loadData('orders')
  } catch (error) {
    console.error('订单退款失败:', error)
  } finally {
    saving.value = false
  }
}

function openInvoice(row: CommerceInvoice, action: 'ISSUED' | 'REJECTED') {
  currentInvoice.value = row
  invoiceAction.value = action
  invoiceForm.fileUrl = action === 'ISSUED' ? (row.fileUrl || '') : ''
  invoiceForm.rejectReason = ''
  invoiceVisible.value = true
}

async function confirmInvoice() {
  if (!currentInvoice.value) return
  if (invoiceAction.value === 'REJECTED' && !invoiceForm.rejectReason.trim()) {
    ElMessage.warning('驳回时必须填写原因')
    return
  }
  saving.value = true
  try {
    const payload = invoiceAction.value === 'ISSUED'
      ? { status: 'ISSUED' as const, fileUrl: invoiceForm.fileUrl.trim() }
      : { status: 'REJECTED' as const, rejectReason: invoiceForm.rejectReason.trim() }
    await commerceApi.handleInvoice(currentInvoice.value.id, payload)
    ElMessage.success(invoiceAction.value === 'ISSUED' ? '发票已开具' : '发票申请已驳回')
    invoiceVisible.value = false
    await loadData('invoices')
  } catch (error) {
    console.error('处理发票失败:', error)
  } finally {
    saving.value = false
  }
}

function validReconcileRange() {
  if (!reconcileRange.value || reconcileRange.value.length !== 2) {
    ElMessage.warning('请选择对账日期范围')
    return false
  }
  if (dayjs(reconcileRange.value[1]).isBefore(dayjs(reconcileRange.value[0]))) {
    ElMessage.warning('结束日期不能早于开始日期')
    return false
  }
  return true
}

async function loadReconcile() {
  if (!validReconcileRange()) return
  loading.reconcile = true
  try {
    reconcileReport.value = await commerceApi.reconcile({
      start: reconcileRange.value[0],
      end: reconcileRange.value[1]
    })
  } catch (error) {
    console.error('加载对账报表失败:', error)
  } finally {
    loading.reconcile = false
  }
}

function summaryNumber(key: string) {
  return Number(mapValue(reconcileSummary.value, key) || 0)
}

function rowDifference(row: any) {
  return Number(mapValue(row, 'commerceAmount') || 0) - Number(mapValue(row, 'legacyAmount') || 0)
}

async function exportReconcile() {
  if (!validReconcileRange()) return
  exporting.value = true
  try {
    const params = { start: reconcileRange.value[0], end: reconcileRange.value[1] }
    const data: any = await commerceApi.exportReconcile(params)
    const blob = data instanceof Blob
      ? data
      : data?.data instanceof Blob
        ? data.data
        : new Blob([data], { type: 'text/csv;charset=utf-8' })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `commerce-reconcile-${params.start}-${params.end}.csv`
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
    ElMessage.success('对账 CSV 已导出')
  } catch (error) {
    console.error('导出对账报表失败:', error)
  } finally {
    exporting.value = false
  }
}

onMounted(() => {
  // 支持首页快捷入口通过 ?tab= 直接定位到指定页签（如发票管理、商业订单、财务对账）
  const queryTab = String(route.query.tab || '')
  const initialTab = tabNames.includes(queryTab as TabName) ? (queryTab as TabName) : 'plans'
  activeTab.value = initialTab
  loadData(initialTab)
})
</script>

<template>
  <div class="page-container commerce-page">
    <div class="page-header">
      <div>
        <h2>商业管理</h2>
        <p>人民币金额均以“分”为存储单位，页面金额按“元”显示。</p>
      </div>
      <el-button :loading="activeLoading" @click="refreshActive">刷新</el-button>
    </div>

    <div class="card-container">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <el-tab-pane label="会员套餐" name="plans">
          <div class="table-toolbar">
            <span class="muted">套餐时长仅支持 30 天和 365 天，现金价格按分保存。</span>
            <el-button type="primary" @click="openPlan()">新增套餐</el-button>
          </div>
          <el-table :data="plans" v-loading="loading.plans" border stripe>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="code" label="套餐编码" min-width="140" />
            <el-table-column prop="name" label="套餐名称" min-width="150" />
            <el-table-column prop="durationDays" label="时长" width="90">
              <template #default="{ row }">{{ row.durationDays }} 天</template>
            </el-table-column>
            <el-table-column label="现金价格" width="130">
              <template #default="{ row }">
                <div>¥{{ formatMoney(row.priceCash) }}</div>
                <div class="muted">{{ row.priceCash || 0 }} 分</div>
              </template>
            </el-table-column>
            <el-table-column prop="priceCoin" label="金币价格" width="100" />
            <el-table-column prop="description" label="套餐说明" min-width="200" show-overflow-tooltip />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openPlan(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="优惠券" name="coupons">
          <div class="table-toolbar">
            <span class="muted">数量填 0 表示不限量；减免比例 20 表示减免 20%，即 8 折。</span>
            <el-button type="primary" @click="openCoupon()">新增优惠券</el-button>
          </div>
          <el-table :data="coupons" v-loading="loading.coupons" border stripe>
            <el-table-column prop="code" label="券码" min-width="130" />
            <el-table-column prop="name" label="优惠券名称" min-width="150" />
            <el-table-column label="优惠规则" min-width="150">
              <template #default="{ row }">
                <span v-if="field(row, 'couponType', 'coupon_type') === 'PERCENT'">
                  减免 {{ field(row, 'discountPercent', 'discount_percent') || 0 }}%
                </span>
                <span v-else>减 ¥{{ formatMoney(field(row, 'discountAmount', 'discount_amount')) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="使用门槛" width="120">
              <template #default="{ row }">满 ¥{{ formatMoney(field(row, 'minAmount', 'min_amount')) }}</template>
            </el-table-column>
            <el-table-column label="数量 / 已领取" width="130">
              <template #default="{ row }">
                {{ field(row, 'totalCount', 'total_count') || '不限' }} / {{ field(row, 'claimedCount', 'claimed_count') || 0 }}
              </template>
            </el-table-column>
            <el-table-column label="每人限领" width="100">
              <template #default="{ row }">{{ field(row, 'perUserLimit', 'per_user_limit') }} 张</template>
            </el-table-column>
            <el-table-column label="有效期" min-width="270">
              <template #default="{ row }">
                {{ formatDateTime(field(row, 'startsAt', 'starts_at')) }} 至<br>
                {{ formatDateTime(field(row, 'endsAt', 'ends_at')) }}
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openCoupon(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="促销活动" name="promotions">
          <div class="table-toolbar">
            <span class="muted">支持普通满减/折扣促销与 2–5 人拼团，适用内容可精确到内容 ID。</span>
            <el-button type="primary" @click="openPromotion()">新增促销</el-button>
          </div>
          <el-table :data="promotions" v-loading="loading.promotions" border stripe>
            <el-table-column prop="name" label="活动名称" min-width="150" />
            <el-table-column label="类型" width="100">
              <template #default="{ row }">
                <el-tag :type="field(row, 'promotionType', 'promotion_type') === 'GROUP' ? 'warning' : 'primary'">
                  {{ field(row, 'promotionType', 'promotion_type') === 'GROUP' ? '拼团' : '普通促销' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="适用内容" min-width="160">
              <template #default="{ row }">
                {{ itemTypeText(field(row, 'itemType', 'item_type')) }} / {{ field(row, 'itemId', 'item_id') }}
              </template>
            </el-table-column>
            <el-table-column label="优惠 / 拼团规则" min-width="190">
              <template #default="{ row }">
                <div v-if="field(row, 'promotionType', 'promotion_type') === 'GROUP'">
                  团价 ¥{{ formatMoney(field(row, 'groupPrice', 'group_price')) }}，
                  {{ field(row, 'groupSize', 'group_size') }} 人团，{{ field(row, 'groupHours', 'group_hours') }} 小时
                </div>
                <div v-else>
                  <span v-if="Number(field(row, 'discountPercent', 'discount_percent') || 0) > 0">
                    减免 {{ field(row, 'discountPercent', 'discount_percent') }}%
                  </span>
                  <span v-if="Number(field(row, 'discountAmount', 'discount_amount') || 0) > 0">
                    {{ Number(field(row, 'discountPercent', 'discount_percent') || 0) > 0 ? ' / ' : '' }}减 ¥{{ formatMoney(field(row, 'discountAmount', 'discount_amount')) }}
                  </span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="有效期" min-width="270">
              <template #default="{ row }">
                {{ formatDateTime(field(row, 'startsAt', 'starts_at')) }} 至<br>
                {{ formatDateTime(field(row, 'endsAt', 'ends_at')) }}
              </template>
            </el-table-column>
            <el-table-column prop="priority" label="优先级" width="80" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openPromotion(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="拼团列表" name="groups">
          <el-table :data="groups" v-loading="loading.groups" border stripe>
            <el-table-column label="团编号" min-width="180">
              <template #default="{ row }">{{ field(row, 'groupNo', 'group_no') }}</template>
            </el-table-column>
            <el-table-column label="活动 ID" width="90">
              <template #default="{ row }">{{ field(row, 'promotionId', 'promotion_id') }}</template>
            </el-table-column>
            <el-table-column label="拼团内容" min-width="160">
              <template #default="{ row }">
                {{ itemTypeText(field(row, 'itemType', 'item_type')) }} / {{ field(row, 'itemId', 'item_id') }}
              </template>
            </el-table-column>
            <el-table-column label="成员 / 已支付 / 成团人数" width="200">
              <template #default="{ row }">
                {{ field(row, 'memberCount', 'member_count') || 0 }} /
                {{ field(row, 'paidCount', 'paid_count') || 0 }} /
                {{ field(row, 'requiredSize', 'required_size') }}
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="截止时间" width="170">
              <template #default="{ row }">{{ formatDateTime(field(row, 'expiresAt', 'expires_at')) }}</template>
            </el-table-column>
            <el-table-column label="完成时间" width="170">
              <template #default="{ row }">{{ formatDateTime(field(row, 'finishedAt', 'finished_at')) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openGroupMembers(row)">成员支付状态</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="商业订单" name="orders">
          <el-table :data="orders" v-loading="loading.orders" border stripe>
            <el-table-column prop="orderId" label="订单号" min-width="190" show-overflow-tooltip />
            <el-table-column prop="userId" label="用户 ID" width="90" />
            <el-table-column label="购买内容" min-width="180">
              <template #default="{ row }">
                <div>{{ row.itemName }}</div>
                <div class="muted">{{ itemTypeText(row.itemType) }} / {{ row.itemId }}</div>
              </template>
            </el-table-column>
            <el-table-column label="原价" width="100">
              <template #default="{ row }">¥{{ formatMoney(row.originalAmount) }}</template>
            </el-table-column>
            <el-table-column label="促销优惠" width="100">
              <template #default="{ row }">¥{{ formatMoney(row.promotionAmount) }}</template>
            </el-table-column>
            <el-table-column label="券优惠" width="100">
              <template #default="{ row }">¥{{ formatMoney(row.couponAmount) }}</template>
            </el-table-column>
            <el-table-column label="实收" width="110">
              <template #default="{ row }">
                <strong>¥{{ formatMoney(row.payAmount) }}</strong>
                <div v-if="row.coinAmount" class="muted">{{ row.coinAmount }}<el-icon class="coin-unit"><Coin /></el-icon></div>
              </template>
            </el-table-column>
            <el-table-column label="退款" width="100">
              <template #default="{ row }">¥{{ formatMoney(row.refundAmount) }}</template>
            </el-table-column>
            <el-table-column label="支付方式" width="100">
              <template #default="{ row }">{{ paymentMethodText(row.paymentMethod) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="支付时间" width="170">
              <template #default="{ row }">{{ formatDateTime(row.paidAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right">
              <template #default="{ row }">
                <el-button v-if="canRefund(row)" link type="danger" @click="openRefund(row)">全额退款</el-button>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
          </el-table>
          <div class="pagination-bar">
            <el-button :disabled="orderPage === 1 || loading.orders" @click="changeOrderPage(orderPage - 1)">上一页</el-button>
            <span>第 {{ orderPage }} 页，每页 {{ orderSize }} 条，本页 {{ orders.length }} 条</span>
            <el-button :disabled="orders.length < orderSize || loading.orders" @click="changeOrderPage(orderPage + 1)">下一页</el-button>
          </div>
        </el-tab-pane>

        <el-tab-pane label="发票管理" name="invoices">
          <el-table :data="invoices" v-loading="loading.invoices" border stripe>
            <el-table-column prop="invoiceNo" label="发票申请号" min-width="170" show-overflow-tooltip />
            <el-table-column prop="orderId" label="订单号" min-width="180" show-overflow-tooltip />
            <el-table-column prop="userId" label="用户 ID" width="90" />
            <el-table-column prop="title" label="发票抬头" min-width="160" show-overflow-tooltip />
            <el-table-column prop="taxNo" label="税号" min-width="150" show-overflow-tooltip />
            <el-table-column label="类型" width="100">
              <template #default="{ row }">{{ invoiceTypeText(row.invoiceType) }}</template>
            </el-table-column>
            <el-table-column label="金额" width="110">
              <template #default="{ row }">¥{{ formatMoney(row.amount) }}</template>
            </el-table-column>
            <el-table-column prop="email" label="接收邮箱" min-width="180" show-overflow-tooltip />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="申请时间" width="170">
              <template #default="{ row }">{{ formatDateTime(row.appliedAt) }}</template>
            </el-table-column>
            <el-table-column label="发票文件 / 驳回原因" min-width="160">
              <template #default="{ row }">
                <el-link v-if="row.fileUrl" :href="row.fileUrl" target="_blank" rel="noopener" type="primary">查看发票</el-link>
                <span v-else>{{ row.rejectReason || '-' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <template v-if="row.status === 'APPLIED'">
                  <el-button link type="primary" @click="openInvoice(row, 'ISSUED')">开票</el-button>
                  <el-button link type="danger" @click="openInvoice(row, 'REJECTED')">驳回</el-button>
                </template>
                <span v-else class="muted">已处理</span>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="财务对账" name="reconcile">
          <div class="reconcile-filter">
            <el-date-picker
              v-model="reconcileRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              value-format="YYYY-MM-DD"
              :clearable="false"
            />
            <el-button type="primary" :loading="loading.reconcile" @click="loadReconcile">查询对账</el-button>
            <el-button :loading="exporting" @click="exportReconcile">导出 CSV</el-button>
          </div>

          <template v-if="reconcileReport">
            <div class="summary-grid" v-loading="loading.reconcile">
              <div class="summary-item">
                <div class="summary-value">¥{{ formatMoney(summaryNumber('gross')) }}</div>
                <div class="summary-label">订单总额</div>
              </div>
              <div class="summary-item">
                <div class="summary-value warning">¥{{ formatMoney(summaryNumber('refund')) }}</div>
                <div class="summary-label">退款总额</div>
              </div>
              <div class="summary-item">
                <div class="summary-value success">¥{{ formatMoney(summaryNumber('net')) }}</div>
                <div class="summary-label">实收净额</div>
              </div>
              <div class="summary-item">
                <div class="summary-value" :class="{ danger: differenceAmount !== 0 }">¥{{ formatMoney(differenceAmount) }}</div>
                <div class="summary-label">差异金额（商业实收 - 旧订单金额）</div>
                <div class="muted">{{ reconcileDifferences.length }} 笔差异，共 {{ summaryNumber('orderCount') }} 笔订单</div>
              </div>
            </div>

            <div class="section-title">差异订单</div>
            <el-table :data="reconcileDifferences" border stripe size="small" max-height="360">
              <el-table-column label="订单号" min-width="180">
                <template #default="{ row }">{{ mapValue(row, 'orderId') }}</template>
              </el-table-column>
              <el-table-column label="旧订单状态" width="110">
                <template #default="{ row }">{{ statusText(mapValue(row, 'legacyStatus')) }}</template>
              </el-table-column>
              <el-table-column label="商业订单状态" width="120">
                <template #default="{ row }">{{ statusText(mapValue(row, 'commerceStatus')) }}</template>
              </el-table-column>
              <el-table-column label="旧订单金额" width="120">
                <template #default="{ row }">¥{{ formatMoney(mapValue(row, 'legacyAmount')) }}</template>
              </el-table-column>
              <el-table-column label="商业实收" width="120">
                <template #default="{ row }">¥{{ formatMoney(mapValue(row, 'commerceAmount')) }}</template>
              </el-table-column>
              <el-table-column label="退款" width="110">
                <template #default="{ row }">¥{{ formatMoney(mapValue(row, 'refundAmount')) }}</template>
              </el-table-column>
              <el-table-column label="差异" width="110">
                <template #default="{ row }">
                  <span :class="{ danger: rowDifference(row) !== 0 }">¥{{ formatMoney(rowDifference(row)) }}</span>
                </template>
              </el-table-column>
            </el-table>

            <div class="section-title">日期范围内已支付订单</div>
            <el-table :data="reconcileOrders" border stripe size="small" max-height="480">
              <el-table-column prop="orderId" label="订单号" min-width="180" />
              <el-table-column prop="userId" label="用户 ID" width="90" />
              <el-table-column prop="itemName" label="内容名称" min-width="160" />
              <el-table-column label="实收" width="110">
                <template #default="{ row }">¥{{ formatMoney(row.payAmount) }}</template>
              </el-table-column>
              <el-table-column label="退款" width="110">
                <template #default="{ row }">¥{{ formatMoney(row.refundAmount) }}</template>
              </el-table-column>
              <el-table-column label="净额" width="110">
                <template #default="{ row }">¥{{ formatMoney(Number(row.payAmount || 0) - Number(row.refundAmount || 0)) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="100">
                <template #default="{ row }">
                  <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="支付时间" width="170">
                <template #default="{ row }">{{ formatDateTime(row.paidAt) }}</template>
              </el-table-column>
            </el-table>
          </template>
          <el-empty v-else description="选择日期后查询对账数据" :image-size="80" />
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="planDialogVisible" :title="planForm.id ? '编辑会员套餐' : '新增会员套餐'" width="620px">
      <el-form label-width="130px">
        <el-form-item label="套餐编码" required>
          <el-input v-model="planForm.code" :disabled="!!planForm.id" placeholder="如 MONTHLY、YEARLY" />
        </el-form-item>
        <el-form-item label="套餐名称" required>
          <el-input v-model="planForm.name" maxlength="100" />
        </el-form-item>
        <el-form-item label="套餐时长" required>
          <el-select v-model="planForm.durationDays" style="width: 100%">
            <el-option label="30 天（月会员）" :value="30" />
            <el-option label="365 天（年会员）" :value="365" />
          </el-select>
        </el-form-item>
        <el-form-item label="现金价格（分）" required>
          <el-input-number v-model="planForm.priceCash" :min="0" :precision="0" :step="100" style="width: 220px" />
          <span class="form-hint">显示为 ¥{{ formatMoney(planForm.priceCash) }}</span>
        </el-form-item>
        <el-form-item label="金币价格" required>
          <el-input-number v-model="planForm.priceCoin" :min="0" :precision="0" style="width: 220px" />
          <span class="form-hint">0 表示不支持金币购买</span>
        </el-form-item>
        <el-form-item label="套餐说明">
          <el-input v-model="planForm.description" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="planForm.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="INACTIVE">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="planDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePlan">确认保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="couponDialogVisible" :title="couponForm.id ? '编辑优惠券' : '新增优惠券'" width="680px">
      <el-form label-width="140px">
        <el-form-item label="券码" required>
          <el-input v-model="couponForm.code" :disabled="!!couponForm.id" placeholder="保存时自动转为大写" />
        </el-form-item>
        <el-form-item label="优惠券名称" required>
          <el-input v-model="couponForm.name" maxlength="100" />
        </el-form-item>
        <el-form-item label="优惠类型" required>
          <el-select v-model="couponForm.couponType" style="width: 100%">
            <el-option label="固定金额券" value="AMOUNT" />
            <el-option label="比例折扣券" value="PERCENT" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="couponForm.couponType === 'AMOUNT'" label="优惠金额（分）" required>
          <el-input-number v-model="couponForm.discountAmount" :min="0" :precision="0" style="width: 220px" />
          <span class="form-hint">显示为 ¥{{ formatMoney(couponForm.discountAmount) }}</span>
        </el-form-item>
        <el-form-item v-else label="减免比例（%）" required>
          <el-input-number v-model="couponForm.discountPercent" :min="0" :max="99" :precision="0" style="width: 220px" />
          <span class="form-hint">20 表示减免 20%，即 8 折</span>
        </el-form-item>
        <el-form-item label="使用门槛（分）">
          <el-input-number v-model="couponForm.minAmount" :min="0" :precision="0" style="width: 220px" />
          <span class="form-hint">满 ¥{{ formatMoney(couponForm.minAmount) }} 可用</span>
        </el-form-item>
        <el-form-item label="发放总数量">
          <el-input-number v-model="couponForm.totalCount" :min="0" :precision="0" style="width: 220px" />
          <span class="form-hint">0 表示不限量</span>
        </el-form-item>
        <el-form-item label="每人限领（张）" required>
          <el-input-number v-model="couponForm.perUserLimit" :min="1" :precision="0" style="width: 220px" />
        </el-form-item>
        <el-form-item label="开始时间" required>
          <el-date-picker v-model="couponForm.startsAt" type="datetime" value-format="YYYY-MM-DDTHH:mm" format="YYYY-MM-DD HH:mm" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束时间" required>
          <el-date-picker v-model="couponForm.endsAt" type="datetime" value-format="YYYY-MM-DDTHH:mm" format="YYYY-MM-DD HH:mm" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="couponForm.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="INACTIVE">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="couponDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCoupon">确认保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="promotionDialogVisible" :title="promotionForm.id ? '编辑促销活动' : '新增促销活动'" width="720px">
      <el-form label-width="140px">
        <el-form-item label="活动名称" required>
          <el-input v-model="promotionForm.name" maxlength="100" />
        </el-form-item>
        <el-form-item label="活动类型" required>
          <el-select v-model="promotionForm.promotionType" style="width: 100%">
            <el-option label="普通促销" value="DISCOUNT" />
            <el-option label="拼团（GROUP）" value="GROUP" />
          </el-select>
        </el-form-item>
        <el-form-item label="适用内容类型" required>
          <el-select v-model="promotionForm.itemType" style="width: 100%" @change="handlePromotionItemTypeChange">
            <el-option label="全部内容" value="ALL" />
            <el-option label="会员套餐" value="MEMBERSHIP" />
            <el-option label="算法题目" value="PROBLEM" />
            <el-option label="学习计划" value="PATH" />
          </el-select>
        </el-form-item>
        <el-form-item label="适用内容 ID" required>
          <el-input v-model="promotionForm.itemId" :disabled="promotionForm.itemType === 'ALL'" placeholder="填写 ALL 或具体内容 ID" />
        </el-form-item>
        <template v-if="promotionForm.promotionType === 'GROUP'">
          <el-form-item label="拼团价（分）" required>
            <el-input-number v-model="promotionForm.groupPrice" :min="0" :precision="0" style="width: 220px" />
            <span class="form-hint">每人 ¥{{ formatMoney(promotionForm.groupPrice) }}</span>
          </el-form-item>
          <el-form-item label="成团人数" required>
            <el-input-number v-model="promotionForm.groupSize" :min="2" :max="5" :precision="0" style="width: 220px" />
            <span class="form-hint">仅支持 2–5 人</span>
          </el-form-item>
          <el-form-item label="拼团时限（小时）" required>
            <el-input-number v-model="promotionForm.groupHours" :min="1" :precision="0" style="width: 220px" />
          </el-form-item>
        </template>
        <template v-else>
          <el-form-item label="优惠金额（分）">
            <el-input-number v-model="promotionForm.discountAmount" :min="0" :precision="0" style="width: 220px" />
            <span class="form-hint">减 ¥{{ formatMoney(promotionForm.discountAmount) }}</span>
          </el-form-item>
          <el-form-item label="减免比例（%）">
            <el-input-number v-model="promotionForm.discountPercent" :min="0" :max="99" :precision="0" style="width: 220px" />
            <span class="form-hint">大于 0 时优先于固定金额</span>
          </el-form-item>
        </template>
        <el-form-item label="开始时间" required>
          <el-date-picker v-model="promotionForm.startsAt" type="datetime" value-format="YYYY-MM-DDTHH:mm" format="YYYY-MM-DD HH:mm" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束时间" required>
          <el-date-picker v-model="promotionForm.endsAt" type="datetime" value-format="YYYY-MM-DDTHH:mm" format="YYYY-MM-DD HH:mm" style="width: 100%" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-input-number v-model="promotionForm.priority" :precision="0" style="width: 220px" />
          <span class="form-hint">数值越大越优先</span>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="promotionForm.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="INACTIVE">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="promotionDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePromotion">确认保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="membersVisible" title="拼团成员支付状态" width="760px">
      <el-descriptions v-if="currentGroup" :column="3" border class="dialog-summary">
        <el-descriptions-item label="团编号">{{ field(currentGroup, 'groupNo', 'group_no') }}</el-descriptions-item>
        <el-descriptions-item label="拼团状态">{{ statusText(currentGroup.status) }}</el-descriptions-item>
        <el-descriptions-item label="成团人数">{{ field(currentGroup, 'requiredSize', 'required_size') }} 人</el-descriptions-item>
      </el-descriptions>
      <el-table :data="groupMembers" v-loading="membersLoading" border stripe>
        <el-table-column label="用户 ID" width="110">
          <template #default="{ row }">{{ field(row, 'userId', 'user_id') }}</template>
        </el-table-column>
        <el-table-column label="订单号" min-width="220">
          <template #default="{ row }">{{ field(row, 'orderId', 'order_id') }}</template>
        </el-table-column>
        <el-table-column label="支付状态" width="120">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="支付时间" width="180">
          <template #default="{ row }">{{ formatDateTime(field(row, 'paidAt', 'paid_at')) }}</template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="membersVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="refundVisible" title="确认商业订单全额退款" width="560px">
      <el-alert title="退款将按订单实收人民币金额全额发起，支付平台处理后完成退款。" type="warning" :closable="false" class="dialog-summary" />
      <el-descriptions v-if="currentOrder" :column="1" border>
        <el-descriptions-item label="订单号">{{ currentOrder.orderId }}</el-descriptions-item>
        <el-descriptions-item label="购买内容">{{ currentOrder.itemName }}</el-descriptions-item>
        <el-descriptions-item label="全额退款金额">¥{{ formatMoney(currentOrder.payAmount) }}（{{ currentOrder.payAmount }} 分）</el-descriptions-item>
      </el-descriptions>
      <el-form label-width="90px" class="dialog-form">
        <el-form-item label="退款原因" required>
          <el-input v-model="refundReason" type="textarea" :rows="3" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="refundVisible = false">取消</el-button>
        <el-button type="danger" :loading="saving" @click="confirmRefund">确认全额退款</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="invoiceVisible" :title="invoiceDialogTitle" width="600px">
      <el-descriptions v-if="currentInvoice" :column="1" border class="dialog-summary">
        <el-descriptions-item label="申请号">{{ currentInvoice.invoiceNo }}</el-descriptions-item>
        <el-descriptions-item label="订单号">{{ currentInvoice.orderId }}</el-descriptions-item>
        <el-descriptions-item label="发票抬头">{{ currentInvoice.title }}</el-descriptions-item>
        <el-descriptions-item label="开票金额">¥{{ formatMoney(currentInvoice.amount) }}（{{ currentInvoice.amount }} 分）</el-descriptions-item>
      </el-descriptions>
      <el-form label-width="100px">
        <el-form-item v-if="invoiceAction === 'ISSUED'" label="发票文件 URL">
          <el-input v-model="invoiceForm.fileUrl" placeholder="可选，填写已生成发票文件的访问地址" />
        </el-form-item>
        <el-form-item v-else label="驳回原因" required>
          <el-input v-model="invoiceForm.rejectReason" type="textarea" :rows="4" maxlength="200" show-word-limit placeholder="请填写驳回原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="invoiceVisible = false">取消</el-button>
        <el-button :type="invoiceAction === 'ISSUED' ? 'primary' : 'danger'" :loading="saving" @click="confirmInvoice">
          {{ invoiceAction === 'ISSUED' ? '确认开票' : '确认驳回' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.page-header h2 {
  margin: 0;
}

.page-header p {
  margin: 6px 0 0;
  color: #909399;
  font-size: 13px;
}

.table-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.muted {
  color: #909399;
  font-size: 12px;
}

.pagination-bar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 16px;
  margin-top: 16px;
  color: #606266;
  font-size: 13px;
}

.form-hint {
  margin-left: 12px;
  color: #909399;
  font-size: 12px;
}

.dialog-summary {
  margin-bottom: 16px;
}

.dialog-form {
  margin-top: 16px;
}

.reconcile-filter {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 24px;
}

.summary-item {
  padding: 18px;
  text-align: center;
  background: #f8fafc;
  border: 1px solid #ebeef5;
  border-radius: 8px;
}

.summary-value {
  color: #409eff;
  font-size: 24px;
  font-weight: 600;
}

.summary-value.warning {
  color: #e6a23c;
}

.summary-value.success {
  color: #67c23a;
}

.summary-value.danger,
.danger {
  color: #f56c6c;
}

.summary-label {
  margin: 6px 0;
  color: #606266;
  font-size: 13px;
}

.section-title {
  margin: 20px 0 10px;
  color: #303133;
  font-size: 15px;
  font-weight: 600;
}

@media (max-width: 1100px) {
  .summary-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .table-toolbar,
  .reconcile-filter {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .summary-grid {
    grid-template-columns: 1fr;
  }
}
</style>
