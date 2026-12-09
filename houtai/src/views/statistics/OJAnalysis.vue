<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import * as echarts from 'echarts'

interface OverallStats {
  totalProblems: number
  totalSubmissions: number
  acceptedSubmissions: number
  acceptedUsers: number
  overallAcRate: number
}

interface CompanyStat {
  name: string
  count: number
}

interface DifficultyStat {
  difficulty: string
  problemCount: number
  submissionCount: number
  acceptedCount: number
  acRate: number
}

const loading = ref(false)
const loadError = ref('')
const stats = ref<OverallStats>({
  totalProblems: 0,
  totalSubmissions: 0,
  acceptedSubmissions: 0,
  acceptedUsers: 0,
  overallAcRate: 0
})
const companies = ref<CompanyStat[]>([])
const difficultyStats = ref<DifficultyStat[]>([])
const companyRef = ref<HTMLDivElement>()
let companyChart: echarts.ECharts | null = null

const formatAcRate = (rate?: number) => Number(Number(rate ?? 0).toFixed(2))

const getDifficultyType = (difficulty: string) => {
  const map: Record<string, any> = { easy: 'success', medium: 'warning', hard: 'danger' }
  return map[difficulty] || 'info'
}

const getDifficultyLabel = (difficulty: string) => {
  const map: Record<string, string> = { easy: '简单', medium: '中等', hard: '困难' }
  return map[difficulty] || difficulty
}

const renderCompanyChart = async () => {
  await nextTick()
  if (!companies.value.length) {
    companyChart?.dispose()
    companyChart = null
    return
  }
  if (!companyRef.value) return
  if (!companyChart) companyChart = echarts.init(companyRef.value)
  companyChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}<br/>{c} 道（{d}%）' },
    legend: { type: 'scroll', bottom: 0 },
    series: [{
      name: '题目数',
      type: 'pie',
      radius: ['35%', '65%'],
      center: ['50%', '45%'],
      label: { formatter: '{b}: {c} 道' },
      data: companies.value.map(item => ({ name: item.name, value: item.count }))
    }]
  }, true)
}

const loadStats = async () => {
  loading.value = true
  loadError.value = ''
  try {
    const response = await fetch('http://localhost/api/problems/admin/stats')
    const data = await response.json()
    if (!response.ok || !data.success || !data.stats) {
      throw new Error(data.message || '加载 OJ 运营统计失败')
    }
    stats.value = {
      totalProblems: data.stats.totalProblems ?? 0,
      totalSubmissions: data.stats.totalSubmissions ?? 0,
      acceptedSubmissions: data.stats.acceptedSubmissions ?? 0,
      acceptedUsers: data.stats.acceptedUsers ?? 0,
      overallAcRate: data.stats.overallAcRate ?? 0
    }
    companies.value = Array.isArray(data.companies) ? data.companies : []
    difficultyStats.value = Array.isArray(data.difficultyStats) ? data.difficultyStats : []
    await renderCompanyChart()
  } catch (error) {
    console.error('加载 OJ 运营统计失败:', error)
    loadError.value = (error as Error).message || '加载 OJ 运营统计失败'
    ElMessage.error(loadError.value)
  } finally {
    loading.value = false
  }
}

const resizeChart = () => companyChart?.resize()

onMounted(() => {
  loadStats()
  window.addEventListener('resize', resizeChart)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeChart)
  companyChart?.dispose()
})
</script>

<template>
  <div class="page-container" v-loading="loading">
    <div class="page-header">
      <h2>OJ运营分析</h2>
      <el-button type="primary" :icon="Refresh" :loading="loading" @click="loadStats">刷新</el-button>
    </div>

    <el-alert
      v-if="loadError"
      :title="loadError"
      type="error"
      :closable="false"
      show-icon
      style="margin-bottom: 20px"
    >
      <el-button size="small" @click="loadStats">重新加载</el-button>
    </el-alert>

    <el-row :gutter="20">
      <el-col :xs="12" :sm="12" :md="6" class="stat-col">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-title">题目总数</div>
          <div class="stat-value">{{ stats.totalProblems }}</div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6" class="stat-col">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-title">提交总数</div>
          <div class="stat-value">{{ stats.totalSubmissions }}</div>
          <div class="stat-extra">通过提交 {{ stats.acceptedSubmissions }}</div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6" class="stat-col">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-title">整体通过率</div>
          <div class="stat-value color-success">{{ formatAcRate(stats.overallAcRate) }}%</div>
        </el-card>
      </el-col>
      <el-col :xs="12" :sm="12" :md="6" class="stat-col">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-title">AC 用户数</div>
          <div class="stat-value">{{ stats.acceptedUsers }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="20">
      <el-col :xs="24" :lg="10" class="analysis-col">
        <el-card shadow="hover">
          <template #header><span>企业题数分布</span></template>
          <div v-if="companies.length" ref="companyRef" class="company-chart"></div>
          <el-empty v-else description="暂无企业分布数据" :image-size="80" />
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="14" class="analysis-col">
        <el-card shadow="hover">
          <template #header><span>各难度统计</span></template>
          <el-table :data="difficultyStats" empty-text="暂无难度统计数据" stripe>
            <el-table-column label="难度" min-width="90">
              <template #default="{ row }">
                <el-tag :type="getDifficultyType(row.difficulty)" size="small">
                  {{ getDifficultyLabel(row.difficulty) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="problemCount" label="题目数" min-width="80" />
            <el-table-column prop="submissionCount" label="提交数" min-width="90" />
            <el-table-column prop="acceptedCount" label="通过人数" min-width="90" />
            <el-table-column label="通过率" min-width="90">
              <template #default="{ row }">
                <span :class="row.acRate >= 50 ? 'color-success' : row.acRate >= 30 ? 'color-warning' : 'color-danger'">
                  {{ formatAcRate(row.acRate) }}%
                </span>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.stat-col,
.analysis-col {
  margin-bottom: 20px;
}

.stat-card {
  height: 100%;
}

.stat-title {
  color: #909399;
  font-size: 14px;
  margin-bottom: 12px;
}

.stat-value {
  color: #303133;
  font-size: 30px;
  font-weight: 600;
  line-height: 1.3;
}

.stat-extra {
  color: #909399;
  font-size: 12px;
  margin-top: 8px;
}

.company-chart {
  height: 300px;
}

.color-success { color: #67c23a; }
.color-warning { color: #e6a23c; }
.color-danger { color: #f56c6c; }
</style>
