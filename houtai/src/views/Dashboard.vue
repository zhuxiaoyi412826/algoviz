<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, nextTick, computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElCard, ElRow, ElCol, ElStatistic, ElTable, ElTableColumn, ElTag, ElTooltip } from 'element-plus'
import { User, Document, ChatDotRound, Collection, View, QuestionFilled } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import request from '@/api/request'

const router = useRouter()
const loading = ref(true)
const overview = ref<any>({})
const weekTrend = ref<any[]>([])
const ojDistribution = ref<any[]>([])
const moduleVisits = ref<any[]>([])
const topOJProblems = ref<any[]>([])
const topInterviewProblems = ref<any[]>([])
// 待办数量、商业化经营、OJ 质量（首页运营信息）
const pending = ref<any>({})
const commerce = ref<any>({})
const ojQuality = ref<any>({})

const trendChartRef = ref<HTMLDivElement>()
const ojStatusChartRef = ref<HTMLDivElement>()
const moduleChartRef = ref<HTMLDivElement>()

const trendDays = ref<'7d' | '30d' | '1y'>('7d')
const trendLabel = computed(() => trendDays.value === '1y' ? '1年' : trendDays.value === '30d' ? '30天' : '7天')

// 复用图表实例，避免每分钟轮询重复初始化导致实例泄漏
const trendChart = ref<echarts.ECharts>()
const ojStatusChart = ref<echarts.ECharts>()
const moduleChart = ref<echarts.ECharts>()

// silent=true 时用于每分钟静默刷新，不显示全屏 loading
const loadData = async (silent = false) => {
  if (!silent) loading.value = true
  try {
    const data: any = await request.get('/dashboard/stats')
    if (data) {
      overview.value = data.overview || {}
      ojDistribution.value = data.ojDistribution || []
      moduleVisits.value = data.moduleVisits || []
      topOJProblems.value = data.topOJProblems || []
      topInterviewProblems.value = data.topInterviewProblems || []
      pending.value = data.pending || {}
      commerce.value = data.commerce || {}
      ojQuality.value = data.ojQuality || {}

      await nextTick()
      // 趋势按当前选择的天数实时拉取，保证 7 天 / 30 天切换与每分钟轮询口径一致
      await loadTrend()
      initOJStatusChart()
      initModuleChart()
    }
  } catch (e) {
    console.error('加载仪表盘数据失败:', e)
  } finally {
    if (!silent) loading.value = false
  }
}

// 按当前选择的天数拉取趋势数据（7 天 / 30 天）
const loadTrend = async () => {
  const days = trendDays.value === '1y' ? 365 : trendDays.value === '30d' ? 30 : 7
  try {
    const data: any = await request.get(`/dashboard/trend?days=${days}`)
    weekTrend.value = data || []
    await nextTick()
    initTrendChart()
  } catch (e) {
    console.error('加载趋势数据失败:', e)
  }
}

// 顶栏刷新按钮
const handleHeaderRefresh = () => { loadData() }

// 每分钟自动刷新实时数据
let refreshTimer: number | undefined

onMounted(() => {
  loadData()
  refreshTimer = window.setInterval(() => loadData(true), 60000)
  window.addEventListener('admin:refresh', handleHeaderRefresh)
})

onBeforeUnmount(() => {
  if (refreshTimer) window.clearInterval(refreshTimer)
  window.removeEventListener('admin:refresh', handleHeaderRefresh)
  trendChart.value?.dispose()
  ojStatusChart.value?.dispose()
  moduleChart.value?.dispose()
})

const formatDate = (dateStr: string) => {
  const d = new Date(dateStr)
  // 近1年按月展示，近30天用月/日，近7天保持周几
  if (trendDays.value === '1y') {
    return `${d.getMonth() + 1}月`
  }
  if (trendDays.value === '30d') {
    return `${d.getMonth() + 1}/${d.getDate()}`
  }
  const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return weekdays[d.getDay()]
}

const initTrendChart = () => {
  if (!trendChartRef.value) return
  const data = weekTrend.value
  if (!data.length) return

  const dates = data.map((d: any) => formatDate(d.date))
  const dauData = data.map((d: any) => d.dau || 0)
  const subData = data.map((d: any) => d.submissions || 0)
  const aiData = data.map((d: any) => d.aiDialogues || 0)
  const userData = data.map((d: any) => d.newUsers || 0)

  // 指标含义：悬浮到某条曲线时只展示该曲线的含义与数值
  const metricDesc: Record<string, string> = {
    'DAU': '当天成功登录的去重用户数',
    '提交数': '当天 OJ 代码提交总次数',
    'AI对话': '当天 AI 模型调用次数',
    '新增用户': '当天新注册的用户数'
  }

  const chart = trendChart.value || echarts.init(trendChartRef.value)
  trendChart.value = chart
  chart.setOption({
    tooltip: {
      trigger: 'item',
      formatter: (p: any) => {
        if (!p) return ''
        const fullDate = weekTrend.value[p.dataIndex]?.date || ''
        return `<div style="font-weight:600;margin-bottom:4px">${fullDate}</div>` +
          `<div style="display:flex;justify-content:space-between;gap:24px;line-height:20px">` +
          `<span>${p.marker}${p.seriesName}</span><b>${p.value}</b></div>` +
          `<div style="margin-top:4px;color:#909399;font-size:12px">${metricDesc[p.seriesName] || ''}</div>`
      }
    },
    legend: { data: ['DAU', '提交数', 'AI对话', '新增用户'], bottom: 0 },
    grid: { left: '3%', right: '4%', bottom: '20%', top: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: dates,
      axisLabel: { interval: trendDays.value === '1y' ? 29 : trendDays.value === '30d' ? 3 : 0 }
    },
    yAxis: [
      { type: 'value', name: 'DAU' },
      { type: 'value', name: '提交/AI/新增', splitLine: { show: false } }
    ],
    series: [
      {
        name: 'DAU',
        type: 'line',
        smooth: true,
        data: dauData,
        areaStyle: { opacity: 0.3 },
        lineStyle: { width: 3 },
        itemStyle: { color: '#409eff' }
      },
      {
        name: '提交数',
        type: 'line',
        smooth: true,
        yAxisIndex: 1,
        data: subData,
        lineStyle: { width: 3 },
        itemStyle: { color: '#67c23a' }
      },
      {
        name: 'AI对话',
        type: 'line',
        smooth: true,
        yAxisIndex: 1,
        data: aiData,
        lineStyle: { width: 2 },
        itemStyle: { color: '#e6a23c' }
      },
      {
        name: '新增用户',
        type: 'line',
        smooth: true,
        yAxisIndex: 1,
        data: userData,
        lineStyle: { width: 2, type: 'dashed' },
        itemStyle: { color: '#909399' }
      }
    ]
  })
}

const initOJStatusChart = () => {
  if (!ojStatusChartRef.value) return
  const data = ojDistribution.value
  if (!data.length) return

  const colorMap: Record<string, string> = {
    'AC': '#67c23a', 'WA': '#f56c6c', 'TLE': '#e6a23c',
    'CE': '#909399', 'RE': '#c0c4cc', 'MLE': '#c0c4cc', 'OLE': '#c0c4cc'
  }
  const chartData = data.map((d: any) => ({
    value: d.value,
    name: d.name,
    itemStyle: { color: colorMap[d.name] || '#c0c4cc' }
  }))

  const chart = ojStatusChart.value || echarts.init(ojStatusChartRef.value)
  ojStatusChart.value = chart
  chart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      avoidLabelOverlap: false,
      itemStyle: {
        borderRadius: 10,
        borderColor: '#fff',
        borderWidth: 2
      },
      label: { show: false },
      emphasis: {
        label: { show: true, fontSize: 14, fontWeight: 'bold' }
      },
      data: chartData
    }]
  })
}

const initModuleChart = () => {
  if (!moduleChartRef.value) return
  const data = moduleVisits.value
  if (!data.length) return

  const chart = moduleChart.value || echarts.init(moduleChartRef.value)
  moduleChart.value = chart
  const colors = ['#409eff', '#67c23a', '#e6a23c', '#909399']
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['访问量'], bottom: 0 },
    grid: { left: '3%', right: '4%', bottom: '15%', top: '3%', containLabel: true },
    xAxis: {
      type: 'category',
      data: data.map((d: any) => d.name),
      axisLabel: { interval: 0 }
    },
    yAxis: { type: 'value' },
    series: [{
      name: '访问量',
      type: 'bar',
      data: data.map((d: any) => d.value),
      itemStyle: {
        color: (params: any) => colors[params.dataIndex % colors.length],
        borderRadius: [4, 4, 0, 0]
      },
      barWidth: '40%'
    }]
  })
}

const quickActions = [
  { icon: Document, title: 'OJ题目管理', desc: '新增/编辑/管理题目', path: '/content/problem' },
  { icon: User, title: '用户管理', desc: '查看用户数据', path: '/user/list' },
  { icon: Collection, title: '数据统计', desc: '查看运营数据', path: '/statistics/dashboard' }
]

// 待办项：数量为 0 时置灰，点击跳转到对应处理页
const todoItems = computed(() => [
  { label: '待审题解', count: pending.value.solutionPending || 0, path: '/audit/solution-review' },
  { label: '待审评论', count: pending.value.commentPending || 0, path: '/audit/solution-review?tab=comments' },
  { label: '待审投稿', count: pending.value.submissionPending || 0, path: '/audit/problem-submission' },
  { label: '题解举报', count: pending.value.solutionReportPending || 0, path: '/audit/solution-review?tab=reports' },
  { label: '题目举报', count: pending.value.problemReportPending || 0, path: '/content/problem-reports' },
  { label: '封禁申诉', count: pending.value.banAppealPending || 0, path: '/user/ban-appeal' },
  { label: '待开发票', count: pending.value.invoicePending || 0, path: '/order/commerce?tab=invoices' }
])
const totalPending = computed(() => todoItems.value.reduce((sum, item) => sum + Number(item.count || 0), 0))

// 金额单位：分 → 元
const formatMoney = (fen: any) => (Number(fen || 0) / 100).toFixed(2)

// 经营指标：点击跳转到订单收入、订单明细或金币流水的对应筛选结果
const commerceItems = computed(() => [
  { label: '今日实收', value: `¥${formatMoney(commerce.value.todayIncome)}`, tone: 'primary', path: '/order/list?tab=revenue&range=today' },
  { label: '近30天实收', value: `¥${formatMoney(commerce.value.monthIncome)}`, tone: '', path: '/order/list?tab=revenue&range=30d' },
  { label: '今日订单', value: commerce.value.todayOrders || 0, tone: '', path: '/order/list?tab=orders&range=today&timeType=pay' },
  { label: '今日付费用户', value: commerce.value.todayPaidUsers || 0, tone: '', path: '/order/list?tab=orders&range=today&timeType=pay' },
  { label: '今日退款', value: `¥${formatMoney(commerce.value.todayRefund)}`, tone: Number(commerce.value.todayRefund || 0) > 0 ? 'warn' : '', path: '/order/list?tab=orders&range=today&timeType=refund&refundStatus=REFUNDED' },
  { label: '今日金币发放/消耗', value: `${commerce.value.todayCoinIssued || 0} / ${commerce.value.todayCoinConsumed || 0}`, tone: '', path: '/order/coin-manage?tab=transactions&range=today' }
])

// OJ 质量指标：点击跳转到对应分析页或审核页
const ojQualityItems = computed(() => [
  { label: 'AC平均用时', value: `${ojQuality.value.avgRuntime || 0} ms`, path: '/statistics/oj-analysis' },
  { label: '今日提交 / AC', value: `${ojQuality.value.todaySubmissions || 0} / ${ojQuality.value.todayAcSubmissions || 0}`, path: '/statistics/oj-analysis' },
  { label: '今日新增题解', value: ojQuality.value.todaySolutions || 0, path: '/audit/solution-review' },
  { label: '今日新增评论', value: ojQuality.value.todayComments || 0, path: '/audit/solution-review?tab=comments' }
])

const formatChange = (val: number) => {
  if (val > 0) return `+${val}%`
  if (val < 0) return `${val}%`
  return '0%'
}

const changeClass = (val: number) => val >= 0 ? 'up' : 'down'
const changeIcon = (val: number) => val >= 0 ? '↑' : '↓'
</script>

<template>
  <div class="dashboard" v-loading="loading">
    <!-- 概览卡片 -->
    <el-row :gutter="20" class="stats-row">
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover" class="stat-card clickable" @click="router.push('/user/list')">
          <el-statistic title="今日活跃用户" :value="overview.todayActive || 0">
            <template #prefix>
              <el-icon class="stat-icon" color="#409eff"><User /></el-icon>
            </template>
          </el-statistic>
          <div class="stat-trend" :class="changeClass(overview.todayActiveChange || 0)">
            <span>较昨日 {{ changeIcon(overview.todayActiveChange || 0) }} {{ formatChange(overview.todayActiveChange || 0) }}</span>
          </div>
          <div class="stat-sub">总用户数: {{ overview.totalUsers || 0 }}</div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover" class="stat-card clickable" @click="router.push('/statistics/oj-analysis')">
          <el-statistic title="今日OJ提交" :value="overview.todaySubmissions || 0">
            <template #prefix>
              <el-icon class="stat-icon" color="#67c23a"><Document /></el-icon>
            </template>
          </el-statistic>
          <div class="stat-trend" :class="changeClass(overview.todaySubmissionsChange || 0)">
            <span>较昨日 {{ changeIcon(overview.todaySubmissionsChange || 0) }} {{ formatChange(overview.todaySubmissionsChange || 0) }}</span>
          </div>
          <div class="stat-sub">总提交数: {{ overview.totalSubmissions || 0 }}</div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover" class="stat-card clickable" @click="router.push('/user/ai-usage')">
          <el-statistic title="今日AI对话" :value="overview.todayAIDialogues || 0">
            <template #prefix>
              <el-icon class="stat-icon" color="#e6a23c"><ChatDotRound /></el-icon>
            </template>
          </el-statistic>
          <div class="stat-trend" :class="changeClass(overview.todayAIDialoguesChange || 0)">
            <span>较昨日 {{ changeIcon(overview.todayAIDialoguesChange || 0) }} {{ formatChange(overview.todayAIDialoguesChange || 0) }}</span>
          </div>
          <div class="stat-sub">累计对话: {{ overview.totalAIDialogues || 0 }}</div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="12" :lg="6">
        <el-card shadow="hover" class="stat-card">
          <el-statistic title="题目数" :value="(overview.ojProblems || 0) + (overview.interviewProblems || 0)">
            <template #prefix>
              <el-icon class="stat-icon" color="#f56c6c"><Collection /></el-icon>
            </template>
          </el-statistic>
          <div class="stat-sub clickable-sub" @click="router.push('/content/problem')">OJ题目: {{ overview.ojProblems || 0 }}</div>
          <div class="stat-sub clickable-sub" @click="router.push('/content/interview-problem')">面试题目: {{ overview.interviewProblems || 0 }}</div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 待办提醒 + 今日经营 -->
    <el-row :gutter="20" class="charts-row">
      <el-col :xs="24" :lg="14">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>待办提醒</span>
              <el-tag v-if="totalPending > 0" type="danger" size="small">{{ totalPending }} 项待处理</el-tag>
              <span v-else class="todo-all-done">暂无待处理事项</span>
            </div>
          </template>
          <div class="todo-grid">
            <div
              v-for="item in todoItems"
              :key="item.label"
              class="todo-item"
              :class="{ 'has-pending': item.count > 0 }"
              @click="router.push(item.path)"
            >
              <div class="todo-count">{{ item.count }}</div>
              <div class="todo-label">{{ item.label }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="10">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>今日经营</span>
              <span class="card-sub">金额单位：元</span>
            </div>
          </template>
          <div class="commerce-grid">
            <div
              v-for="item in commerceItems"
              :key="item.label"
              class="commerce-item clickable"
              @click="router.push(item.path)"
            >
              <span class="c-label">{{ item.label }}</span>
              <span class="c-value" :class="item.tone">{{ item.value }}</span>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 数据趋势 + OJ判题分布 -->
    <el-row :gutter="20" class="charts-row">
      <el-col :xs="24" :lg="16">
        <el-card>
          <template #header>
            <div class="card-header">
              <span class="trend-title">
                数据趋势（近{{ trendLabel }}）
                <el-tooltip placement="top" content="DAU：当天成功登录的去重用户数；提交数：当天 OJ 代码提交总次数；AI对话：当天 AI 模型调用次数；新增用户：当天新注册用户数">
                  <el-icon class="info-icon"><QuestionFilled /></el-icon>
                </el-tooltip>
              </span>
              <el-radio-group size="small" v-model="trendDays" @change="loadTrend()">
                <el-radio-button value="7d">近7天</el-radio-button>
                <el-radio-button value="30d">近30天</el-radio-button>
                <el-radio-button value="1y">近1年</el-radio-button>
              </el-radio-group>
            </div>
          </template>
          <div ref="trendChartRef" class="chart-container"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="8">
        <el-card>
          <template #header>
            <div class="card-header">
              <span>OJ判题分布</span>
              <span class="card-sub">AC率 {{ ojQuality.acRate || 0 }}%</span>
            </div>
          </template>
          <div class="oj-quality">
            <div
              v-for="item in ojQualityItems"
              :key="item.label"
              class="q-item clickable"
              @click="router.push(item.path)"
            >
              <span>{{ item.label }}</span>
              <b>{{ item.value }}</b>
            </div>
          </div>
          <div ref="ojStatusChartRef" class="chart-container oj-status-chart"></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 模块访问量 + 热门题目 -->
    <el-row :gutter="20" class="charts-row">
      <el-col :xs="24" :lg="8">
        <el-card>
          <template #header>
            <span>模块访问量</span>
          </template>
          <div ref="moduleChartRef" class="chart-container"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="8">
        <el-card>
          <template #header>
            <span>热门OJ题目 Top5</span>
          </template>
          <el-table :data="topOJProblems" stripe size="small" style="width: 100%">
            <el-table-column type="index" label="#" width="40" />
            <el-table-column prop="title" label="标题" show-overflow-tooltip />
            <el-table-column prop="submissions" label="提交数" width="80" />
            <el-table-column prop="difficulty" label="难度" width="70">
              <template #default="{ row }">
                <el-tag v-if="row.difficulty === 'easy'" type="success" size="small">简单</el-tag>
                <el-tag v-else-if="row.difficulty === 'medium'" type="warning" size="small">中等</el-tag>
                <el-tag v-else type="danger" size="small">困难</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="8">
        <el-card>
          <template #header>
            <span>热门面试题 Top5</span>
          </template>
          <el-table :data="topInterviewProblems" stripe size="small" style="width: 100%">
            <el-table-column type="index" label="#" width="40" />
            <el-table-column prop="title" label="标题" show-overflow-tooltip />
            <el-table-column prop="views" label="浏览" width="70" />
            <el-table-column prop="category" label="分类" width="70" show-overflow-tooltip />
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <!-- 快捷入口 -->
    <el-row :gutter="20" class="charts-row">
      <el-col :span="24">
        <el-card>
          <template #header>
            <span>快捷入口</span>
          </template>
          <el-row :gutter="12">
            <el-col v-for="action in quickActions" :key="action.title" :span="8">
              <div class="quick-action" @click="$router.push(action.path)">
                <el-icon :size="24"><component :is="action.icon" /></el-icon>
                <div class="action-info">
                  <span class="action-title">{{ action.title }}</span>
                  <span class="action-desc">{{ action.desc }}</span>
                </div>
              </div>
            </el-col>
          </el-row>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped lang="scss">
.dashboard {
  max-width: 1600px;
  margin: 0 auto;
}

.stats-row {
  margin-bottom: 20px;
}

.stat-card {
  :deep(.el-card__body) {
    padding: 20px;
  }

  &.clickable {
    cursor: pointer;
    transition: transform 0.2s ease, box-shadow 0.2s ease;

    &:hover {
      transform: translateY(-2px);
    }
  }
}

.clickable-sub {
  cursor: pointer;
  color: #409eff;

  &:hover {
    text-decoration: underline;
  }
}

.trend-title {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.info-icon {
  color: #909399;
  cursor: help;
}

.stat-icon {
  font-size: 24px;
  margin-right: 8px;
}

.stat-trend {
  margin-top: 8px;
  font-size: 12px;

  &.up { color: #67c23a; }
  &.down { color: #f56c6c; }
}

.stat-sub {
  margin-top: 4px;
  font-size: 12px;
  color: var(--color-text-secondary);
}

.charts-row {
  margin-bottom: 20px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.chart-container {
  height: 300px;
  width: 100%;
}

.quick-action {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  background-color: #f5f7fa;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.3s;

  &:hover {
    background-color: #ecf5ff;
    transform: translateX(4px);
  }

  .action-info {
    display: flex;
    flex-direction: column;
  }

  .action-title {
    font-size: 14px;
    font-weight: 500;
    color: var(--color-text-primary);
  }

  .action-desc {
    font-size: 12px;
    color: var(--color-text-secondary);
  }
}

/* 待办提醒 */
.todo-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(96px, 1fr));
  gap: 12px;
}

.todo-item {
  padding: 14px 12px;
  border-radius: 8px;
  background-color: #f5f7fa;
  border: 1px solid transparent;
  text-align: center;
  cursor: pointer;
  transition: all 0.2s ease;

  &:hover {
    border-color: #409eff;
    background-color: #ecf5ff;
  }

  .todo-count {
    font-size: 22px;
    font-weight: 700;
    line-height: 1.2;
    color: #909399;
  }

  .todo-label {
    margin-top: 4px;
    font-size: 12px;
    color: var(--color-text-secondary);
  }

  &.has-pending {
    background-color: #fef0f0;

    .todo-count,
    .todo-label {
      color: #f56c6c;
    }

    &:hover {
      border-color: #f56c6c;
      background-color: #fde2e2;
    }
  }
}

.todo-all-done {
  font-size: 12px;
  color: #67c23a;
}

.card-sub {
  font-size: 12px;
  color: var(--color-text-secondary);
}

/* 今日经营 */
.commerce-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}

.commerce-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 10px 12px;
  border-radius: 8px;
  background-color: #f5f7fa;

  &.clickable {
    cursor: pointer;
    transition: all 0.2s ease;

    &:hover {
      background-color: #ecf5ff;
      box-shadow: inset 0 0 0 1px #409eff;
    }
  }

  .c-label {
    font-size: 12px;
    color: var(--color-text-secondary);
  }

  .c-value {
    font-size: 18px;
    font-weight: 600;
    color: var(--color-text-primary);

    &.primary { color: #409eff; }
    &.warn { color: #e6a23c; }
  }
}

/* OJ 质量摘要 */
.oj-quality {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px 12px;
  margin-bottom: 4px;

  .q-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 6px 10px;
    border-radius: 6px;
    background-color: #f5f7fa;
    font-size: 12px;
    color: var(--color-text-secondary);

    &.clickable {
      cursor: pointer;
      transition: all 0.2s ease;

      &:hover {
        background-color: #ecf5ff;
        box-shadow: inset 0 0 0 1px #409eff;
      }
    }

    b {
      font-size: 14px;
      color: var(--color-text-primary);
    }
  }
}

.oj-status-chart {
  height: 240px;
}

</style>
