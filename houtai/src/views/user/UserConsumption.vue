<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElTable, ElTableColumn, ElButton, ElTag, ElInput, ElPagination, ElDialog, ElTabs, ElTabPane, ElMessage } from 'element-plus'
import { Search, Refresh, View } from '@element-plus/icons-vue'
import request from '@/api/request'

const loading = ref(false)
const tableData = ref<any[]>([])
const page = ref(1)
const pageSize = ref(20)
const total = ref(0)
const searchForm = reactive({ keyword: '' })

const summary = reactive({ consumerCount: 0, totalPaid: 0, orderCount: 0, coinFlow: 0 })

const detailVisible = ref(false)
const detailLoading = ref(false)
const detailTab = ref('orders')
const detail = ref<any>(null)

/** 分转元 */
const yuan = (fen: any) => (Number(fen || 0) / 100).toFixed(2)

const orderStatusText = (status: string) => {
  const map: Record<string, string> = { FULFILLED: '已支付', REFUNDED: '已退款', CLOSED: '已关闭', PENDING: '待支付', PAID: '已支付' }
  return map[status] || status || '-'
}

const orderStatusType = (status: string) => {
  if (status === 'FULFILLED' || status === 'PAID') return 'success'
  if (status === 'REFUNDED') return 'warning'
  if (status === 'CLOSED') return 'info'
  return ''
}

onMounted(() => {
  loadSummary()
  loadData()
})

const loadSummary = async () => {
  try {
    const data: any = await request.get('/user-consumption/summary')
    if (data && data.success) {
      summary.consumerCount = data.consumerCount || 0
      summary.totalPaid = data.totalPaid || 0
      summary.orderCount = data.orderCount || 0
      summary.coinFlow = data.coinFlow || 0
    }
  } catch (e) {
    console.error('加载消费汇总失败:', e)
  }
}

const loadData = async () => {
  loading.value = true
  try {
    const params: any = { page: page.value, pageSize: pageSize.value }
    if (searchForm.keyword) params.keyword = searchForm.keyword.trim()
    const data: any = await request.get('/user-consumption', { params })
    if (data && data.success) {
      tableData.value = data.list || []
      total.value = data.total || 0
    } else {
      ElMessage.error('加载用户消费数据失败')
    }
  } catch (e) {
    console.error('加载用户消费数据失败:', e)
    ElMessage.error('加载用户消费数据失败')
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  page.value = 1
  loadData()
}

const handleReset = () => {
  searchForm.keyword = ''
  page.value = 1
  loadData()
}

const handlePageChange = (p: number) => {
  page.value = p
  loadData()
}

const handleSizeChange = (size: number) => {
  pageSize.value = size
  page.value = 1
  loadData()
}

const openDetail = async (row: any) => {
  detailVisible.value = true
  detailLoading.value = true
  detailTab.value = 'orders'
  detail.value = { user: row, orders: [], coinTransactions: [] }
  try {
    const data: any = await request.get(`/user-consumption/${row.userId}/detail`)
    if (data && data.success) {
      detail.value = data
    } else {
      ElMessage.error(data?.message || '加载消费明细失败')
    }
  } catch (e) {
    console.error('加载消费明细失败:', e)
    ElMessage.error('加载消费明细失败')
  } finally {
    detailLoading.value = false
  }
}
</script>

<template>
  <div class="page-container">
    <div class="page-header"><h2>用户消费</h2></div>

    <div class="stat-cards">
      <div class="stat-card">
        <div class="stat-label">消费用户数</div>
        <div class="stat-value">{{ summary.consumerCount }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">累计实付金额</div>
        <div class="stat-value amount">¥{{ yuan(summary.totalPaid) }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">已支付订单数</div>
        <div class="stat-value">{{ summary.orderCount }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">金币流水累计</div>
        <div class="stat-value">{{ summary.coinFlow }}</div>
      </div>
    </div>

    <div class="card-container">
      <div class="filter-bar">
        <el-input v-model="searchForm.keyword" placeholder="用户ID / 用户名 / 昵称" clearable style="width: 240px" @keyup.enter="handleSearch" />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
        <span class="filter-tip">默认按累计消费倒序展示有消费的用户，搜索可查看任意用户</span>
      </div>

      <el-table :data="tableData" v-loading="loading" stripe style="margin-top: 16px">
        <el-table-column prop="userId" label="用户ID" width="100" />
        <el-table-column prop="username" label="用户名" min-width="120" />
        <el-table-column prop="nickname" label="昵称" min-width="120" />
        <el-table-column label="金币余额" width="110">
          <template #default="{ row }"><span class="coin-value">{{ row.coins ?? 0 }}</span></template>
        </el-table-column>
        <el-table-column label="累计消费" width="130">
          <template #default="{ row }"><span class="amount">¥{{ yuan(row.payTotal) }}</span></template>
        </el-table-column>
        <el-table-column prop="orderCount" label="订单数" width="90" />
        <el-table-column label="最近消费时间" width="180">
          <template #default="{ row }">{{ row.lastPaidAt ? String(row.lastPaidAt).replace('T', ' ').slice(0, 19) : '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :icon="View" @click="openDetail(row)">消费明细</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrapper">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total,sizes,prev,pager,next"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </div>

    <el-dialog v-model="detailVisible" title="消费明细" width="900px" destroy-on-close>
      <div v-loading="detailLoading">
        <div class="detail-summary" v-if="detail && detail.user">
          <div class="detail-item"><span class="label">用户</span><span class="value">{{ detail.user.nickname || detail.user.username }}（ID: {{ detail.user.userId }}）</span></div>
          <div class="detail-item"><span class="label">金币余额</span><span class="value coin-value">{{ detail.user.coins ?? 0 }}</span></div>
          <div class="detail-item"><span class="label">累计消费</span><span class="value amount">¥{{ yuan(detail.user.payTotal) }}</span></div>
          <div class="detail-item"><span class="label">订单数</span><span class="value">{{ detail.user.orderCount ?? 0 }}</span></div>
        </div>

        <el-tabs v-model="detailTab">
          <el-tab-pane label="消费订单" name="orders">
            <el-table :data="detail?.orders || []" size="small" max-height="360">
              <el-table-column prop="orderId" label="订单号" min-width="200" />
              <el-table-column prop="itemName" label="商品" min-width="150" />
              <el-table-column label="实付" width="110">
                <template #default="{ row }"><span class="amount">¥{{ yuan(row.payAmount) }}</span></template>
              </el-table-column>
              <el-table-column label="退款" width="100">
                <template #default="{ row }">{{ Number(row.refundAmount || 0) > 0 ? '¥' + yuan(row.refundAmount) : '-' }}</template>
              </el-table-column>
              <el-table-column label="金币" width="90">
                <template #default="{ row }">{{ row.coinAmount ?? 0 }}</template>
              </el-table-column>
              <el-table-column label="状态" width="100">
                <template #default="{ row }"><el-tag size="small" :type="orderStatusType(row.status)">{{ orderStatusText(row.status) }}</el-tag></template>
              </el-table-column>
              <el-table-column label="支付时间" width="170">
                <template #default="{ row }">{{ row.paidAt ? String(row.paidAt).replace('T', ' ').slice(0, 19) : '-' }}</template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <el-tab-pane label="金币流水" name="coins">
            <el-table :data="detail?.coinTransactions || []" size="small" max-height="360">
              <el-table-column prop="bizType" label="类型" width="150" />
              <el-table-column label="金币变动" width="120">
                <template #default="{ row }">
                  <span :class="Number(row.delta) >= 0 ? 'plus' : 'minus'">{{ Number(row.delta) > 0 ? '+' + row.delta : row.delta }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="remark" label="备注" min-width="200" />
              <el-table-column label="时间" width="170">
                <template #default="{ row }">{{ row.createdAt ? String(row.createdAt).replace('T', ' ').slice(0, 19) : '-' }}</template>
              </el-table-column>
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.stat-cards {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}
.stat-card {
  background: #fff;
  border: 1px solid #ebeef5;
  border-radius: 10px;
  padding: 16px 18px;
}
.stat-label { font-size: 13px; color: #909399; }
.stat-value { margin-top: 8px; font-size: 24px; font-weight: 700; color: #303133; }
.amount { color: #e6a23c; }
.coin-value { color: #f5b301; font-weight: 600; }
.plus { color: #67c23a; font-weight: 600; }
.minus { color: #f56c6c; font-weight: 600; }
.filter-tip { font-size: 12px; color: #909399; margin-left: 8px; }
.pagination-wrapper { display: flex; justify-content: flex-end; margin-top: 16px; }
.detail-summary {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 24px;
  padding: 12px 16px;
  background: #f7f8fa;
  border-radius: 8px;
  margin-bottom: 12px;
}
.detail-item { display: flex; align-items: center; gap: 8px; font-size: 13px; }
.detail-item .label { color: #909399; width: 72px; flex-shrink: 0; }
.detail-item .value { color: #303133; font-weight: 500; }
</style>
