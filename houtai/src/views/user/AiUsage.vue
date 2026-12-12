<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import {
  ElCard, ElRow, ElCol, ElTable, ElTableColumn, ElButton, ElTag, ElDatePicker,
  ElPagination, ElMessage, ElMessageBox, ElEmpty
} from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { aiUsageApi } from '@/api/aiUsage'

const loading = ref(false)
const userLoading = ref(false)
const logLoading = ref(false)

// 时间范围：YYYY-MM-DD HH:mm:ss
const range = ref<string[]>([])
const filterUserId = ref<number | null>(null)

const summary = ref<any>({
  calls: 0, promptTokens: 0, completionTokens: 0, totalTokens: 0,
  failedCalls: 0, todayCalls: 0, todayTokens: 0
})
const users = ref<any[]>([])
const models = ref<any[]>([])
const logs = ref<any[]>([])

const userPage = ref(1)
const userPageSize = ref(20)
const userTotal = ref(0)
const logPage = ref(1)
const logPageSize = ref(20)
const logTotal = ref(0)

const dayRange = (daysBack: number): [Date, Date] => {
  const end = new Date()
  const start = new Date()
  start.setDate(start.getDate() - daysBack)
  start.setHours(0, 0, 0, 0)
  end.setHours(23, 59, 59, 999)
  return [start, end]
}

const shortcuts = [
  { text: '今天', value: () => dayRange(0) },
  { text: '最近 7 天', value: () => dayRange(6) },
  { text: '最近 30 天', value: () => dayRange(29) }
]

const rangeParams = () => {
  const params: any = {}
  if (range.value && range.value.length === 2) {
    params.startAt = range.value[0]
    params.endAt = range.value[1]
  }
  return params
}

const numberText = (value: any) => {
  const n = Number(value)
  return Number.isFinite(n) ? n.toLocaleString('zh-CN') : '0'
}

const timeText = (value: any) => {
  if (!value) return '-'
  return String(value).replace('T', ' ').substring(0, 19)
}

const cards = computed(() => [
  { label: '总调用次数', value: summary.value.calls, suffix: '次', color: '#409eff' },
  { label: '总 Token 消耗', value: summary.value.totalTokens, suffix: '', color: '#e6a23c' },
  { label: '输入 Token', value: summary.value.promptTokens, suffix: '', color: '#67c23a' },
  { label: '输出 Token', value: summary.value.completionTokens, suffix: '', color: '#7c5cff' },
  { label: '失败调用', value: summary.value.failedCalls, suffix: '次', color: '#f56c6c' },
  { label: '今日调用', value: summary.value.todayCalls, suffix: '次', color: '#909399' }
])

const statusText = (status: any) => (status === 1 ? '正常' : status === 0 ? '封禁' : status === -1 ? '注销' : '未知')
const statusTagType = (status: any): 'success' | 'danger' | 'info' => (status === 1 ? 'success' : status === 0 ? 'danger' : 'info')

const loadSummary = async () => {
  try {
    const data: any = await aiUsageApi.summary(rangeParams())
    summary.value = { ...summary.value, ...(data || {}) }
  } catch (e) {
    console.error('加载 AI 调用汇总失败', e)
  }
}

const loadUsers = async () => {
  userLoading.value = true
  try {
    const data: any = await aiUsageApi.byUser({ ...rangeParams(), page: userPage.value, pageSize: userPageSize.value })
    users.value = data?.list || []
    userTotal.value = data?.total || 0
  } catch (e) {
    console.error('加载用户用量失败', e)
  } finally {
    userLoading.value = false
  }
}

const loadModels = async () => {
  try {
    const data: any = await aiUsageApi.byModel(rangeParams())
    models.value = data || []
  } catch (e) {
    console.error('加载模型用量失败', e)
  }
}

const loadLogs = async () => {
  logLoading.value = true
  try {
    const params: any = {
      ...rangeParams(),
      page: logPage.value,
      pageSize: logPageSize.value
    }
    if (filterUserId.value != null) params.userId = filterUserId.value
    const data: any = await aiUsageApi.logs(params)
    logs.value = data?.list || []
    logTotal.value = data?.total || 0
  } catch (e) {
    console.error('加载调用明细失败', e)
  } finally {
    logLoading.value = false
  }
}

const reload = async () => {
  loading.value = true
  await Promise.all([loadSummary(), loadUsers(), loadModels(), loadLogs()])
  loading.value = false
}

const handleSearch = () => {
  userPage.value = 1
  logPage.value = 1
  reload()
}

const handleUserPageChange = (page: number) => {
  userPage.value = page
  loadUsers()
}

const handleUserSizeChange = (size: number) => {
  userPageSize.value = size
  userPage.value = 1
  loadUsers()
}

const handleLogPageChange = (page: number) => {
  logPage.value = page
  loadLogs()
}

const handleLogSizeChange = (size: number) => {
  logPageSize.value = size
  logPage.value = 1
  loadLogs()
}

const showUserLogs = (row: any) => {
  filterUserId.value = row.userId
  logPage.value = 1
  loadLogs()
}

const clearUserFilter = () => {
  filterUserId.value = null
  logPage.value = 1
  loadLogs()
}

const toggleStatus = async (row: any) => {
  if (row.userId == null) return
  const next = row.status === 0 ? 1 : 0
  const actionText = next === 0 ? '封禁' : '解封'
  try {
    await ElMessageBox.confirm(
      `确定要${actionText}用户「${row.username || row.userId}」吗？`,
      `${actionText}确认`,
      { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await aiUsageApi.changeUserStatus(row.userId, next)
    ElMessage.success(`${actionText}成功`)
    loadUsers()
  } catch (e) {
    console.error(`${actionText}失败`, e)
  }
}

onMounted(() => reload())
</script>

<template>
  <div class="page-container" v-loading="loading">
    <div class="page-header">
      <h2>AI 用量统计</h2>
      <div class="header-actions">
        <el-date-picker
          v-model="range"
          type="datetimerange"
          value-format="YYYY-MM-DD HH:mm:ss"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          :shortcuts="shortcuts"
          range-separator="至"
          unlink-panels
          style="width: 420px"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="reload">刷新</el-button>
      </div>
    </div>

    <el-row :gutter="16" class="stat-row">
      <el-col v-for="card in cards" :key="card.label" :span="4">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-value" :style="{ color: card.color }">
            {{ numberText(card.value) }}<span class="stat-suffix">{{ card.suffix }}</span>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="content-row">
      <el-col :span="16">
        <el-card shadow="never" class="section-card">
          <template #header>
            <div class="card-header">
              <span>用户用量排行</span>
              <span class="card-hint">按 Token 消耗降序，共 {{ userTotal }} 个调用方</span>
            </div>
          </template>
          <el-table :data="users" v-loading="userLoading" stripe size="small" height="420">
            <el-table-column prop="username" label="用户" min-width="150">
              <template #default="{ row }">
                <span>{{ row.username || '匿名用户' }}</span>
                <span v-if="row.userId" class="uid">#{{ row.userId }}</span>
              </template>
            </el-table-column>
            <el-table-column label="账号状态" width="100">
              <template #default="{ row }">
                <el-tag v-if="row.userId" :type="statusTagType(row.status)" size="small">
                  {{ statusText(row.status) }}
                </el-tag>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
            <el-table-column label="调用次数" width="100" align="right">
              <template #default="{ row }">{{ numberText(row.calls) }}</template>
            </el-table-column>
            <el-table-column label="输入 Token" width="120" align="right">
              <template #default="{ row }">{{ numberText(row.promptTokens) }}</template>
            </el-table-column>
            <el-table-column label="输出 Token" width="120" align="right">
              <template #default="{ row }">{{ numberText(row.completionTokens) }}</template>
            </el-table-column>
            <el-table-column label="总 Token" width="120" align="right">
              <template #default="{ row }">
                <span class="strong">{{ numberText(row.totalTokens) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="最后调用" width="170">
              <template #default="{ row }">{{ timeText(row.lastCallAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="160" fixed="right">
              <template #default="{ row }">
                <el-button v-if="row.userId" link type="primary" @click="showUserLogs(row)">明细</el-button>
                <el-button
                  v-if="row.userId"
                  link
                  :type="row.status === 0 ? 'success' : 'danger'"
                  @click="toggleStatus(row)"
                >
                  {{ row.status === 0 ? '解封' : '封禁' }}
                </el-button>
                <span v-if="!row.userId" class="muted">不可操作</span>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="暂无调用记录" :image-size="80" />
            </template>
          </el-table>
          <el-pagination
            class="pager"
            layout="total, sizes, prev, pager, next"
            :total="userTotal"
            :current-page="userPage"
            :page-size="userPageSize"
            :page-sizes="[10, 20, 50, 100]"
            @current-change="handleUserPageChange"
            @size-change="handleUserSizeChange"
          />
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never" class="section-card">
          <template #header>
            <div class="card-header">
              <span>模型用量</span>
              <span class="card-hint">共 {{ models.length }} 个模型</span>
            </div>
          </template>
          <el-table :data="models" size="small" height="420">
            <el-table-column prop="model" label="模型" min-width="120" show-overflow-tooltip />
            <el-table-column label="调用" width="80" align="right">
              <template #default="{ row }">{{ numberText(row.calls) }}</template>
            </el-table-column>
            <el-table-column label="总 Token" width="110" align="right">
              <template #default="{ row }">{{ numberText(row.totalTokens) }}</template>
            </el-table-column>
            <template #empty>
              <el-empty description="暂无模型数据" :image-size="80" />
            </template>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="section-card">
      <template #header>
        <div class="card-header">
          <span>调用明细</span>
          <div class="card-hint">
            <span v-if="filterUserId != null">
              仅显示用户 #{{ filterUserId }} 的调用
              <el-button link type="primary" @click="clearUserFilter">清除筛选</el-button>
            </span>
            <span v-else>共 {{ logTotal }} 条记录</span>
          </div>
        </div>
      </template>
      <el-table :data="logs" v-loading="logLoading" stripe size="small">
        <el-table-column label="调用时间" width="170">
          <template #default="{ row }">{{ timeText(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="用户" min-width="140">
          <template #default="{ row }">{{ row.username || '匿名用户' }}</template>
        </el-table-column>
        <el-table-column prop="scene" label="调用场景" min-width="200" show-overflow-tooltip />
        <el-table-column prop="model" label="模型" min-width="140" show-overflow-tooltip />
        <el-table-column label="输入" width="90" align="right">
          <template #default="{ row }">{{ numberText(row.promptTokens) }}</template>
        </el-table-column>
        <el-table-column label="输出" width="90" align="right">
          <template #default="{ row }">{{ numberText(row.completionTokens) }}</template>
        </el-table-column>
        <el-table-column label="总 Token" width="100" align="right">
          <template #default="{ row }">{{ numberText(row.totalTokens) }}</template>
        </el-table-column>
        <el-table-column label="耗时" width="90" align="right">
          <template #default="{ row }">{{ numberText(row.durationMs) }} ms</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.success === 1 ? 'success' : 'danger'" size="small">
              {{ row.success === 1 ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无调用明细" :image-size="80" />
        </template>
      </el-table>
      <el-pagination
        class="pager"
        layout="total, sizes, prev, pager, next"
        :total="logTotal"
        :current-page="logPage"
        :page-size="logPageSize"
        :page-sizes="[10, 20, 50, 100]"
        @current-change="handleLogPageChange"
        @size-change="handleLogSizeChange"
      />
    </el-card>
  </div>
</template>

<style scoped>
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.stat-row {
  margin-bottom: 16px;
}
.stat-card {
  border-radius: 10px;
}
.stat-label {
  font-size: 13px;
  color: var(--el-text-color-secondary, #909399);
  margin-bottom: 8px;
}
.stat-value {
  font-size: 22px;
  font-weight: 600;
  line-height: 1.2;
}
.stat-suffix {
  font-size: 12px;
  font-weight: 400;
  margin-left: 2px;
}
.content-row {
  margin-bottom: 16px;
}
.section-card {
  border-radius: 10px;
}
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.card-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
}
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
.uid {
  margin-left: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
}
.strong {
  font-weight: 600;
}
.muted {
  color: var(--el-text-color-secondary, #909399);
}
</style>
