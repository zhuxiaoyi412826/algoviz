<template>
  <div class="coin-transaction">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>📜 金币流水审计</span>
          <div>
            <el-button type="primary" size="small" @click="openAdjust">人工发放/扣减</el-button>
            <el-button size="small" @click="loadData">刷新</el-button>
          </div>
        </div>
      </template>

      <!-- 汇总卡片 -->
      <el-row :gutter="20" style="margin-bottom: 16px;">
        <el-col :span="8">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-label">收入合计</div>
            <div class="stat-value stat-earned">+{{ summary.earned || 0 }}<el-icon class="coin-unit"><Coin /></el-icon></div>
          </el-card>
        </el-col>
        <el-col :span="8">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-label">支出合计</div>
            <div class="stat-value stat-spent">-{{ summary.spent || 0 }}<el-icon class="coin-unit"><Coin /></el-icon></div>
          </el-card>
        </el-col>
        <el-col :span="8">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-label">匹配流水条数</div>
            <div class="stat-value">{{ total }}</div>
          </el-card>
        </el-col>
      </el-row>

      <!-- 筛选栏 -->
      <div class="filter-bar">
        <el-input v-model="filters.userId" placeholder="用户ID" clearable style="width: 120px" @keyup.enter="handleSearch" />
        <el-select v-model="filters.bizType" placeholder="业务类型" clearable style="width: 160px" @change="handleSearch">
          <el-option v-for="type in bizTypes" :key="type" :label="bizTypeLabel(type)" :value="type" />
        </el-select>
        <el-input
          v-model="filters.keyword"
          placeholder="用户名/备注/来源ID"
          clearable
          style="width: 200px"
          @keyup.enter="handleSearch"
        />
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 260px"
          @change="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </div>

      <el-table :data="transactions" border stripe style="width: 100%; margin-top: 16px" v-loading="loading">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="userId" label="用户ID" width="90" />
        <el-table-column prop="username" label="用户名" min-width="130" show-overflow-tooltip />
        <el-table-column label="业务类型" width="140" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="bizTypeTag(row.bizType)">{{ bizTypeLabel(row.bizType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="金币变动" width="120" align="center">
          <template #default="{ row }">
            <span :class="Number(row.delta) >= 0 ? 'delta-earned' : 'delta-spent'">
              {{ Number(row.delta) >= 0 ? '+' : '' }}{{ row.delta }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="200" show-overflow-tooltip />
        <el-table-column prop="sourceId" label="来源ID" min-width="160" show-overflow-tooltip />
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrapper">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[20, 50, 100, 200]"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="(p: number) => { page = p }"
          @size-change="(s: number) => { pageSize = s; page = 1 }"
        />
      </div>
    </el-card>

    <!-- 人工调整弹窗 -->
    <el-dialog v-model="adjustVisible" title="人工发放/扣减金币" width="520px">
      <el-form :model="adjustForm" label-width="96px">
        <el-form-item label="用户">
          <el-select
            v-model="adjustForm.userId"
            filterable
            remote
            clearable
            reserve-keyword
            placeholder="输入用户名/邮箱搜索"
            :remote-method="searchUsers"
            :loading="userLoading"
            style="width: 100%"
            @change="handleUserChange"
          >
            <el-option
              v-for="user in userOptions"
              :key="user.id"
              :label="`${user.username}（ID:${user.id}，余额 ${user.coins ?? 0}）`"
              :value="user.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="当前余额" v-if="selectedUser">
          <span class="balance-text">{{ selectedUser.coins ?? 0 }}<el-icon class="coin-unit"><Coin /></el-icon></span>
        </el-form-item>
        <el-form-item label="调整方式">
          <el-radio-group v-model="adjustForm.mode">
            <el-radio value="grant">发放</el-radio>
            <el-radio value="deduct">扣减</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="数量">
          <el-input-number v-model="adjustForm.amount" :min="1" :max="1000000" :step="10" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input
            v-model="adjustForm.remark"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            placeholder="请填写调整原因，便于后续审计"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="adjusting" @click="submitAdjust">确认调整</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import dayjs from 'dayjs'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh } from '@element-plus/icons-vue'
import {
  getCoinTransactions,
  getCoinBizTypes,
  adjustUserCoins,
  searchCoinUsers
} from '@/api/coin'

const route = useRoute()
const loading = ref(false)
const transactions = ref<any[]>([])
const bizTypes = ref<string[]>([])
const summary = ref<any>({})
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const dateRange = ref<string[]>([])

const filters = reactive({
  userId: '',
  bizType: '',
  keyword: ''
})

/** 业务类型中文名 */
const BIZ_TYPE_LABELS: Record<string, string> = {
  REGISTER: '注册赠送',
  FIRST_AC: '首次通过',
  DAILY_CHECKIN: '每日打卡',
  MAKEUP_CHECKIN: '补卡',
  PUBLISH_SOLUTION: '发布题解',
  FEATURED_SOLUTION: '题解精选',
  TIP_OUT: '打赏支出',
  TIP_IN: '打赏收入',
  COIN_PURCHASE: '金币购买',
  ADMIN_ADJUST: '人工调整'
}

function bizTypeLabel(type: string) {
  return BIZ_TYPE_LABELS[type] || type
}

function bizTypeTag(type: string) {
  if (type === 'ADMIN_ADJUST') return 'warning'
  if (type === 'TIP_OUT' || type === 'COIN_PURCHASE') return 'danger'
  if (type === 'TIP_IN' || type === 'FIRST_AC') return 'success'
  return 'info'
}

function formatTime(t: string) {
  if (!t) return ''
  return String(t).replace('T', ' ').substring(0, 19)
}

// 分页变化重新请求
watch([page, pageSize], () => loadData())

async function loadData() {
  loading.value = true
  try {
    const res: any = await getCoinTransactions({
      userId: filters.userId ? Number(filters.userId) : undefined,
      bizType: filters.bizType || undefined,
      keyword: filters.keyword || undefined,
      startDate: dateRange.value?.[0] || undefined,
      endDate: dateRange.value?.[1] || undefined,
      page: page.value,
      pageSize: pageSize.value
    })
    transactions.value = res.transactions || []
    total.value = res.total || 0
    summary.value = res.summary || {}
  } catch (e: any) {
    ElMessage.error(e?.message || '加载金币流水失败')
    transactions.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function loadBizTypes() {
  try {
    const res: any = await getCoinBizTypes()
    bizTypes.value = res.bizTypes || []
  } catch (e) {
    bizTypes.value = []
  }
}

const handleSearch = () => {
  page.value = 1
  loadData()
}

const handleReset = () => {
  filters.userId = ''
  filters.bizType = ''
  filters.keyword = ''
  dateRange.value = []
  page.value = 1
  loadData()
}

// ===== 人工调整 =====
const adjustVisible = ref(false)
const adjusting = ref(false)
const userLoading = ref(false)
const userOptions = ref<any[]>([])
const selectedUser = ref<any>(null)
const adjustForm = reactive({
  userId: undefined as number | undefined,
  mode: 'grant',
  amount: 10,
  remark: ''
})

function openAdjust() {
  adjustForm.userId = undefined
  adjustForm.mode = 'grant'
  adjustForm.amount = 10
  adjustForm.remark = ''
  selectedUser.value = null
  userOptions.value = []
  adjustVisible.value = true
}

async function searchUsers(keyword: string) {
  userLoading.value = true
  try {
    const res: any = await searchCoinUsers({ keyword: keyword || undefined, page: 1, pageSize: 20 })
    userOptions.value = res.users || []
  } catch (e) {
    userOptions.value = []
  } finally {
    userLoading.value = false
  }
}

function handleUserChange(id: number) {
  selectedUser.value = userOptions.value.find(u => u.id === id) || null
}

async function submitAdjust() {
  if (!adjustForm.userId) {
    ElMessage.warning('请先选择用户')
    return
  }
  if (!adjustForm.amount || adjustForm.amount <= 0) {
    ElMessage.warning('请输入大于 0 的调整数量')
    return
  }
  const delta = adjustForm.mode === 'grant' ? adjustForm.amount : -adjustForm.amount
  try {
    await ElMessageBox.confirm(
      `确认对用户「${selectedUser.value?.username || adjustForm.userId}」${adjustForm.mode === 'grant' ? '发放' : '扣减'} ${adjustForm.amount} 金币？`,
      '人工调整确认',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  adjusting.value = true
  try {
    await adjustUserCoins({
      userId: adjustForm.userId,
      amount: delta,
      remark: adjustForm.remark || undefined
    })
    ElMessage.success('金币调整成功，已写入流水')
    adjustVisible.value = false
    page.value = 1
    loadData()
  } catch (e: any) {
    ElMessage.error(e?.message || '金币调整失败')
  } finally {
    adjusting.value = false
  }
}

onMounted(() => {
  if (route.query.range === 'today') {
    const currentDate = dayjs().format('YYYY-MM-DD')
    dateRange.value = [currentDate, currentDate]
  }
  loadBizTypes()
  loadData()
})

watch(() => route.query.range, (range) => {
  if (range !== 'today') return
  const currentDate = dayjs().format('YYYY-MM-DD')
  dateRange.value = [currentDate, currentDate]
  page.value = 1
  loadData()
})
</script>

<style scoped>
.coin-transaction {
  padding: 20px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.filter-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
.stat-card {
  text-align: center;
}
.stat-label {
  font-size: 14px;
  color: #909399;
  margin-bottom: 8px;
}
.stat-value {
  font-size: 24px;
  font-weight: 700;
  color: #303133;
}
.stat-earned {
  color: #059669;
}
.stat-spent {
  color: #dc2626;
}
.delta-earned {
  color: #059669;
  font-weight: 600;
}
.delta-spent {
  color: #dc2626;
  font-weight: 600;
}
.balance-text {
  color: #f59e0b;
  font-weight: 600;
}
</style>
