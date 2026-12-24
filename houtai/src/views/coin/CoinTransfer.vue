<template>
  <div class="coin-transfer">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>🎁 打赏记录</span>
          <el-button size="small" @click="loadData">刷新</el-button>
        </div>
      </template>

      <!-- 汇总卡片 -->
      <el-row :gutter="20" style="margin-bottom: 16px;">
        <el-col :span="8">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-label">打赏总笔数</div>
            <div class="stat-value">{{ summary.totalCount || 0 }}</div>
          </el-card>
        </el-col>
        <el-col :span="8">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-label">打赏金币总额</div>
            <div class="stat-value stat-earned">{{ summary.totalAmount || 0 }}<el-icon class="coin-unit"><Coin /></el-icon></div>
          </el-card>
        </el-col>
        <el-col :span="8">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-label">筛选结果条数</div>
            <div class="stat-value">{{ total }}</div>
          </el-card>
        </el-col>
      </el-row>

      <!-- 筛选栏 -->
      <div class="filter-bar">
        <el-input
          v-model="keyword"
          placeholder="打赏人/收赏人/请求ID"
          clearable
          style="width: 240px"
          @keyup.enter="handleSearch"
        />
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </div>

      <el-table :data="transfers" border stripe style="width: 100%; margin-top: 16px" v-loading="loading">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="senderName" label="打赏人" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.senderName || ('用户#' + row.senderId) }}</template>
        </el-table-column>
        <el-table-column prop="receiverName" label="收赏人" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.receiverName || ('用户#' + row.receiverId) }}</template>
        </el-table-column>
        <el-table-column label="打赏对象" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.targetType === 'SOLUTION'">题解#{{ row.targetId }}{{ row.solutionTitle ? '：' + row.solutionTitle : '' }}</span>
            <span v-else>{{ row.targetType }}#{{ row.targetId }}</span>
          </template>
        </el-table-column>
        <el-table-column label="金币" width="100" align="center">
          <template #default="{ row }">
            <span class="amount-text">{{ row.amount }}<el-icon class="coin-unit"><Coin /></el-icon></span>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'SUCCESS' ? 'success' : 'info'">
              {{ row.status === 'SUCCESS' ? '成功' : row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="requestId" label="请求ID" min-width="200" show-overflow-tooltip />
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
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Refresh } from '@element-plus/icons-vue'
import { getCoinTransfers } from '@/api/coin'

const loading = ref(false)
const transfers = ref<any[]>([])
const summary = ref<any>({})
const keyword = ref('')
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)

function formatTime(t: string) {
  if (!t) return ''
  return String(t).replace('T', ' ').substring(0, 19)
}

watch([page, pageSize], () => loadData())

async function loadData() {
  loading.value = true
  try {
    const res: any = await getCoinTransfers({
      keyword: keyword.value || undefined,
      page: page.value,
      pageSize: pageSize.value
    })
    transfers.value = res.transfers || []
    total.value = res.total || 0
    summary.value = res.summary || {}
  } catch (e: any) {
    ElMessage.error(e?.message || '加载打赏记录失败')
    transfers.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  page.value = 1
  loadData()
}

const handleReset = () => {
  keyword.value = ''
  page.value = 1
  loadData()
}

onMounted(loadData)
</script>

<style scoped>
.coin-transfer {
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
.amount-text {
  color: #f59e0b;
  font-weight: 600;
}
</style>
