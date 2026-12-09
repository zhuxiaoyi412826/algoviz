<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'

interface ExamQuestion {
  questionId: number
  problemNo?: string
  title: string
  difficulty?: string
  category?: string
  tags?: string
  description?: string
  solution?: string
  score: number
  sortOrder?: number
  groupName?: string
}

interface ExamPaper {
  id: number
  title: string
  description?: string
  source: string
  visibility: string
  questionCount: number
  totalScore: number
  difficultyRatio?: string
  knowledgePoints?: string
  timeLimitMinutes: number
  status: string
  createdByName?: string
  createdAt?: string
  questions?: ExamQuestion[]
}

const activeTab = ref<'papers' | 'records'>('papers')

// ==================== 试卷列表 ====================
const paperLoading = ref(false)
const papers = ref<ExamPaper[]>([])
const paperTotal = ref(0)
const paperQuery = reactive({
  keyword: '',
  source: '',
  status: '',
  page: 1,
  pageSize: 10
})

async function loadPapers() {
  paperLoading.value = true
  try {
    const res: any = await request.get('/admin/exam/papers', { params: paperQuery })
    if (res?.code !== 200) throw new Error(res?.message || '加载失败')
    papers.value = res.data?.list || []
    paperTotal.value = res.data?.total || 0
  } catch (e: any) {
    ElMessage.error(e.message || '试卷列表加载失败')
  } finally {
    paperLoading.value = false
  }
}

function sourceText(source: string) {
  return source === 'AI' ? 'AI 组卷' : '自定义'
}

function statusTag(status: string): { type: 'success' | 'info' | 'warning'; text: string } {
  if (status === 'PUBLISHED') return { type: 'success', text: '已发布' }
  if (status === 'ARCHIVED') return { type: 'info', text: '已归档' }
  return { type: 'warning', text: '草稿' }
}

async function toggleStatus(row: ExamPaper) {
  const next = row.status === 'PUBLISHED' ? 'ARCHIVED' : 'PUBLISHED'
  const actionText = next === 'PUBLISHED' ? '发布' : '下线'
  try {
    await ElMessageBox.confirm(`确定${actionText}试卷「${row.title}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    const res: any = await request.post(`/admin/exam/papers/${row.id}/status`, { status: next })
    if (res?.code !== 200) throw new Error(res?.message || '操作失败')
    ElMessage.success(`${actionText}成功`)
    loadPapers()
  } catch (e: any) {
    ElMessage.error(e.message || '操作失败')
  }
}

async function removePaper(row: ExamPaper) {
  try {
    await ElMessageBox.confirm(`删除试卷「${row.title}」会同时删除该试卷下所有用户的考试记录，确定删除？`, '删除确认', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    const res: any = await request.delete(`/admin/exam/papers/${row.id}`)
    if (res?.code !== 200) throw new Error(res?.message || '删除失败')
    ElMessage.success('删除成功')
    loadPapers()
  } catch (e: any) {
    ElMessage.error(e.message || '删除失败')
  }
}

// ==================== 试卷详情 ====================
const detailVisible = ref(false)
const detailPaper = ref<ExamPaper | null>(null)

async function openPaperDetail(row: ExamPaper) {
  try {
    const res: any = await request.get(`/admin/exam/papers/${row.id}`)
    if (res?.code !== 200) throw new Error(res?.message || '加载失败')
    detailPaper.value = res.data
    detailVisible.value = true
  } catch (e: any) {
    ElMessage.error(e.message || '试卷详情加载失败')
  }
}

// ==================== 自定义组卷 ====================
const editVisible = ref(false)
const editSaving = ref(false)
const editId = ref<number | null>(null)
const editForm = reactive({
  title: '',
  description: '',
  totalScore: 100,
  timeLimitMinutes: 60,
  visibility: 'PUBLIC',
  status: 'PUBLISHED',
  knowledgePoints: ''
})
const editQuestions = ref<ExamQuestion[]>([])
const questionOptions = ref<ExamQuestion[]>([])
const questionPick = ref<number | undefined>(undefined)
const questionSearching = ref(false)

function resetEditForm() {
  editId.value = null
  editForm.title = ''
  editForm.description = ''
  editForm.totalScore = 100
  editForm.timeLimitMinutes = 60
  editForm.visibility = 'PUBLIC'
  editForm.status = 'PUBLISHED'
  editForm.knowledgePoints = ''
  editQuestions.value = []
  questionOptions.value = []
}

function openCreatePaper() {
  resetEditForm()
  editVisible.value = true
}

async function openEditPaper(row: ExamPaper) {
  try {
    const res: any = await request.get(`/admin/exam/papers/${row.id}`)
    if (res?.code !== 200) throw new Error(res?.message || '加载失败')
    const paper: ExamPaper = res.data
    resetEditForm()
    editId.value = paper.id
    editForm.title = paper.title
    editForm.description = paper.description || ''
    editForm.totalScore = paper.totalScore || 100
    editForm.timeLimitMinutes = paper.timeLimitMinutes || 60
    editForm.visibility = paper.visibility || 'PUBLIC'
    editForm.status = paper.status || 'PUBLISHED'
    editForm.knowledgePoints = paper.knowledgePoints || ''
    editQuestions.value = (paper.questions || []).map(q => ({
      questionId: q.questionId,
      problemNo: q.problemNo,
      title: q.title,
      difficulty: q.difficulty,
      category: q.category,
      tags: q.tags,
      description: q.description,
      score: q.score || 10,
      sortOrder: q.sortOrder,
      groupName: q.groupName
    }))
    editVisible.value = true
  } catch (e: any) {
    ElMessage.error(e.message || '试卷加载失败')
  }
}

async function searchQuestions(keyword: string) {
  questionSearching.value = true
  try {
    const res: any = await request.get('/interview/admin/problems', {
      params: { keyword: keyword || '', page: 1, pageSize: 20 }
    })
    if (res?.success === false) throw new Error(res?.message || '搜索失败')
    const list = res.data?.list || []
    questionOptions.value = list.map((p: any) => ({
      questionId: p.id,
      problemNo: p.problemNo,
      title: p.title,
      difficulty: p.difficulty,
      category: p.category,
      tags: p.tags
    }))
  } catch (e: any) {
    ElMessage.error(e.message || '题目搜索失败')
  } finally {
    questionSearching.value = false
  }
}

function addQuestion(item: ExamQuestion | null) {
  if (!item) return
  if (editQuestions.value.some(q => q.questionId === item.questionId)) {
    ElMessage.warning('该题目已在试卷中')
    return
  }
  editQuestions.value.push({
    questionId: item.questionId,
    problemNo: item.problemNo,
    title: item.title,
    difficulty: item.difficulty,
    category: item.category,
    tags: item.tags,
    score: 10,
    sortOrder: editQuestions.value.length
  })
}

function onPickQuestion(id: number | undefined) {
  if (!id) return
  const item = questionOptions.value.find(q => q.questionId === id) || null
  addQuestion(item)
  questionPick.value = undefined
}

function removeQuestion(index: number) {
  editQuestions.value.splice(index, 1)
  resortQuestions()
}

function moveQuestion(index: number, delta: number) {
  const target = index + delta
  if (target < 0 || target >= editQuestions.value.length) return
  const list = editQuestions.value
  const temp = list[index]
  list[index] = list[target]
  list[target] = temp
  resortQuestions()
}

function resortQuestions() {
  editQuestions.value.forEach((q, i) => (q.sortOrder = i))
}

async function savePaper() {
  if (!editForm.title.trim()) {
    ElMessage.warning('请填写试卷标题')
    return
  }
  if (!editQuestions.value.length) {
    ElMessage.warning('请至少添加一道题目')
    return
  }
  editSaving.value = true
  try {
    const payload = {
      title: editForm.title.trim(),
      description: editForm.description.trim(),
      totalScore: editForm.totalScore,
      timeLimitMinutes: editForm.timeLimitMinutes,
      visibility: editForm.visibility,
      status: editForm.status,
      knowledgePoints: editForm.knowledgePoints
        .split(/[,，]/)
        .map(s => s.trim())
        .filter(Boolean),
      questionIds: editQuestions.value.map(q => q.questionId)
    }
    const res: any = editId.value
      ? await request.put(`/admin/exam/papers/${editId.value}`, payload)
      : await request.post('/admin/exam/papers', payload)
    if (res?.code !== 200) throw new Error(res?.message || '保存失败')
    ElMessage.success(editId.value ? '试卷已更新' : '试卷已创建')
    editVisible.value = false
    loadPapers()
  } catch (e: any) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    editSaving.value = false
  }
}

// ==================== AI 组卷 ====================
const aiVisible = ref(false)
const aiLoading = ref(false)
const aiForm = reactive({
  title: '',
  preset: 30,
  easyCount: 9,
  mediumCount: 15,
  hardCount: 6,
  timeLimitMinutes: 60,
  knowledgePoints: '',
  visibility: 'PUBLIC',
  status: 'PUBLISHED'
})

function openAiDialog() {
  aiForm.title = ''
  aiForm.preset = 30
  applyRatio(30)
  aiForm.timeLimitMinutes = 60
  aiForm.knowledgePoints = ''
  aiForm.visibility = 'PUBLIC'
  aiForm.status = 'PUBLISHED'
  aiVisible.value = true
}

function applyRatio(total: number) {
  const easy = Math.round(total * 0.3)
  const medium = Math.round(total * 0.5)
  aiForm.easyCount = easy
  aiForm.mediumCount = medium
  aiForm.hardCount = Math.max(total - easy - medium, 0)
}

function onPresetChange(value: number | 'custom') {
  if (value === 'custom') return
  aiForm.preset = value
  applyRatio(value)
}

const aiTotal = computed(() => aiForm.easyCount + aiForm.mediumCount + aiForm.hardCount)

async function generateAiPaper() {
  if (aiTotal.value <= 0) {
    ElMessage.warning('请至少设置一道题目')
    return
  }
  if (aiTotal.value > 100) {
    ElMessage.warning('单套试卷最多 100 题')
    return
  }
  aiLoading.value = true
  try {
    const res: any = await request.post('/admin/exam/ai', {
      title: aiForm.title.trim() || null,
      count: aiTotal.value,
      easyCount: aiForm.easyCount,
      mediumCount: aiForm.mediumCount,
      hardCount: aiForm.hardCount,
      timeLimitMinutes: aiForm.timeLimitMinutes,
      knowledgePoints: aiForm.knowledgePoints
        .split(/[,，]/)
        .map(s => s.trim())
        .filter(Boolean),
      visibility: aiForm.visibility,
      status: aiForm.status
    })
    if (res?.code !== 200) throw new Error(res?.message || 'AI 组卷失败')
    ElMessage.success(`AI 组卷成功：${res.data?.title}（${res.data?.questionCount} 题）`)
    aiVisible.value = false
    loadPapers()
  } catch (e: any) {
    ElMessage.error(e.message || 'AI 组卷失败')
  } finally {
    aiLoading.value = false
  }
}

// ==================== 考试记录 ====================
const recordLoading = ref(false)
const records = ref<any[]>([])
const recordTotal = ref(0)
const recordQuery = reactive({
  paperId: undefined as number | undefined,
  keyword: '',
  page: 1,
  pageSize: 10
})

async function loadRecords() {
  recordLoading.value = true
  try {
    const res: any = await request.get('/admin/exam/records', { params: recordQuery })
    if (res?.code !== 200) throw new Error(res?.message || '加载失败')
    records.value = res.data?.list || []
    recordTotal.value = res.data?.total || 0
  } catch (e: any) {
    ElMessage.error(e.message || '考试记录加载失败')
  } finally {
    recordLoading.value = false
  }
}

const recordVisible = ref(false)
const recordDetail = ref<any>(null)

async function openRecordDetail(row: any) {
  try {
    const res: any = await request.get(`/admin/exam/records/${row.id}`)
    if (res?.code !== 200) throw new Error(res?.message || '加载失败')
    recordDetail.value = res.data
    recordVisible.value = true
  } catch (e: any) {
    ElMessage.error(e.message || '考试记录加载失败')
  }
}

function answerOf(questionId: number) {
  const answers = recordDetail.value?.answers || {}
  return answers[String(questionId)] || ''
}

function formatTime(value?: string) {
  if (!value) return '-'
  return String(value).replace('T', ' ')
}

function formatDuration(seconds?: number) {
  if (!seconds) return '-'
  const m = Math.floor(seconds / 60)
  const s = seconds % 60
  return `${m} 分 ${s} 秒`
}

onMounted(() => {
  loadPapers()
  loadRecords()
})
</script>

<template>
  <div class="exam-manage">
    <el-tabs v-model="activeTab" @tab-change="(name: any) => (name === 'papers' ? loadPapers() : loadRecords())">
      <el-tab-pane label="试卷管理" name="papers">
        <el-card shadow="never">
          <div class="toolbar">
            <el-input
              v-model="paperQuery.keyword"
              placeholder="按试卷标题搜索"
              clearable
              style="width: 220px"
              @keyup.enter="loadPapers"
            />
            <el-select v-model="paperQuery.source" placeholder="来源" clearable style="width: 130px">
              <el-option label="AI 组卷" value="AI" />
              <el-option label="自定义" value="MANUAL" />
            </el-select>
            <el-select v-model="paperQuery.status" placeholder="状态" clearable style="width: 130px">
              <el-option label="已发布" value="PUBLISHED" />
              <el-option label="草稿" value="DRAFT" />
              <el-option label="已归档" value="ARCHIVED" />
            </el-select>
            <el-button type="primary" @click="loadPapers">查询</el-button>
            <div class="toolbar-right">
              <el-button type="success" @click="openCreatePaper">自定义组卷</el-button>
              <el-button type="primary" plain @click="openAiDialog">AI 智能组卷</el-button>
            </div>
          </div>

          <el-table :data="papers" v-loading="paperLoading" border stripe style="margin-top: 12px">
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="title" label="试卷标题" min-width="200" show-overflow-tooltip />
            <el-table-column label="来源" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="row.source === 'AI' ? 'success' : 'info'">{{ sourceText(row.source) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="可见性" width="90">
              <template #default="{ row }">
                {{ row.visibility === 'PUBLIC' ? '公开' : '私有' }}
              </template>
            </el-table-column>
            <el-table-column prop="questionCount" label="题数" width="80" />
            <el-table-column prop="totalScore" label="总分" width="80" />
            <el-table-column prop="difficultyRatio" label="难度比例" width="180" show-overflow-tooltip />
            <el-table-column prop="timeLimitMinutes" label="时限(分)" width="90" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="statusTag(row.status).type">{{ statusTag(row.status).text }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createdByName" label="创建人" width="100" />
            <el-table-column label="创建时间" width="170">
              <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="280" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openPaperDetail(row)">查看题目</el-button>
                <el-button link type="primary" @click="openEditPaper(row)">编辑</el-button>
                <el-button link type="warning" @click="toggleStatus(row)">
                  {{ row.status === 'PUBLISHED' ? '下线' : '发布' }}
                </el-button>
                <el-button link type="danger" @click="removePaper(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination
            style="margin-top: 14px; justify-content: flex-end"
            layout="total, prev, pager, next, sizes"
            :total="paperTotal"
            v-model:current-page="paperQuery.page"
            v-model:page-size="paperQuery.pageSize"
            :page-sizes="[10, 20, 50]"
            @current-change="loadPapers"
            @size-change="loadPapers"
          />
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="考试记录" name="records">
        <el-card shadow="never">
          <div class="toolbar">
            <el-select
              v-model="recordQuery.paperId"
              placeholder="选择试卷"
              clearable
              filterable
              style="width: 240px"
            >
              <el-option v-for="p in papers" :key="p.id" :label="p.title" :value="p.id" />
            </el-select>
            <el-input
              v-model="recordQuery.keyword"
              placeholder="按试卷标题 / 用户搜索"
              clearable
              style="width: 220px"
              @keyup.enter="loadRecords"
            />
            <el-button type="primary" @click="loadRecords">查询</el-button>
          </div>

          <el-table :data="records" v-loading="recordLoading" border stripe style="margin-top: 12px">
            <el-table-column prop="id" label="记录ID" width="90" />
            <el-table-column label="用户" width="150">
              <template #default="{ row }">
                {{ row.nickname || row.username || row.userId }}
              </template>
            </el-table-column>
            <el-table-column prop="paperTitle" label="试卷" min-width="200" show-overflow-tooltip />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'SUBMITTED' ? 'success' : 'warning'">
                  {{ row.status === 'SUBMITTED' ? '已提交' : '进行中' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="作答进度" width="110">
              <template #default="{ row }">{{ row.answeredCount }} / {{ row.totalCount }}</template>
            </el-table-column>
            <el-table-column label="用时" width="120">
              <template #default="{ row }">{{ formatDuration(row.durationSeconds) }}</template>
            </el-table-column>
            <el-table-column label="开始时间" width="170">
              <template #default="{ row }">{{ formatTime(row.startedAt) }}</template>
            </el-table-column>
            <el-table-column label="提交时间" width="170">
              <template #default="{ row }">{{ formatTime(row.submittedAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openRecordDetail(row)">查看作答</el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination
            style="margin-top: 14px; justify-content: flex-end"
            layout="total, prev, pager, next, sizes"
            :total="recordTotal"
            v-model:current-page="recordQuery.page"
            v-model:page-size="recordQuery.pageSize"
            :page-sizes="[10, 20, 50]"
            @current-change="loadRecords"
            @size-change="loadRecords"
          />
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- 试卷详情 -->
    <el-dialog v-model="detailVisible" title="试卷题目" width="900px" top="6vh">
      <div v-if="detailPaper">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="标题">{{ detailPaper.title }}</el-descriptions-item>
          <el-descriptions-item label="来源">{{ sourceText(detailPaper.source) }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ statusTag(detailPaper.status).text }}</el-descriptions-item>
          <el-descriptions-item label="题数">{{ detailPaper.questionCount }}</el-descriptions-item>
          <el-descriptions-item label="总分">{{ detailPaper.totalScore }}</el-descriptions-item>
          <el-descriptions-item label="时限">{{ detailPaper.timeLimitMinutes }} 分钟</el-descriptions-item>
          <el-descriptions-item label="知识点" :span="3">{{ detailPaper.knowledgePoints || '-' }}</el-descriptions-item>
        </el-descriptions>
        <div class="question-list">
          <div v-for="(q, i) in detailPaper.questions || []" :key="q.questionId" class="question-item">
            <div class="question-head">
              <span class="question-title">{{ Number(i) + 1 }}. {{ q.title }}</span>
              <span class="question-tags">
                <el-tag size="small" type="info">{{ q.difficulty || '综合' }}</el-tag>
                <el-tag size="small">{{ q.groupName || q.category || '综合' }}</el-tag>
                <el-tag size="small" type="warning">{{ q.score }} 分</el-tag>
              </span>
            </div>
            <div class="question-desc">{{ q.description }}</div>
          </div>
        </div>
      </div>
    </el-dialog>

    <!-- 自定义组卷 -->
    <el-dialog
      v-model="editVisible"
      :title="editId ? '编辑试卷' : '自定义组卷'"
      width="960px"
      top="5vh"
      :close-on-click-modal="false"
    >
      <el-form label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="试卷标题" required>
              <el-input v-model="editForm.title" maxlength="200" placeholder="例如：Java 后端综合卷" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="知识点">
              <el-input v-model="editForm.knowledgePoints" placeholder="多个知识点用逗号分隔，选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="总分">
              <el-input-number v-model="editForm.totalScore" :min="10" :max="1000" :step="10" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="考试时长">
              <el-input-number v-model="editForm.timeLimitMinutes" :min="5" :max="300" :step="5" />
              <span class="unit">分钟</span>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="可见性">
              <el-select v-model="editForm.visibility" style="width: 160px">
                <el-option label="公开（所有用户可见）" value="PUBLIC" />
                <el-option label="私有（仅创建人）" value="PRIVATE" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="editForm.status" style="width: 160px">
                <el-option label="已发布" value="PUBLISHED" />
                <el-option label="草稿" value="DRAFT" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="试卷说明">
              <el-input v-model="editForm.description" type="textarea" :rows="2" maxlength="500" show-word-limit />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <el-divider content-position="left">题目选择（当前 {{ editQuestions.length }} 题）</el-divider>
      <el-select
        v-model="questionPick"
        filterable
        remote
        clearable
        :remote-method="searchQuestions"
        :loading="questionSearching"
        placeholder="输入关键词搜索面试题，选中即加入试卷"
        style="width: 100%"
        @change="onPickQuestion"
      >
        <el-option
          v-for="q in questionOptions"
          :key="q.questionId"
          :label="`${q.problemNo || q.questionId} · ${q.title}（${q.difficulty || '综合'}）`"
          :value="q.questionId"
        />
      </el-select>

      <el-table :data="editQuestions" border size="small" style="margin-top: 12px" max-height="320">
        <el-table-column label="顺序" width="70">
          <template #default="{ $index }">{{ $index + 1 }}</template>
        </el-table-column>
        <el-table-column prop="problemNo" label="题号" width="100" />
        <el-table-column prop="title" label="题目" min-width="240" show-overflow-tooltip />
        <el-table-column prop="difficulty" label="难度" width="90" />
        <el-table-column label="分值" width="110">
          <template #default="{ row }">
            <el-input-number v-model="row.score" :min="1" :max="100" size="small" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180">
          <template #default="{ $index }">
            <el-button link @click="moveQuestion($index, -1)" :disabled="$index === 0">上移</el-button>
            <el-button link @click="moveQuestion($index, 1)" :disabled="$index === editQuestions.length - 1">下移</el-button>
            <el-button link type="danger" @click="removeQuestion($index)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="editSaving" @click="savePaper">保存试卷</el-button>
      </template>
    </el-dialog>

    <!-- AI 组卷 -->
    <el-dialog v-model="aiVisible" title="AI 智能组卷" width="720px" :close-on-click-modal="false">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="题目全部来自现有面试题库，AI 只负责抽题顺序与知识点分组，不会编造题目"
        style="margin-bottom: 16px"
      />
      <el-form label-width="96px">
        <el-form-item label="试卷标题">
          <el-input v-model="aiForm.title" maxlength="60" placeholder="留空由 AI 生成" />
        </el-form-item>
        <el-form-item label="题量">
          <el-radio-group :model-value="aiForm.preset" @update:model-value="(v: any) => onPresetChange(v)">
            <el-radio-button :value="10">10 题</el-radio-button>
            <el-radio-button :value="30">30 题</el-radio-button>
            <el-radio-button value="custom">自定义</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="难度比例">
          <div class="count-row">
            <span class="count-label">简单</span>
            <el-input-number v-model="aiForm.easyCount" :min="0" :max="100" size="small" />
            <span class="count-label">中等</span>
            <el-input-number v-model="aiForm.mediumCount" :min="0" :max="100" size="small" />
            <span class="count-label">困难</span>
            <el-input-number v-model="aiForm.hardCount" :min="0" :max="100" size="small" />
            <span class="total-tip">合计 {{ aiTotal }} 题</span>
          </div>
        </el-form-item>
        <el-form-item label="知识点">
          <el-input v-model="aiForm.knowledgePoints" placeholder="多个知识点用逗号分隔，例如 JavaSE,MySQL,Redis；留空不限" />
        </el-form-item>
        <el-form-item label="考试时长">
          <el-input-number v-model="aiForm.timeLimitMinutes" :min="5" :max="300" :step="5" />
          <span class="unit">分钟</span>
        </el-form-item>
        <el-form-item label="可见性">
          <el-select v-model="aiForm.visibility" style="width: 200px">
            <el-option label="公开（所有用户可见）" value="PUBLIC" />
            <el-option label="私有（仅管理员）" value="PRIVATE" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="aiVisible = false">取消</el-button>
        <el-button type="primary" :loading="aiLoading" @click="generateAiPaper">
          {{ aiLoading ? 'AI 组卷中…' : '开始生成' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 考试作答详情 -->
    <el-dialog v-model="recordVisible" title="用户作答详情" width="960px" top="5vh">
      <template v-if="recordDetail">
        <el-descriptions :column="4" border size="small" style="margin-bottom: 14px">
          <el-descriptions-item label="用户">
            {{ recordDetail.record?.nickname || recordDetail.record?.username || recordDetail.record?.userId }}
          </el-descriptions-item>
          <el-descriptions-item label="试卷">{{ recordDetail.record?.paperTitle }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            {{ recordDetail.record?.status === 'SUBMITTED' ? '已提交' : '进行中' }}
          </el-descriptions-item>
          <el-descriptions-item label="用时">
            {{ formatDuration(recordDetail.record?.durationSeconds) }}
          </el-descriptions-item>
          <el-descriptions-item label="开始时间">{{ formatTime(recordDetail.record?.startedAt) }}</el-descriptions-item>
          <el-descriptions-item label="提交时间">{{ formatTime(recordDetail.record?.submittedAt) }}</el-descriptions-item>
          <el-descriptions-item label="作答进度">
            {{ recordDetail.record?.answeredCount }} / {{ recordDetail.record?.totalCount }}
          </el-descriptions-item>
        </el-descriptions>

        <div class="question-list">
          <div
            v-for="(q, i) in recordDetail.paper?.questions || []"
            :key="q.questionId"
            class="question-item"
          >
            <div class="question-head">
              <span class="question-title">{{ Number(i) + 1 }}. {{ q.title }}</span>
              <span class="question-tags">
                <el-tag size="small" type="info">{{ q.difficulty || '综合' }}</el-tag>
                <el-tag size="small">{{ q.groupName || q.category || '综合' }}</el-tag>
              </span>
            </div>
            <div class="answer-label">用户作答</div>
            <div class="answer-body" :class="{ empty: !answerOf(q.questionId) }">
              {{ answerOf(q.questionId) || '未作答' }}
            </div>
            <div class="answer-label">参考答案</div>
            <div class="answer-body solution">{{ q.solution || '暂无参考答案' }}</div>
          </div>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.exam-manage {
  padding: 4px;
}
.toolbar {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  align-items: center;
}
.toolbar-right {
  margin-left: auto;
  display: flex;
  gap: 10px;
}
.unit {
  margin-left: 8px;
  color: #909399;
  font-size: 12px;
}
.count-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.count-label {
  font-size: 13px;
  color: #606266;
}
.total-tip {
  font-size: 12px;
  color: #409eff;
}
.question-list {
  max-height: 52vh;
  overflow-y: auto;
  margin-top: 14px;
}
.question-item {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 12px 14px;
  margin-bottom: 12px;
}
.question-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}
.question-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  line-height: 1.6;
}
.question-tags {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
}
.question-desc {
  margin-top: 8px;
  font-size: 13px;
  color: #606266;
  line-height: 1.7;
  white-space: pre-wrap;
  background: #f7f8fa;
  border-radius: 6px;
  padding: 10px 12px;
}
.answer-label {
  margin: 10px 0 6px;
  font-size: 12px;
  font-weight: 600;
  color: #909399;
}
.answer-body {
  font-size: 13px;
  line-height: 1.8;
  color: #303133;
  white-space: pre-wrap;
  background: #f7f8fa;
  border-radius: 6px;
  padding: 10px 12px;
}
.answer-body.empty {
  color: #c0c4cc;
  font-style: italic;
}
.answer-body.solution {
  background: rgba(103, 194, 58, 0.08);
}
</style>
