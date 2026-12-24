<script setup lang="ts">
import { ref, reactive, computed, onMounted, onBeforeUnmount, nextTick, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ElTable, ElTableColumn, ElButton, ElTag, ElDialog, ElMessage,
  ElPagination, ElInput, ElSelect, ElOption, ElMessageBox, ElForm,
  ElFormItem, ElDescriptions, ElDescriptionsItem, ElTabs, ElTabPane,
  ElDatePicker, ElRadioGroup, ElRadioButton
} from 'element-plus'
import { Search, Refresh, Edit, Check, Delete } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import dayjs from 'dayjs'
import request from '@/api/request'

interface Order {
  id: number
  orderId: string
  productId: string
  productName: string
  amount: number
  userId: number
  status: string
  refundStatus: string
  refundReason: string
  username: string
  email: string
  createTime: string
  payTime: string
  itemType?: string
}

interface RevenueSummary {
  gross: number
  refund: number
  net: number
  orderCount: number
  paidUsers: number
}

const ITEM_TYPE_LABELS: Record<string, string> = {
  MEMBERSHIP: '会员',
  COIN_RECHARGE: '金币充值',
  PROBLEM: '题目',
  PATH: '学习路径',
  OTHER: '其他'
}

const emptySummary = (): RevenueSummary => ({ gross: 0, refund: 0, net: 0, orderCount: 0, paidUsers: 0 })
const formatMoney = (value: number | string) => (Number(value || 0) / 100).toFixed(2)
const today = () => dayjs().format('YYYY-MM-DD')

const route = useRoute()
const router = useRouter()
const activeTab = ref<'orders' | 'revenue'>('orders')
const tableData = ref<Order[]>([])
const loading = ref(false)
const detailVisible = ref(false)
const refundDialogVisible = ref(false)
const currentOrder = ref<Order | null>(null)
const rejectReason = ref('')

const searchForm = reactive({ keyword: '', status: '', refundStatus: '', itemType: '', timeType: 'create' })
const orderDateRange = ref<string[]>([])
const page = ref(1)
const pageSize = ref(10)
const total = ref(0)

const stats = ref({
  totalCount: 0,
  pendingCount: 0,
  successCount: 0,
  appliedRefundCount: 0,
  refundedCount: 0,
  totalAmount: 0,
  successAmount: 0
})

const revenueLoading = ref(false)
const revenueRange = ref('30d')
const revenueItemType = ref('')
const revenueDateRange = ref<string[]>([dayjs().subtract(29, 'day').format('YYYY-MM-DD'), today()])
const revenueToday = ref<RevenueSummary>(emptySummary())
const revenueSummary = ref<RevenueSummary>(emptySummary())
const revenueTrend = ref<any[]>([])
const revenueCategories = ref<any[]>([])
const revenueTrendRange = ref<string[]>([])
const trendChartRef = ref<HTMLDivElement>()
const categoryChartRef = ref<HTMLDivElement>()
let trendChart: echarts.ECharts | undefined
let categoryChart: echarts.ECharts | undefined

const revenueGroupBy = computed(() => (revenueRange.value === '1y' || revenueRange.value === 'all') ? 'month' : 'day')
const revenueRangeText = computed(() => {
  if (revenueRange.value === 'all') {
    const [start, end] = revenueTrendRange.value
    return start && end ? `全部时间 ${start} 至 ${end}` : '全部时间'
  }
  const [start, end] = revenueDateRange.value
  return start && end ? `${start} 至 ${end}` : '当前筛选范围'
})

const getItemTypeLabel = (type?: string) => ITEM_TYPE_LABELS[type || 'OTHER'] || ITEM_TYPE_LABELS.OTHER
const resolveItemType = (row: Order) => {
  if (row.itemType && ITEM_TYPE_LABELS[row.itemType]) return row.itemType
  const prefix = row.productId?.split(':')[0]
  return prefix && ITEM_TYPE_LABELS[prefix] ? prefix : 'OTHER'
}

const loadData = async () => {
  loading.value = true
  try {
    const params: any = { page: page.value, pageSize: pageSize.value, timeType: searchForm.timeType }
    if (searchForm.keyword) params.keyword = searchForm.keyword
    if (searchForm.status) params.status = searchForm.status
    if (searchForm.refundStatus) params.refundStatus = searchForm.refundStatus
    if (searchForm.itemType) params.itemType = searchForm.itemType
    if (orderDateRange.value?.length === 2) {
      params.startDate = orderDateRange.value[0]
      params.endDate = orderDateRange.value[1]
    }

    const data: any = await request.get('/orders', { params })
    if (data.success) {
      tableData.value = (data.orders || []).map((item: any) => ({
        ...item,
        refundStatus: item.refundStatus || 'NONE',
        refundReason: item.refundReason || '',
        username: item.username || '',
        email: item.email || ''
      }))
      total.value = Number(data.count || 0)
    } else {
      ElMessage.error(data.message || '加载订单失败')
    }
  } catch (error) {
    console.error('加载订单失败:', error)
  } finally {
    loading.value = false
  }
}

const loadStats = async () => {
  try {
    const data: any = await request.get('/orders/stats')
    if (data.success) stats.value = data
  } catch (error) {
    console.error('加载统计数据失败:', error)
  }
}

const setRevenueRange = (range: string) => {
  revenueRange.value = range
  const end = dayjs()
  if (range === 'today') {
    revenueDateRange.value = [today(), today()]
  } else if (range === '7d') {
    revenueDateRange.value = [end.subtract(6, 'day').format('YYYY-MM-DD'), today()]
  } else if (range === '30d') {
    revenueDateRange.value = [end.subtract(29, 'day').format('YYYY-MM-DD'), today()]
  } else if (range === '1y') {
    revenueDateRange.value = [end.subtract(11, 'month').startOf('month').format('YYYY-MM-DD'), today()]
  } else if (range === 'all') {
    revenueDateRange.value = []
  }
}

const loadRevenue = async () => {
  const allTime = revenueRange.value === 'all'
  if (!allTime && revenueDateRange.value?.length !== 2) {
    ElMessage.warning('请选择完整的统计日期范围')
    return
  }
  revenueLoading.value = true
  try {
    const params: any = {
      itemType: revenueItemType.value || undefined,
      groupBy: revenueGroupBy.value
    }
    if (!allTime) {
      params.startDate = revenueDateRange.value[0]
      params.endDate = revenueDateRange.value[1]
    }
    const data: any = await request.get('/orders/revenue', { params })
    if (!data.success) {
      ElMessage.error(data.message || '加载收入统计失败')
      return
    }
    revenueToday.value = { ...emptySummary(), ...(data.today || {}) }
    revenueSummary.value = { ...emptySummary(), ...(data.summary || {}) }
    revenueTrend.value = data.trend || []
    revenueCategories.value = data.categories || []
    revenueTrendRange.value = [String(data.startDate || ''), String(data.endDate || '')]
    await nextTick()
    renderRevenueCharts()
  } catch (error) {
    console.error('加载收入统计失败:', error)
  } finally {
    revenueLoading.value = false
  }
}

const buildTrendData = () => {
  const [startDate, endDate] = revenueTrendRange.value
  if (!startDate || !endDate) return []
  const dataMap = new Map(revenueTrend.value.map(item => [String(item.date), item]))
  const result: any[] = []
  let cursor = dayjs(startDate)
  const end = dayjs(endDate)
  const unit = revenueGroupBy.value === 'month' ? 'month' : 'day'
  const format = unit === 'month' ? 'YYYY-MM' : 'YYYY-MM-DD'
  while (cursor.isBefore(end) || cursor.isSame(end, unit)) {
    const key = cursor.format(format)
    result.push({ date: key, gross: 0, refund: 0, net: 0, ...(dataMap.get(key) || {}) })
    cursor = cursor.add(1, unit)
  }
  return result
}

const renderRevenueCharts = () => {
  if (trendChartRef.value) {
    trendChart?.dispose()
    trendChart = echarts.init(trendChartRef.value)
    const rows = buildTrendData()
    trendChart.setOption({
      color: ['#409eff', '#f56c6c', '#67c23a'],
      tooltip: {
        trigger: 'axis',
        valueFormatter: (value: any) => `¥${Number(value || 0).toFixed(2)}`
      },
      legend: { data: ['实收', '退款', '净收入'], top: 0 },
      grid: { left: 64, right: 24, top: 46, bottom: 42 },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: rows.map(item => revenueGroupBy.value === 'month' ? dayjs(item.date).format('YYYY年M月') : dayjs(item.date).format('M/D'))
      },
      yAxis: { type: 'value', name: '金额（元）', splitLine: { lineStyle: { type: 'dashed' } } },
      series: [
        { name: '实收', type: 'line', smooth: true, showSymbol: false, data: rows.map(item => Number(item.gross || 0) / 100) },
        { name: '退款', type: 'line', smooth: true, showSymbol: false, data: rows.map(item => Number(item.refund || 0) / 100) },
        { name: '净收入', type: 'line', smooth: true, showSymbol: false, areaStyle: { opacity: 0.08 }, data: rows.map(item => Number(item.net || 0) / 100) }
      ]
    })
  }

  if (categoryChartRef.value) {
    categoryChart?.dispose()
    categoryChart = echarts.init(categoryChartRef.value)
    const categories = revenueCategories.value.filter(item => Number(item.gross || 0) > 0)
    categoryChart.setOption({
      color: ['#409eff', '#e6a23c', '#67c23a', '#909399', '#b88230'],
      tooltip: {
        trigger: 'item',
        formatter: (params: any) => `${params.name}<br/>实收：¥${Number(params.value || 0).toFixed(2)}<br/>占比：${params.percent}%<br/><span style="color:#909399">点击查看订单</span>`
      },
      legend: { bottom: 0, type: 'scroll' },
      series: [{
        type: 'pie',
        radius: ['42%', '68%'],
        center: ['50%', '44%'],
        label: { formatter: '{b}\n{d}%' },
        data: categories.map(item => ({
          name: getItemTypeLabel(item.itemType),
          value: Number(item.gross || 0) / 100,
          itemType: item.itemType
        }))
      }],
      graphic: categories.length === 0 ? [{
        type: 'text', left: 'center', top: '42%',
        style: { text: '当前范围暂无实收', fill: '#909399', fontSize: 14 }
      }] : []
    })
    categoryChart.off('click')
    categoryChart.on('click', (params: any) => {
      if (params.data?.itemType) openCategoryOrders(params.data.itemType)
    })
  }
}

const resizeCharts = () => {
  trendChart?.resize()
  categoryChart?.resize()
}

const handleSearch = () => {
  page.value = 1
  loadData()
}

const handleReset = () => {
  Object.assign(searchForm, { keyword: '', status: '', refundStatus: '', itemType: '', timeType: 'create' })
  orderDateRange.value = []
  page.value = 1
  loadData()
}

const handleRevenueRangeChange = () => {
  if (revenueRange.value !== 'custom') {
    setRevenueRange(revenueRange.value)
    loadRevenue()
  }
}

const handleRevenueSearch = () => {
  if (revenueRange.value === 'all') {
    loadRevenue()
    return
  }
  if (revenueRange.value !== 'custom' && revenueDateRange.value?.length === 2) {
    const expectedEnd = today()
    if (revenueDateRange.value[1] !== expectedEnd) revenueRange.value = 'custom'
  }
  loadRevenue()
}

const handleRevenueReset = () => {
  revenueItemType.value = ''
  setRevenueRange('30d')
  loadRevenue()
}

const openCategoryOrders = (itemType: string) => {
  const [startDate, endDate] = revenueRange.value === 'all' ? revenueTrendRange.value : revenueDateRange.value
  router.push({
    path: '/order/list',
    query: {
      tab: 'orders',
      itemType,
      timeType: 'pay',
      startDate,
      endDate
    }
  })
}

const handleTabChange = (tab: string | number) => {
  if (tab === 'revenue') {
    router.replace({ path: '/order/list', query: { tab: 'revenue', range: revenueRange.value === 'custom' ? '30d' : revenueRange.value } })
  } else {
    router.replace({ path: '/order/list', query: { tab: 'orders' } })
  }
}

const loadFromRoute = () => {
  const tab = route.query.tab === 'revenue' ? 'revenue' : 'orders'
  activeTab.value = tab
  if (tab === 'revenue') {
    const range = String(route.query.range || '30d')
    if (range === 'custom' && route.query.startDate && route.query.endDate) {
      revenueRange.value = 'custom'
      revenueDateRange.value = [String(route.query.startDate), String(route.query.endDate)]
    } else {
      setRevenueRange(['today', '7d', '30d', '1y', 'all'].includes(range) ? range : '30d')
    }
    revenueItemType.value = String(route.query.itemType || '')
    loadRevenue()
    return
  }

  searchForm.itemType = String(route.query.itemType || '')
  searchForm.status = String(route.query.status || '')
  searchForm.refundStatus = String(route.query.refundStatus || '')
  searchForm.timeType = String(route.query.timeType || 'create')
  if (route.query.startDate && route.query.endDate) {
    orderDateRange.value = [String(route.query.startDate), String(route.query.endDate)]
  } else if (route.query.range === 'today') {
    orderDateRange.value = [today(), today()]
  } else {
    orderDateRange.value = []
  }
  page.value = 1
  loadData()
}

watch(() => route.fullPath, loadFromRoute)

const handleView = (row: Order) => {
  currentOrder.value = row
  detailVisible.value = true
}

const handleApproveRefund = (row: Order) => {
  currentOrder.value = row
  ElMessageBox.confirm('确定要同意该退款申请吗？', '提示', { type: 'warning' }).then(async () => {
    try {
      const data: any = await request.put(`/orders/${row.orderId}/refund/approve`)
      if (data.success) {
        ElMessage.success('退款成功')
        loadData()
        loadStats()
      } else {
        ElMessage.error(data.message || '退款失败')
      }
    } catch (error) {
      ElMessage.error('退款失败')
    }
  }).catch(() => {})
}

const handleRejectRefund = (row: Order) => {
  currentOrder.value = row
  rejectReason.value = ''
  refundDialogVisible.value = true
}

const confirmReject = async () => {
  if (!currentOrder.value) return
  try {
    const data: any = await request.put(`/orders/${currentOrder.value.orderId}/refund/reject`, { reason: rejectReason.value })
    if (data.success) {
      ElMessage.success('已拒绝退款申请')
      refundDialogVisible.value = false
      loadData()
    } else {
      ElMessage.error(data.message || '操作失败')
    }
  } catch (error) {
    ElMessage.error('操作失败')
  }
}

const getStatusLabel = (status: string) => ({
  PENDING: '待支付', SUCCESS: '已支付', REFUNDED: '已退款', CLOSED: '已关闭'
} as Record<string, string>)[status] || status

const getStatusType = (status: string): 'success' | 'warning' | 'info' | 'danger' => ({
  PENDING: 'warning', SUCCESS: 'success', REFUNDED: 'info', CLOSED: 'info'
} as Record<string, 'success' | 'warning' | 'info' | 'danger'>)[status] || 'info'

const getRefundStatusLabel = (status: string) => ({
  NONE: '无', APPLIED: '待审核', PROCESSING: '退款中', REFUNDED: '已退款', REJECTED: '已拒绝', FAILED: '退款失败'
} as Record<string, string>)[status] || status

const getRefundStatusType = (status: string): 'success' | 'warning' | 'info' | 'danger' => ({
  NONE: 'info', APPLIED: 'warning', PROCESSING: 'warning', REFUNDED: 'success', REJECTED: 'danger', FAILED: 'danger'
} as Record<string, 'success' | 'warning' | 'info' | 'danger'>)[status] || 'info'

onMounted(() => {
  loadStats()
  loadFromRoute()
  window.addEventListener('resize', resizeCharts)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeCharts)
  trendChart?.dispose()
  categoryChart?.dispose()
})
</script>

<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2>订单管理</h2>
        <p v-if="activeTab === 'revenue'" class="page-note">收入包含模拟支付；金币支付不计入人民币收入，退款按退款日期冲减。</p>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="order-tabs" @tab-change="handleTabChange">
      <el-tab-pane label="订单列表" name="orders">
        <div class="stats-card">
          <div class="stat-item"><div class="stat-value">{{ stats.totalCount }}</div><div class="stat-label">订单总数</div></div>
          <div class="stat-item"><div class="stat-value warning">{{ stats.pendingCount }}</div><div class="stat-label">待支付</div></div>
          <div class="stat-item"><div class="stat-value success">{{ stats.successCount }}</div><div class="stat-label">已支付</div></div>
          <div class="stat-item"><div class="stat-value danger">{{ stats.appliedRefundCount }}</div><div class="stat-label">待退款</div></div>
          <div class="stat-item"><div class="stat-value info">¥{{ formatMoney(stats.successAmount) }}</div><div class="stat-label">已支付金额</div></div>
        </div>

        <div class="card-container">
          <div class="filter-bar">
            <el-input v-model="searchForm.keyword" placeholder="订单号/商品名称/用户名" clearable style="width: 200px" @keyup.enter="handleSearch" />
            <el-select v-model="searchForm.itemType" placeholder="商品分类" clearable style="width: 130px">
              <el-option v-for="(label, value) in ITEM_TYPE_LABELS" :key="value" :label="label" :value="value" />
            </el-select>
            <el-select v-model="searchForm.status" placeholder="订单状态" clearable style="width: 120px">
              <el-option label="待支付" value="PENDING" />
              <el-option label="已支付" value="SUCCESS" />
              <el-option label="已退款" value="REFUNDED" />
              <el-option label="已关闭" value="CLOSED" />
            </el-select>
            <el-select v-model="searchForm.refundStatus" placeholder="退款状态" clearable style="width: 120px">
              <el-option label="待审核" value="APPLIED" />
              <el-option label="退款中" value="PROCESSING" />
              <el-option label="已退款" value="REFUNDED" />
              <el-option label="已拒绝" value="REJECTED" />
            </el-select>
            <el-select v-model="searchForm.timeType" style="width: 120px">
              <el-option label="创建时间" value="create" />
              <el-option label="支付时间" value="pay" />
              <el-option label="退款时间" value="refund" />
            </el-select>
            <el-date-picker v-model="orderDateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 250px" />
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </div>

          <el-table :data="tableData" v-loading="loading" stripe style="margin-top:16px">
            <el-table-column prop="orderId" label="订单号" min-width="180" show-overflow-tooltip />
            <el-table-column prop="productName" label="商品名称" min-width="150" show-overflow-tooltip />
            <el-table-column label="分类" width="105">
              <template #default="{ row }"><el-tag size="small" effect="plain">{{ getItemTypeLabel(resolveItemType(row)) }}</el-tag></template>
            </el-table-column>
            <el-table-column prop="amount" label="金额" width="100">
              <template #default="{ row }">¥{{ formatMoney(row.amount) }}</template>
            </el-table-column>
            <el-table-column prop="username" label="用户" width="120" show-overflow-tooltip />
            <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
            <el-table-column prop="status" label="订单状态" width="100">
              <template #default="{ row }"><el-tag :type="getStatusType(row.status)" size="small">{{ getStatusLabel(row.status) }}</el-tag></template>
            </el-table-column>
            <el-table-column prop="refundStatus" label="退款状态" width="100">
              <template #default="{ row }"><el-tag :type="getRefundStatusType(row.refundStatus)" size="small">{{ getRefundStatusLabel(row.refundStatus) }}</el-tag></template>
            </el-table-column>
            <el-table-column prop="createTime" label="创建时间" width="160" />
            <el-table-column label="操作" width="200" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" link :icon="Edit" @click="handleView(row)">详情</el-button>
                <template v-if="row.refundStatus === 'APPLIED'">
                  <el-button type="success" link :icon="Check" @click="handleApproveRefund(row)">同意退款</el-button>
                  <el-button type="danger" link :icon="Delete" @click="handleRejectRefund(row)">拒绝</el-button>
                </template>
              </template>
            </el-table-column>
          </el-table>

          <div class="pagination-wrapper">
            <el-pagination
              v-model:current-page="page"
              v-model:page-size="pageSize"
              :total="total"
              :page-sizes="[10, 20, 50, 100]"
              layout="total,sizes,prev,pager,next,jumper"
              @current-change="loadData"
              @size-change="() => { page = 1; loadData() }"
            />
          </div>
        </div>
      </el-tab-pane>

      <el-tab-pane label="总收入" name="revenue">
        <div v-loading="revenueLoading" class="revenue-panel">
          <div class="revenue-stats">
            <div class="revenue-card today-card">
              <div class="stat-label">今日净收入</div>
              <div class="revenue-value primary">¥{{ formatMoney(revenueToday.net) }}</div>
              <div class="revenue-sub">实收 ¥{{ formatMoney(revenueToday.gross) }} · 退款 ¥{{ formatMoney(revenueToday.refund) }}</div>
            </div>
            <div class="revenue-card">
              <div class="stat-label">查询期实收</div>
              <div class="revenue-value">¥{{ formatMoney(revenueSummary.gross) }}</div>
              <div class="revenue-sub">{{ revenueRangeText }}</div>
            </div>
            <div class="revenue-card">
              <div class="stat-label">查询期退款</div>
              <div class="revenue-value danger">¥{{ formatMoney(revenueSummary.refund) }}</div>
              <div class="revenue-sub">按实际退款时间统计</div>
            </div>
            <div class="revenue-card">
              <div class="stat-label">查询期净收入</div>
              <div class="revenue-value success">¥{{ formatMoney(revenueSummary.net) }}</div>
              <div class="revenue-sub">{{ revenueSummary.orderCount }} 笔订单 · {{ revenueSummary.paidUsers }} 位付费用户</div>
            </div>
          </div>

          <div class="card-container revenue-filter">
            <el-radio-group v-model="revenueRange" @change="handleRevenueRangeChange">
              <el-radio-button value="today">今日</el-radio-button>
              <el-radio-button value="7d">近7天</el-radio-button>
              <el-radio-button value="30d">近30天</el-radio-button>
              <el-radio-button value="1y">近一年</el-radio-button>
              <el-radio-button value="all">全部</el-radio-button>
              <el-radio-button value="custom">自定义</el-radio-button>
            </el-radio-group>
            <el-date-picker v-model="revenueDateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" :disabled="revenueRange === 'all'" style="width: 260px" @change="revenueRange = 'custom'" />
            <el-select v-model="revenueItemType" placeholder="全部商品分类" clearable style="width: 150px">
              <el-option v-for="(label, value) in ITEM_TYPE_LABELS" :key="value" :label="label" :value="value" />
            </el-select>
            <el-button type="primary" :icon="Search" @click="handleRevenueSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleRevenueReset">重置</el-button>
          </div>

          <div class="chart-grid">
            <div class="card-container chart-card trend-card">
              <div class="chart-header"><h3>收入趋势</h3><span>{{ revenueGroupBy === 'month' ? '按月' : '按日' }}统计</span></div>
              <div ref="trendChartRef" class="revenue-chart" />
            </div>
            <div class="card-container chart-card">
              <div class="chart-header"><h3>商品实收构成</h3><span>点击扇区查看订单</span></div>
              <div ref="categoryChartRef" class="revenue-chart" />
            </div>
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="detailVisible" title="订单详情" width="600px">
      <el-descriptions :column="2" border v-if="currentOrder">
        <el-descriptions-item label="订单号">{{ currentOrder.orderId }}</el-descriptions-item>
        <el-descriptions-item label="商品名称">{{ currentOrder.productName }}</el-descriptions-item>
        <el-descriptions-item label="商品分类">{{ getItemTypeLabel(resolveItemType(currentOrder)) }}</el-descriptions-item>
        <el-descriptions-item label="金额">¥{{ formatMoney(currentOrder.amount) }}</el-descriptions-item>
        <el-descriptions-item label="订单状态"><el-tag :type="getStatusType(currentOrder.status)">{{ getStatusLabel(currentOrder.status) }}</el-tag></el-descriptions-item>
        <el-descriptions-item label="退款状态"><el-tag :type="getRefundStatusType(currentOrder.refundStatus)">{{ getRefundStatusLabel(currentOrder.refundStatus) }}</el-tag></el-descriptions-item>
        <el-descriptions-item label="退款原因">{{ currentOrder.refundReason || '-' }}</el-descriptions-item>
        <el-descriptions-item label="用户名">{{ currentOrder.username }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ currentOrder.email }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ currentOrder.createTime }}</el-descriptions-item>
        <el-descriptions-item label="支付时间">{{ currentOrder.payTime || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>

    <el-dialog v-model="refundDialogVisible" title="拒绝退款申请" width="400px">
      <el-form>
        <el-form-item label="拒绝原因" required><el-input v-model="rejectReason" type="textarea" :rows="4" placeholder="请输入拒绝原因" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="refundDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmReject">确定拒绝</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-header { display: flex; align-items: center; justify-content: space-between; }
.page-header h2 { margin-bottom: 0; }
.page-note { margin: 8px 0 0; color: #909399; font-size: 13px; }
.order-tabs { margin-top: 12px; }
.stats-card, .revenue-stats { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 16px; margin-bottom: 16px; }
.stat-item, .revenue-card { background: #fff; padding: 18px 16px; border: 1px solid #ebeef5; border-radius: 8px; text-align: center; }
.stat-value { font-size: 24px; font-weight: 600; color: #303133; }
.stat-value.warning, .revenue-value.danger { color: #e6a23c; }
.stat-value.success, .revenue-value.success { color: #67c23a; }
.stat-value.danger { color: #f56c6c; }
.stat-value.info, .revenue-value.primary { color: #409eff; }
.stat-label { font-size: 14px; color: #909399; margin-top: 4px; }
.pagination-wrapper { display: flex; justify-content: flex-end; margin-top: 16px; }
.revenue-stats { grid-template-columns: repeat(4, minmax(0, 1fr)); }
.revenue-card { text-align: left; position: relative; overflow: hidden; }
.revenue-card.today-card { border-top: 3px solid #409eff; }
.revenue-value { margin-top: 10px; color: #303133; font-size: 28px; line-height: 1.2; font-weight: 650; font-variant-numeric: tabular-nums; }
.revenue-sub { margin-top: 10px; min-height: 18px; color: #909399; font-size: 12px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.revenue-filter { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; margin-bottom: 16px; }
.chart-grid { display: grid; grid-template-columns: minmax(0, 1.8fr) minmax(340px, 1fr); gap: 16px; }
.chart-card { min-width: 0; }
.chart-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px; }
.chart-header h3 { margin: 0; color: #303133; font-size: 16px; }
.chart-header span { color: #909399; font-size: 12px; }
.revenue-chart { width: 100%; height: 380px; }
.filter-bar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
@media (max-width: 1400px) {
  .stats-card { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .revenue-stats { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .chart-grid { grid-template-columns: 1fr; }
}
@media (max-width: 760px) {
  .stats-card, .revenue-stats { grid-template-columns: 1fr; }
  .revenue-chart { height: 320px; }
}
</style>
