<script setup lang="ts">
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ElButton, ElTag, ElTable, ElTableColumn,
  ElPagination, ElInput, ElSelect, ElOption, ElTabs, ElTabPane,
  ElDialog, ElEmpty
} from 'element-plus'
import { Refresh, Check, Close, View, Edit, MagicStick, Reading, Star } from '@element-plus/icons-vue'
import { useRoute } from 'vue-router'
import request from '@/api/request'

const route = useRoute()

const solLoading = ref(false)
const cmtLoading = ref(false)
const activeTab = ref('solutions')

// 题解
const solList = ref<any[]>([])
const solTotal = ref(0)
const solQuery = reactive({ keyword: '', auditStatus: 'pending', page: 1, pageSize: 20 })

// 评论
const cmtList = ref<any[]>([])
const cmtTotal = ref(0)
const cmtQuery = reactive({ keyword: '', auditStatus: 'pending', page: 1, pageSize: 20 })

// 题解举报
const reportLoading = ref(false)
const reportList = ref<any[]>([])
const reportTotal = ref(0)
const reportQuery = reactive({ status: 'PENDING', keyword: '', page: 1, pageSize: 20 })
const reportDialogVisible = ref(false)
const reportCurrent = ref<any>(null)
const reportAdminReply = ref('')
const reportHandlingAction = ref<'HIDE' | 'REJECT' | null>(null)

// 精选操作
const featuredLoadingId = ref<number | null>(null)

// 一键审核通过
const solPassAllLoading = ref(false)
const cmtPassAllLoading = ref(false)

// 详情弹窗
const detailVisible = ref(false)
const detailData = ref<any>({})

// AI 生成题解
const aiGenVisible = ref(false)
const aiGenLoading = ref(false)
const aiGenResult = ref<any>(null)
const aiGenForm = reactive({ problemId: '', language: 'java', style: 'detailed' })

// AI 校对
const aiReviewVisible = ref(false)
const aiReviewLoading = ref(false)
const aiReviewResult = ref<any>(null)
const aiReviewSolution = ref<any>(null)

const openAiGen = () => {
  aiGenResult.value = null
  aiGenForm.problemId = ''
  aiGenForm.language = 'java'
  aiGenForm.style = 'detailed'
  aiGenVisible.value = true
}

const runAiGen = async () => {
  const problemId = Number(aiGenForm.problemId)
  if (!problemId) {
    ElMessage.warning('请填写题目 ID')
    return
  }
  aiGenLoading.value = true
  aiGenResult.value = null
  try {
    const res: any = await request.post('/admin/ai-solution/generate', {
      problemId,
      language: aiGenForm.language,
      style: aiGenForm.style
    }, { timeout: 180000 } as any)
    if (res && res.success === false) {
      ElMessage.error(res.message || 'AI 生成失败')
      return
    }
    aiGenResult.value = res || null
    ElMessage.success('题解已生成，可复制后发布')
  } catch (e: any) {
    ElMessage.error('AI 生成失败：' + (e?.message || '网络错误'))
  } finally {
    aiGenLoading.value = false
  }
}

const openAiReview = async (row: any) => {
  aiReviewVisible.value = true
  aiReviewSolution.value = row
  aiReviewResult.value = null
  aiReviewLoading.value = true
  try {
    const res: any = await request.post('/admin/ai-solution/review', { solutionId: row.id }, { timeout: 180000 } as any)
    if (res && res.success === false) {
      ElMessage.error(res.message || 'AI 校对失败')
      return
    }
    aiReviewResult.value = res || null
  } catch (e: any) {
    ElMessage.error('AI 校对失败：' + (e?.message || '网络错误'))
  } finally {
    aiReviewLoading.value = false
  }
}

const copyText = async (text: string) => {
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制到剪贴板')
  } catch (e) {
    ElMessage.warning('复制失败，请手动选择文本复制')
  }
}

const loadSolutions = async () => {
  solLoading.value = true
  try {
    const r: any = await request.get('/admin/solutions', { params: solQuery })
    solList.value = r?.list || []
    solTotal.value = r?.total || 0
  } catch (e: any) {
    solList.value = []
    solTotal.value = 0
    ElMessage.error('加载题解列表失败：' + (e?.message || '网络错误'))
  } finally { solLoading.value = false }
}

const loadComments = async () => {
  cmtLoading.value = true
  try {
    const r: any = await request.get('/admin/solutions/comments', { params: cmtQuery })
    cmtList.value = r?.list || []
    cmtTotal.value = r?.total || 0
  } catch (e: any) {
    cmtList.value = []
    cmtTotal.value = 0
    ElMessage.error('加载评论列表失败：' + (e?.message || '网络错误'))
  } finally { cmtLoading.value = false }
}

const loadReports = async () => {
  reportLoading.value = true
  try {
    const r: any = await request.get('/admin/solutions/reports', { params: reportQuery })
    reportList.value = r?.list || []
    reportTotal.value = Number(r?.total ?? 0)
  } catch (e: any) {
    reportList.value = []
    reportTotal.value = 0
    ElMessage.error('加载题解举报失败：' + (e?.message || '网络错误'))
  } finally { reportLoading.value = false }
}

const auditStatusTag = (s: string) => {
  if (s === 'blocked') return 'danger'
  if (s === 'pending') return 'warning'
  if (s === 'passed') return 'success'
  if (s === 'rejected') return 'info'
  if (s === 'none') return 'info'
  if (s === 'logonly') return 'info'
  return 'info'
}

const auditStatusLabel = (s: string) => {
  const map: Record<string, string> = {
    blocked: '已拦截',
    pending: '待审核',
    passed: '已通过',
    rejected: '已驳回',
    none: '无风险',
    logonly: '仅记录'
  }
  return map[s] || s || '-'
}

const isSolutionFeatured = (row: any) => {
  const value = row?.isFeatured ?? row?.featured
  return value === true || value === 1 || value === '1' || value === 'true'
}

// 审核状态判断：待审核显示通过/驳回；已驳回（含已拦截）只显示通过；已通过（含无风险/仅记录）只显示驳回
const isPendingAudit = (status: string) => String(status || '').toLowerCase() === 'pending'
const isRejectedAudit = (status: string) => {
  const v = String(status || '').toLowerCase()
  return v === 'rejected' || v === 'blocked'
}

// 已通过/已驳回的记录，点击后统一退回待审核
const resetSolutionToPending = async (row: any) => {
  try {
    await ElMessageBox.confirm('确定将该题解退回待审核状态吗？', '退回待审核', {
      type: 'warning', confirmButtonText: '确认退回', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await request.put(`/admin/solutions/${row.id}/pending`)
    ElMessage.success('已退回待审核')
    loadSolutions()
  } catch (e: any) {
    ElMessage.error('退回失败：' + (e?.message || '网络错误'))
  }
}

const resetCommentToPending = async (row: any) => {
  try {
    await ElMessageBox.confirm('确定将该评论退回待审核状态吗？', '退回待审核', {
      type: 'warning', confirmButtonText: '确认退回', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await request.put(`/admin/solutions/comments/${row.id}/pending`)
    ElMessage.success('已退回待审核')
    loadComments()
  } catch (e: any) {
    ElMessage.error('退回失败：' + (e?.message || '网络错误'))
  }
}

const hasIncentiveAwarded = (row: any) => {
  const value = row?.incentiveAwarded
  return value === true || value === 1 || value === '1' || value === 'true'
}

const toggleFeatured = async (row: any) => {
  if (featuredLoadingId.value !== null) return
  const featured = !isSolutionFeatured(row)
  const message = featured
    ? '确定将该题解设为精选吗？首次设为精选将奖励作者 100 金币；已奖励过或重复设置均不会再次发放。'
    : '确定取消该题解的精选状态吗？已发放的奖励不会收回，之后重新设为精选也不会重复发放。'
  try {
    await ElMessageBox.confirm(message, featured ? '设为精选' : '取消精选', {
      type: featured ? 'info' : 'warning',
      confirmButtonText: featured ? '确认精选' : '确认取消',
      cancelButtonText: '返回'
    })
  } catch {
    return
  }

  featuredLoadingId.value = row.id
  try {
    const res: any = await request.put(`/admin/solutions/${row.id}/featured`, { featured })
    row.isFeatured = res?.isFeatured ?? featured
    if (res?.rewarded) {
      row.incentiveAwarded = true
      row.rewardCoinAmount = res.coinAmount ?? 100
    }
    if (!featured) {
      ElMessage.success('已取消精选')
    } else if (res?.rewarded) {
      ElMessage.success(`已设为精选，已奖励作者 ${res.coinAmount ?? 100} 金币`)
    } else {
      ElMessage.success('已设为精选，本次未重复发放金币')
    }
  } catch (e: any) {
    ElMessage.error('精选操作失败：' + (e?.message || '网络错误'))
  } finally {
    featuredLoadingId.value = null
  }
}

const reportTypeLabels: Record<string, string> = {
  SPAM: '垃圾广告',
  AD: '垃圾广告',
  ADVERTISEMENT: '垃圾广告',
  PLAGIARISM: '抄袭剽窃',
  ILLEGAL: '违法违规',
  INAPPROPRIATE: '不当内容',
  INCORRECT: '内容错误',
  ERROR: '内容错误',
  COPYRIGHT: '侵权内容',
  ABUSE: '辱骂攻击',
  OFF_TOPIC: '无关内容',
  OTHER: '其他'
}

const reportStatusLabels: Record<string, string> = {
  PENDING: '待处理',
  RESOLVED: '已采纳并隐藏',
  REJECTED: '已驳回'
}

const reportTypeLabel = (type: string) => {
  const key = String(type || '').toUpperCase()
  return reportTypeLabels[key] || type || '-'
}

const reportStatusLabel = (status: string) => {
  const key = String(status || 'PENDING').toUpperCase()
  return reportStatusLabels[key] || status || '-'
}

const reportStatusTag = (status: string) => {
  const key = String(status || 'PENDING').toUpperCase()
  if (key === 'PENDING') return 'warning'
  if (key === 'REJECTED') return 'info'
  if (reportStatusLabels[key]) return 'success'
  return 'info'
}

const isReportPending = (row: any) => String(row?.status || 'PENDING').toUpperCase() === 'PENDING'

const formatDateTime = (value?: string) => {
  if (!value) return '-'
  return String(value).replace('T', ' ').replace(/\.\d+$/, '').slice(0, 19)
}

const openReportHandle = (row: any) => {
  reportCurrent.value = row
  reportAdminReply.value = row.adminReply || ''
  reportDialogVisible.value = true
}

const submitReportHandle = async (action: 'HIDE' | 'REJECT') => {
  if (!reportCurrent.value || reportHandlingAction.value) return
  const message = action === 'HIDE'
    ? '确定采纳该举报并隐藏题解吗？此操作会将举报标记为已处理。'
    : '确定驳回该举报吗？题解将保持当前状态。'
  try {
    await ElMessageBox.confirm(message, '处理确认', {
      type: 'warning',
      confirmButtonText: action === 'HIDE' ? '确认隐藏' : '确认驳回',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }

  reportHandlingAction.value = action
  try {
    await request.put(`/admin/solutions/reports/${reportCurrent.value.id}`, {
      action,
      adminReply: reportAdminReply.value.trim()
    })
    ElMessage.success(action === 'HIDE' ? '已采纳举报并隐藏题解' : '已驳回举报')
    reportDialogVisible.value = false
    await loadReports()
  } catch (e: any) {
    ElMessage.error('处理举报失败：' + (e?.message || '网络错误'))
  } finally {
    reportHandlingAction.value = null
  }
}

const passSolution = async (id: number) => {
  await request.put(`/admin/solutions/${id}/pass`)
  ElMessage.success('已通过')
  loadSolutions()
}

const rejectSolution = async (id: number) => {
  await ElMessageBox.confirm('确定驳回该题解？', '提示', { type: 'warning' })
  await request.put(`/admin/solutions/${id}/reject`)
  ElMessage.success('已驳回')
  loadSolutions()
}

const passAllSolutions = async () => {
  try {
    await ElMessageBox.confirm(
      '确定一键通过所有待审核题解吗？通过后将立即在前台展示（若已填写搜索关键词，只处理匹配的题解）。',
      '一键审核通过',
      { type: 'warning', confirmButtonText: '确认通过', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  solPassAllLoading.value = true
  try {
    const count: any = await request.put('/admin/solutions/pass-all', null, {
      params: { keyword: solQuery.keyword || undefined }
    })
    ElMessage.success(`已通过 ${count ?? 0} 条待审核题解`)
    solQuery.page = 1
    loadSolutions()
  } catch (e: any) {
    ElMessage.error('一键审核通过失败：' + (e?.message || '网络错误'))
  } finally {
    solPassAllLoading.value = false
  }
}

const passAllComments = async () => {
  try {
    await ElMessageBox.confirm(
      '确定一键通过所有待审核评论吗？通过后将立即在前台展示（若已填写搜索关键词，只处理匹配的评论）。',
      '一键审核通过',
      { type: 'warning', confirmButtonText: '确认通过', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  cmtPassAllLoading.value = true
  try {
    const count: any = await request.put('/admin/solutions/comments/pass-all', null, {
      params: { keyword: cmtQuery.keyword || undefined }
    })
    ElMessage.success(`已通过 ${count ?? 0} 条待审核评论`)
    cmtQuery.page = 1
    loadComments()
  } catch (e: any) {
    ElMessage.error('一键审核通过失败：' + (e?.message || '网络错误'))
  } finally {
    cmtPassAllLoading.value = false
  }
}

const passComment = async (id: number) => {
  await request.put(`/admin/solutions/comments/${id}/pass`)
  ElMessage.success('已通过')
  loadComments()
}

const rejectComment = async (id: number) => {
  await ElMessageBox.confirm('确定驳回该评论？', '提示', { type: 'warning' })
  await request.put(`/admin/solutions/comments/${id}/reject`)
  ElMessage.success('已驳回')
  loadComments()
}

const showDetail = (row: any) => {
  detailData.value = row
  detailVisible.value = true
}

const handleSolPageChange = (page: number) => {
  solQuery.page = page
  loadSolutions()
}

const handleCmtPageChange = (page: number) => {
  cmtQuery.page = page
  loadComments()
}

const handleSolSearch = () => {
  solQuery.page = 1
  loadSolutions()
}

const handleCmtSearch = () => {
  cmtQuery.page = 1
  loadComments()
}

const handleReportSearch = () => {
  reportQuery.page = 1
  loadReports()
}

const handleReportPageChange = (page: number) => {
  reportQuery.page = page
  loadReports()
}

const handleReportSizeChange = () => {
  reportQuery.page = 1
  loadReports()
}

const handleTabChange = (tab: string | number) => {
  if (tab === 'comments') loadComments()
  if (tab === 'reports') loadReports()
}

onMounted(() => {
  // 支持从顶栏通知直接跳转到评论审核页签
  if (String(route.query.tab || '') === 'comments') {
    activeTab.value = 'comments'
    loadComments()
  } else {
    loadSolutions()
  }
  window.addEventListener('message', handleEditorMessage)
})

onBeforeUnmount(() => {
  window.removeEventListener('message', handleEditorMessage)
})

function handleEditorMessage(ev: MessageEvent) {
  if (ev.origin !== window.location.origin) return
  const payload = ev.data || {}
  if (payload.__from !== 'solution-editor') return
  if (payload.type === 'saved') {
    ElMessage.success(payload.message || '已保存，列表已刷新')
    loadSolutions()
  }
}

function openEdit(row: any) {
  const base = (import.meta as any).env?.BASE_URL || '/'
  const path = `${base.replace(/\/$/, '')}/solution/edit/${row.id}`
  window.open(path, '_blank')
}
</script>

<template>
  <div class="page-container">
    <el-tabs v-model="activeTab" @tab-change="handleTabChange">
      <el-tab-pane label="题解审核" name="solutions">
        <div style="display: flex; gap: 10px; margin-bottom: 14px;">
          <el-input v-model="solQuery.keyword" placeholder="搜索标题/用户" clearable style="width: 200px"
                    @clear="handleSolSearch" @keyup.enter="handleSolSearch" />
          <el-select v-model="solQuery.auditStatus" placeholder="审核状态" clearable style="width: 140px"
                     @change="handleSolSearch">
            <el-option label="全部" value="" />
            <el-option label="待审核" value="pending" />
            <el-option label="已通过" value="passed" />
            <el-option label="已驳回" value="rejected" />
            <el-option label="已拦截" value="blocked" />
            <el-option label="无风险" value="none" />
            <el-option label="仅记录" value="logonly" />
          </el-select>
          <el-button :icon="Refresh" @click="loadSolutions">刷新</el-button>
          <el-button type="primary" :icon="MagicStick" @click="openAiGen">AI 生成题解</el-button>
          <el-button type="success" :icon="Check" :loading="solPassAllLoading" @click="passAllSolutions">一键审核通过</el-button>
        </div>
        <el-table :data="solList" v-loading="solLoading" border style="width: 100%">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
          <el-table-column prop="problemTitle" label="题目" min-width="150" show-overflow-tooltip />
          <el-table-column prop="username" label="作者" width="120" />
          <el-table-column prop="format" label="格式" width="100" />
          <el-table-column label="审核状态" width="100">
            <template #default="{ row }">
              <el-tag :type="auditStatusTag(row.auditStatus)">{{ auditStatusLabel(row.auditStatus) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="精选状态" width="130">
            <template #default="{ row }">
              <el-tag :type="isSolutionFeatured(row) ? 'success' : 'info'">
                {{ isSolutionFeatured(row) ? '精选' : '未精选' }}
              </el-tag>
              <div class="reward-text" :class="{ rewarded: hasIncentiveAwarded(row) }">
                {{ hasIncentiveAwarded(row) ? `已奖励${row.rewardCoinAmount ?? 100}金币` : '未奖励' }}
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="riskLevel" label="风险" width="80" />
          <el-table-column prop="likeCount" label="👍" width="60" />
          <el-table-column prop="viewCount" label="👁" width="60" />
          <el-table-column prop="commentCount" label="💬" width="60" />
          <el-table-column label="操作" width="580" fixed="right">
            <template #default="{ row }">
              <el-button size="small" :icon="View" @click="showDetail(row)">查看</el-button>
              <el-button size="small" type="primary" :icon="Edit" @click="openEdit(row)">编辑题解</el-button>
              <el-button size="small" type="warning" :icon="Reading" @click="openAiReview(row)">AI 校对</el-button>
              <el-button size="small" :type="isSolutionFeatured(row) ? 'info' : 'warning'" :icon="Star"
                         :loading="featuredLoadingId === row.id" @click="toggleFeatured(row)">
                {{ isSolutionFeatured(row) ? '取消精选' : '设为精选' }}
              </el-button>
              <template v-if="isPendingAudit(row.auditStatus)">
                <el-button size="small" type="success" :icon="Check" @click="passSolution(row.id)">通过</el-button>
                <el-button size="small" type="danger" :icon="Close" @click="rejectSolution(row.id)">驳回</el-button>
              </template>
              <el-button v-else-if="isRejectedAudit(row.auditStatus)" size="small" type="success" :icon="Check"
                         @click="resetSolutionToPending(row)">通过</el-button>
              <el-button v-else size="small" type="danger" :icon="Close"
                         @click="resetSolutionToPending(row)">驳回</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无题解数据，请先在用户端发布题解" />
          </template>
        </el-table>
        <div style="margin-top: 14px; display: flex; justify-content: center;">
          <el-pagination background layout="total, prev, pager, next"
                         :total="solTotal" v-model:current-page="solQuery.page"
                         @current-change="handleSolPageChange" />
        </div>
      </el-tab-pane>

      <el-tab-pane label="举报处理" name="reports">
        <div style="display: flex; gap: 10px; margin-bottom: 14px; flex-wrap: wrap;">
          <el-input v-model="reportQuery.keyword" placeholder="搜索题解/举报人/举报说明" clearable style="width: 240px"
                    @clear="handleReportSearch" @keyup.enter="handleReportSearch" />
          <el-select v-model="reportQuery.status" placeholder="处理状态" clearable style="width: 160px"
                     @change="handleReportSearch">
            <el-option label="全部" value="" />
            <el-option label="待处理" value="PENDING" />
            <el-option label="已采纳并隐藏" value="RESOLVED" />
            <el-option label="已驳回" value="REJECTED" />
          </el-select>
          <el-button type="primary" @click="handleReportSearch">查询</el-button>
          <el-button :icon="Refresh" @click="loadReports">刷新</el-button>
        </div>
        <el-table :data="reportList" v-loading="reportLoading" border style="width: 100%">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column label="题解" min-width="240">
            <template #default="{ row }">
              <div>#{{ row.solutionId }} {{ row.solutionTitle || '-' }}</div>
              <div class="secondary-text">题目：{{ row.problemTitle || '-' }}</div>
              <div class="secondary-text">作者：{{ row.authorName || '-' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="举报人" width="130">
            <template #default="{ row }">
              <div>{{ row.reporterName || row.userId || '-' }}</div>
              <div v-if="row.reporterName && row.userId" class="secondary-text">ID：{{ row.userId }}</div>
            </template>
          </el-table-column>
          <el-table-column label="举报原因" width="120">
            <template #default="{ row }">{{ reportTypeLabel(row.type) }}</template>
          </el-table-column>
          <el-table-column prop="description" label="举报说明" min-width="220" show-overflow-tooltip />
          <el-table-column label="状态" width="125">
            <template #default="{ row }">
              <el-tag :type="reportStatusTag(row.status)">{{ reportStatusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="举报时间" width="165">
            <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="处理时间" width="165">
            <template #default="{ row }">{{ formatDateTime(row.handledAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openReportHandle(row)">
                {{ isReportPending(row) ? '处理' : '查看' }}
              </el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无题解举报记录" />
          </template>
        </el-table>
        <div style="margin-top: 14px; display: flex; justify-content: center;">
          <el-pagination background layout="total, sizes, prev, pager, next"
                         :total="reportTotal" v-model:current-page="reportQuery.page"
                         v-model:page-size="reportQuery.pageSize" :page-sizes="[10, 20, 50]"
                         @current-change="handleReportPageChange" @size-change="handleReportSizeChange" />
        </div>
      </el-tab-pane>

      <el-tab-pane label="评论审核" name="comments">
        <div style="display: flex; gap: 10px; margin-bottom: 14px;">
          <el-input v-model="cmtQuery.keyword" placeholder="搜索内容/用户" clearable style="width: 200px"
                    @clear="handleCmtSearch" @keyup.enter="handleCmtSearch" />
          <el-select v-model="cmtQuery.auditStatus" placeholder="审核状态" clearable style="width: 140px"
                     @change="handleCmtSearch">
            <el-option label="全部" value="" />
            <el-option label="待审核" value="pending" />
            <el-option label="已通过" value="passed" />
            <el-option label="已驳回" value="rejected" />
            <el-option label="已拦截" value="blocked" />
            <el-option label="无风险" value="none" />
            <el-option label="仅记录" value="logonly" />
          </el-select>
          <el-button :icon="Refresh" @click="loadComments">刷新</el-button>
          <el-button type="success" :icon="Check" :loading="cmtPassAllLoading" @click="passAllComments">一键审核通过</el-button>
        </div>
        <el-table :data="cmtList" v-loading="cmtLoading" border style="width: 100%">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="content" label="评论内容" min-width="300" show-overflow-tooltip />
          <el-table-column prop="username" label="评论人" width="120" />
          <el-table-column prop="solutionId" label="题解ID" width="80" />
          <el-table-column label="审核状态" width="100">
            <template #default="{ row }">
              <el-tag :type="auditStatusTag(row.auditStatus)">{{ auditStatusLabel(row.auditStatus) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="riskLevel" label="风险" width="80" />
          <el-table-column prop="likeCount" label="👍" width="60" />
          <el-table-column prop="createdAt" label="时间" width="160" />
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <template v-if="isPendingAudit(row.auditStatus)">
                <el-button size="small" type="success" :icon="Check" @click="passComment(row.id)">通过</el-button>
                <el-button size="small" type="danger" :icon="Close" @click="rejectComment(row.id)">驳回</el-button>
              </template>
              <el-button v-else-if="isRejectedAudit(row.auditStatus)" size="small" type="success" :icon="Check"
                         @click="resetCommentToPending(row)">通过</el-button>
              <el-button v-else size="small" type="danger" :icon="Close"
                         @click="resetCommentToPending(row)">驳回</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无评论数据" />
          </template>
        </el-table>
        <div style="margin-top: 14px; display: flex; justify-content: center;">
          <el-pagination background layout="total, prev, pager, next"
                         :total="cmtTotal" v-model:current-page="cmtQuery.page"
                         @current-change="handleCmtPageChange" />
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="detailVisible" title="题解详情" width="70%">
      <div v-if="detailData.title">
        <h3>{{ detailData.title }}</h3>
        <p style="color: #909399; font-size: 13px;">作者：{{ detailData.username }} | 格式：{{ detailData.format }} | 复杂度：{{ detailData.complexity }}</p>
        <div v-if="detailData.idea"><h4>思路</h4><div style="white-space: pre-wrap;">{{ detailData.idea }}</div></div>
        <div v-if="detailData.process"><h4>解题过程</h4><div style="white-space: pre-wrap;">{{ detailData.process }}</div></div>
        <div v-if="detailData.code"><h4>代码 ({{ detailData.codeLang }})</h4><pre style="background: #f5f5f5; padding: 12px; border-radius: 4px; overflow-x: auto;">{{ detailData.code }}</pre></div>
        <div v-if="detailData.detectSummary"><h4>检测摘要</h4><div style="color: #f56c6c;">{{ detailData.detectSummary }}</div></div>
      </div>
    </el-dialog>

    <!-- 题解举报处理 -->
    <el-dialog v-model="reportDialogVisible"
               :title="reportCurrent && isReportPending(reportCurrent) ? '处理题解举报' : '题解举报详情'"
               width="640px" :close-on-click-modal="false">
      <div v-if="reportCurrent">
        <div class="report-summary">
          <h3>#{{ reportCurrent.solutionId }} {{ reportCurrent.solutionTitle || '-' }}</h3>
          <p>题目：{{ reportCurrent.problemTitle || '-' }}</p>
          <p>题解作者：{{ reportCurrent.authorName || '-' }}</p>
          <p>举报人：{{ reportCurrent.reporterName || reportCurrent.userId || '-' }}
            <span v-if="reportCurrent.reporterName && reportCurrent.userId">（ID：{{ reportCurrent.userId }}）</span>
          </p>
          <p>举报原因：<el-tag size="small">{{ reportTypeLabel(reportCurrent.type) }}</el-tag></p>
          <p>举报时间：{{ formatDateTime(reportCurrent.createdAt) }}</p>
          <div class="report-description">{{ reportCurrent.description || '用户未填写举报说明' }}</div>
          <p v-if="!isReportPending(reportCurrent)" class="handled-info">
            处理人：{{ reportCurrent.handledBy || '-' }}　处理时间：{{ formatDateTime(reportCurrent.handledAt) }}
          </p>
        </div>
        <div class="report-reply-label">处理回复</div>
        <el-input v-model="reportAdminReply" type="textarea" :rows="4" maxlength="2000" show-word-limit
                  :disabled="!isReportPending(reportCurrent)"
                  placeholder="填写核实情况、隐藏原因或驳回理由（可选）" />
      </div>
      <template #footer>
        <el-button :disabled="reportHandlingAction !== null" @click="reportDialogVisible = false">关闭</el-button>
        <template v-if="reportCurrent && isReportPending(reportCurrent)">
          <el-button type="info" :loading="reportHandlingAction === 'REJECT'"
                     :disabled="reportHandlingAction === 'HIDE'" @click="submitReportHandle('REJECT')">驳回举报</el-button>
          <el-button type="danger" :loading="reportHandlingAction === 'HIDE'"
                     :disabled="reportHandlingAction === 'REJECT'" @click="submitReportHandle('HIDE')">采纳并隐藏</el-button>
        </template>
      </template>
    </el-dialog>

    <!-- AI 生成题解 -->
    <el-dialog v-model="aiGenVisible" title="AI 生成题解" width="760px">
      <div style="display: flex; gap: 12px; flex-wrap: wrap; margin-bottom: 14px;">
        <el-input v-model="aiGenForm.problemId" placeholder="题目 ID（OJ 题目主键）" style="width: 220px;" />
        <el-select v-model="aiGenForm.language" style="width: 140px;">
          <el-option label="Java" value="java" />
          <el-option label="C" value="c" />
          <el-option label="Python" value="python" />
          <el-option label="Go" value="go" />
        </el-select>
        <el-select v-model="aiGenForm.style" style="width: 160px;">
          <el-option label="详细题解" value="detailed" />
          <el-option label="精简题解" value="concise" />
        </el-select>
        <el-button type="primary" :icon="MagicStick" :loading="aiGenLoading" @click="runAiGen">生成题解</el-button>
      </div>
      <div v-if="aiGenLoading" style="color: #909399; font-size: 13px;">
        AI 正在根据题目内容撰写题解，长题解可能需要 30-90 秒…
      </div>
      <div v-else-if="aiGenResult">
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px;">
          <strong>{{ aiGenResult.title }}</strong>
          <el-button size="small" @click="copyText(aiGenResult.content)">复制题解内容</el-button>
        </div>
        <div style="font-size: 13px; color: #909399; margin-bottom: 8px;">
          题目：{{ aiGenResult.problemTitle }}（ID: {{ aiGenResult.problemId }}）
        </div>
        <pre style="background: #f5f7fa; border-radius: 6px; padding: 14px; max-height: 52vh; overflow: auto; white-space: pre-wrap; font-size: 13px; line-height: 1.7;">{{ aiGenResult.content }}</pre>
      </div>
      <div v-else style="color: #909399; font-size: 13px;">填写题目 ID 后点击「生成题解」</div>
    </el-dialog>

    <!-- AI 校对 -->
    <el-dialog v-model="aiReviewVisible" title="AI 校对题解" width="760px">
      <div style="font-size: 13px; color: #909399; margin-bottom: 12px;">
        题解：{{ aiReviewSolution?.title }}（{{ aiReviewSolution?.problemTitle }}）
      </div>
      <div v-if="aiReviewLoading" style="color: #909399; font-size: 13px;">AI 正在检查题解中的错误…</div>
      <div v-else-if="aiReviewResult">
        <div style="display: flex; align-items: center; gap: 10px; margin-bottom: 12px;">
          <el-tag :type="aiReviewResult.score >= 80 ? 'success' : aiReviewResult.score >= 60 ? 'warning' : 'danger'">
            质量分 {{ aiReviewResult.score }}
          </el-tag>
          <span style="font-size: 12px; color: #909399;">分数越高表示题解越准确、完整</span>
        </div>
        <div style="margin-bottom: 12px;">
          <h4 style="margin: 0 0 6px;">发现的问题</h4>
          <ul v-if="(aiReviewResult.problems || []).length" style="margin: 0; padding-left: 18px; font-size: 13px; color: #f56c6c; line-height: 1.8;">
            <li v-for="(item, idx) in aiReviewResult.problems" :key="'p' + idx">{{ item }}</li>
          </ul>
          <div v-else style="font-size: 13px; color: #67c23a;">未发现明显问题</div>
        </div>
        <div style="margin-bottom: 12px;">
          <h4 style="margin: 0 0 6px;">修改建议</h4>
          <ul v-if="(aiReviewResult.suggestions || []).length" style="margin: 0; padding-left: 18px; font-size: 13px; line-height: 1.8;">
            <li v-for="(item, idx) in aiReviewResult.suggestions" :key="'s' + idx">{{ item }}</li>
          </ul>
          <div v-else style="font-size: 13px; color: #909399;">暂无额外建议</div>
        </div>
        <div v-if="aiReviewResult.polished">
          <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
            <h4 style="margin: 0;">润色后的题解</h4>
            <el-button size="small" @click="copyText(aiReviewResult.polished)">复制润色内容</el-button>
          </div>
          <pre style="background: #f5f7fa; border-radius: 6px; padding: 14px; max-height: 44vh; overflow: auto; white-space: pre-wrap; font-size: 13px; line-height: 1.7;">{{ aiReviewResult.polished }}</pre>
        </div>
        <div v-else-if="aiReviewResult.fallback" style="font-size: 13px; white-space: pre-wrap;">{{ aiReviewResult.fallback }}</div>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-container { padding: 4px; }
.secondary-text { margin-top: 4px; color: #909399; font-size: 12px; }
.reward-text { margin-top: 6px; color: #909399; font-size: 12px; }
.reward-text.rewarded { color: #e6a23c; }
.report-summary { color: #606266; font-size: 13px; line-height: 1.7; }
.report-summary h3 { margin: 0 0 10px; color: #303133; font-size: 16px; }
.report-summary p { margin: 5px 0; }
.report-description { margin: 12px 0; padding: 12px; background: #f5f7fa; border-radius: 4px; white-space: pre-wrap; word-break: break-word; }
.handled-info { color: #909399; }
.report-reply-label { margin: 16px 0 8px; color: #303133; font-weight: 600; }
</style>
