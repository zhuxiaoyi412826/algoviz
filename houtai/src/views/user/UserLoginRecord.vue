<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElTable, ElTableColumn, ElButton, ElTag, ElDatePicker, ElInput, ElSelect, ElOption, ElPagination, ElMessage } from 'element-plus'
import { Search, Refresh, Warning } from '@element-plus/icons-vue'
import request from '@/api/request'

const tableData = ref<any[]>([])
const loading = ref(false)
const searchForm = reactive({ username: '', status: '', dateRange: [] as string[] })
const page = ref(1); const pageSize = ref(20); const total = ref(0)

const statusOptions = [
  { label: '成功', value: 'success' },
  { label: '失败', value: 'failed' },
  { label: '锁定', value: 'locked' }
]

onMounted(() => loadData())

/** 精简 User-Agent，便于阅读 */
const simplifyDevice = (ua: string) => {
  if (!ua) return '-'
  let browser = '其他'
  if (/Edg\//.test(ua)) browser = 'Edge'
  else if (/Chrome\//.test(ua)) browser = 'Chrome'
  else if (/Firefox\//.test(ua)) browser = 'Firefox'
  else if (/Safari\//.test(ua)) browser = 'Safari'
  let os = ''
  if (/Windows NT/.test(ua)) os = 'Windows'
  else if (/Mac OS X/.test(ua)) os = 'macOS'
  else if (/Android/.test(ua)) os = 'Android'
  else if (/iPhone|iPad/.test(ua)) os = 'iOS'
  else if (/Linux/.test(ua)) os = 'Linux'
  return os ? browser + ' / ' + os : browser
}

const formatTime = (t: string) => (t ? String(t).replace('T', ' ').slice(0, 19) : '-')

const statusText = (s: string) => {
  if (s === 'success') return '成功'
  if (s === 'failed') return '失败'
  if (s === 'locked') return '锁定'
  return s || '-'
}

const statusType = (s: string) => {
  if (s === 'success') return 'success'
  if (s === 'locked') return 'danger'
  return 'warning'
}

const loadData = async () => {
  loading.value = true
  try {
    const params: Record<string, any> = { page: page.value, pageSize: pageSize.value }
    if (searchForm.username) params.username = searchForm.username.trim()
    if (searchForm.status) params.status = searchForm.status
    if (searchForm.dateRange && searchForm.dateRange.length === 2) {
      params.startDate = searchForm.dateRange[0]
      params.endDate = searchForm.dateRange[1]
    }
    const res: any = await request.get('/system/login-log', { params })
    tableData.value = res.list || []
    total.value = res.total || 0
  } catch (e) {
    console.error('加载登录记录失败:', e)
    tableData.value = []
    total.value = 0
    ElMessage.error('加载登录记录失败')
  } finally { loading.value = false }
}

const handleSearch = () => { page.value = 1; loadData() }

const handlePageChange = (p: number) => { page.value = p; loadData() }

const handleSizeChange = () => { page.value = 1; loadData() }

const handleReset = () => {
  searchForm.username = ''
  searchForm.status = ''
  searchForm.dateRange = []
  page.value = 1
  loadData()
}
</script>

<template>
  <div class="page-container">
    <div class="page-header"><h2>用户登录记录</h2></div>
    <div class="card-container">
      <div class="filter-bar">
        <el-input v-model="searchForm.username" placeholder="用户名" clearable style="width:150px" @keyup.enter="handleSearch" />
        <el-date-picker v-model="searchForm.dateRange" type="daterange" range-separator="至" start-placeholder="开始" end-placeholder="结束" value-format="YYYY-MM-DD" />
        <el-select v-model="searchForm.status" placeholder="登录状态" clearable style="width:120px">
          <el-option v-for="o in statusOptions" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </div>
      <el-table :data="tableData" v-loading="loading" stripe style="margin-top:16px">
        <el-table-column prop="username" label="用户名" min-width="120" />
        <el-table-column prop="userId" label="用户ID" width="100" />
        <el-table-column prop="ip" label="IP地址" width="150" />
        <el-table-column label="地点" width="110">
          <template #default="{ row }">{{ row.location || '-' }}</template>
        </el-table-column>
        <el-table-column label="设备" min-width="150">
          <template #default="{ row }">
            <span :title="row.device || ''">{{ simplifyDevice(row.device) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="登录时间" width="180">
          <template #default="{ row }">{{ formatTime(row.loginTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="140">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">
              <el-icon v-if="row.status !== 'success'" style="margin-right:2px"><Warning /></el-icon>{{ statusText(row.status) }}
            </el-tag>
            <span v-if="row.failReason" class="fail-reason">{{ row.failReason }}</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination-wrapper">
        <el-pagination v-model:current-page="page" v-model:page-size="pageSize" :total="total" :page-sizes="[10, 20, 50, 100]" layout="total,sizes,prev,pager,next" @current-change="handlePageChange" @size-change="handleSizeChange" />
      </div>
    </div>
  </div>
</template>

<style scoped>
.pagination-wrapper { display: flex; justify-content: flex-end; margin-top: 16px; }
.fail-reason { display: block; font-size: 12px; color: #f56c6c; margin-top: 2px; }
</style>
