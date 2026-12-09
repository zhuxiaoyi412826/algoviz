<script setup lang="ts">
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ElButton, ElTag, ElTable, ElTableColumn,
  ElPagination, ElInput, ElSelect, ElOption, ElTabs, ElTabPane,
  ElDialog, ElEmpty
} from 'element-plus'
import { Refresh, Check, Close, View, Edit, MagicStick, Reading } from '@element-plus/icons-vue'
import request from '@/api/request'

const solLoading = ref(false)
const cmtLoading = ref(false)
const activeTab = ref('solutions')

// 题解
const solList = ref<any[]>([])
const solTotal = ref(0)
const solQuery = reactive({ keyword: '', auditStatus: '', page: 1, pageSize: 20 })

// 评论
const cmtList = ref<any[]>([])
const cmtTotal = ref(0)
const cmtQuery = reactive({ keyword: '', auditStatus: '', page: 1, pageSize: 20 })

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

const auditStatusTag = (s: string) => {
  if (s === 'blocked') return 'danger'
  if (s === 'pending') return 'warning'
  if (s === 'passed') return 'success'
  if (s === 'rejected') return 'info'
  if (s === 'none') return ''
  if (s === 'logonly') return ''
  return ''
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

onMounted(() => {
  loadSolutions()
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
    <el-tabs v-model="activeTab" @tab-change="(t: string) => t === 'comments' && loadComments()">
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
          <el-table-column prop="riskLevel" label="风险" width="80" />
          <el-table-column prop="likeCount" label="👍" width="60" />
          <el-table-column prop="viewCount" label="👁" width="60" />
          <el-table-column prop="commentCount" label="💬" width="60" />
          <el-table-column label="操作" width="360" fixed="right">
            <template #default="{ row }">
              <el-button size="small" :icon="View" @click="showDetail(row)">查看</el-button>
              <el-button size="small" type="primary" :icon="Edit" @click="openEdit(row)">编辑题解</el-button>
              <el-button size="small" type="warning" :icon="Reading" @click="openAiReview(row)">AI 校对</el-button>
              <el-button size="small" type="success" :icon="Check" @click="passSolution(row.id)">通过</el-button>
              <el-button size="small" type="danger" :icon="Close" @click="rejectSolution(row.id)">驳回</el-button>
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
              <el-button size="small" type="success" :icon="Check" @click="passComment(row.id)">通过</el-button>
              <el-button size="small" type="danger" :icon="Close" @click="rejectComment(row.id)">驳回</el-button>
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
</style>
