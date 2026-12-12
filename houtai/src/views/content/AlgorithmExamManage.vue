<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'

const API_PREFIX = '/admin/algorithm-exam'

type TagType = 'primary' | 'success' | 'warning' | 'danger' | 'info'
type GenerateMode = 'AI' | 'RANDOM'

interface CandidateProblem {
  id: number
  problemNo?: string
  title: string
  difficulty?: string
  tags: string[]
  companies: string[]
}

interface PaperQuestion {
  problemId: number
  problemNo?: string
  title: string
  difficulty?: string
  score: number
  sortOrder?: number
  groupName?: string
}

interface AlgorithmPaper {
  id: number
  title: string
  description?: string
  source: string
  questionCount?: number
  totalScore?: number
  timeLimitMinutes?: number
  visibility: string
  status: string
  knowledgePoints?: string | string[]
  createdByName?: string
  createdBy?: string
  createdAt?: string
  questions?: PaperQuestion[]
}

const activeTab = ref<'papers' | 'records'>('papers')

// ==================== 试卷列表 ====================
const paperLoading = ref(false)
const papers = ref<AlgorithmPaper[]>([])
const paperTotal = ref(0)
const paperQuery = reactive({
  keyword: '',
  source: '',
  status: '',
  visibility: '',
  page: 1,
  pageSize: 10
})

async function loadPapers() {
  paperLoading.value = true
  try {
    const data: any = await request.get(`${API_PREFIX}/papers`, { params: paperQuery })
    papers.value = data?.list || []
    paperTotal.value = Number(data?.total || 0)
  } catch (error: any) {
    ElMessage.error(error?.message || '试卷列表加载失败')
  } finally {
    paperLoading.value = false
  }
}

function searchPapers() {
  paperQuery.page = 1
  loadPapers()
}

function changePaperPageSize() {
  paperQuery.page = 1
  loadPapers()
}

function sourceText(source: string) {
  const map: Record<string, string> = {
    AI: 'AI 组卷',
    RANDOM: '随机组卷',
    MANUAL: '手工组卷'
  }
  return map[source] || source || '-'
}

function sourceTagType(source: string): TagType {
  if (source === 'AI') return 'success'
  if (source === 'RANDOM') return 'warning'
  return 'primary'
}

function paperStatus(status: string): { type: TagType; text: string } {
  if (status === 'PUBLISHED') return { type: 'success', text: '已发布' }
  if (status === 'ARCHIVED') return { type: 'info', text: '已归档' }
  if (status === 'OFFLINE') return { type: 'info', text: '已下线' }
  return { type: 'warning', text: '草稿' }
}

const statusChangingId = ref<number | null>(null)

async function changePaperStatus(row: AlgorithmPaper, nextStatus: 'PUBLISHED' | 'DRAFT' | 'ARCHIVED') {
  const actionText = nextStatus === 'PUBLISHED' ? '发布' : nextStatus === 'ARCHIVED' ? '归档' : '下线'
  try {
    await ElMessageBox.confirm(`确定${actionText}竞赛试卷「${row.title}」？`, `${actionText}确认`, {
      type: 'warning'
    })
  } catch {
    return
  }

  statusChangingId.value = row.id
  try {
    await request.post(`${API_PREFIX}/papers/${row.id}/status`, { status: nextStatus })
    ElMessage.success(`${actionText}成功`)
    await loadPapers()
  } catch (error: any) {
    ElMessage.error(error?.message || `${actionText}失败`)
  } finally {
    statusChangingId.value = null
  }
}

const deletingPaperId = ref<number | null>(null)

async function removePaper(row: AlgorithmPaper) {
  try {
    await ElMessageBox.confirm(`删除竞赛试卷「${row.title}」后不可恢复，确定删除？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '确定删除',
      confirmButtonClass: 'el-button--danger'
    })
  } catch {
    return
  }

  deletingPaperId.value = row.id
  try {
    await request.delete(`${API_PREFIX}/papers/${row.id}`)
    ElMessage.success('删除成功')
    if (papers.value.length === 1 && paperQuery.page > 1) paperQuery.page -= 1
    await loadPapers()
    loadRecordPaperOptions()
  } catch (error: any) {
    ElMessage.error(error?.message || '删除失败')
  } finally {
    deletingPaperId.value = null
  }
}

// ==================== 手工组卷 ====================
const manualVisible = ref(false)
const manualSaving = ref(false)
const editingPaperId = ref<number | null>(null)
const manualId = ref<number | null>(null)
const manualForm = reactive({
  title: '',
  description: '',
  knowledgePoints: '',
  timeLimitMinutes: 60,
  visibility: 'PUBLIC',
  status: 'DRAFT'
})
const selectedQuestions = ref<PaperQuestion[]>([])
const candidateProblems = ref<CandidateProblem[]>([])
const candidateTotal = ref(0)
const candidateLoading = ref(false)
const candidateQuery = reactive({
  keyword: '',
  difficulty: '',
  page: 1,
  pageSize: 5
})

const manualTotalScore = computed(() =>
  selectedQuestions.value.reduce((total, question) => total + (Number(question.score) || 0), 0)
)

function normalizeNames(value: string | string[] | undefined): string[] {
  if (Array.isArray(value)) return value.map(item => String(item).trim()).filter(Boolean)
  if (!value) return []
  return String(value)
    .split(/[,，]/)
    .map(item => item.trim())
    .filter(Boolean)
}

function parseKnowledgePoints(value: string) {
  return normalizeNames(value)
}

function resetManualForm() {
  manualId.value = null
  manualForm.title = ''
  manualForm.description = ''
  manualForm.knowledgePoints = ''
  manualForm.timeLimitMinutes = 60
  manualForm.visibility = 'PUBLIC'
  manualForm.status = 'DRAFT'
  selectedQuestions.value = []
  candidateProblems.value = []
  candidateTotal.value = 0
  candidateQuery.keyword = ''
  candidateQuery.difficulty = ''
  candidateQuery.page = 1
  candidateQuery.pageSize = 5
}

function openCreatePaper() {
  resetManualForm()
  manualVisible.value = true
  loadCandidates()
}

async function openEditPaper(row: AlgorithmPaper) {
  editingPaperId.value = row.id
  try {
    const data: any = await request.get(`${API_PREFIX}/papers/${row.id}`)
    const paper: AlgorithmPaper = data
    resetManualForm()
    manualId.value = paper.id
    manualForm.title = paper.title || ''
    manualForm.description = paper.description || ''
    manualForm.knowledgePoints = Array.isArray(paper.knowledgePoints)
      ? paper.knowledgePoints.join(',')
      : paper.knowledgePoints || ''
    manualForm.timeLimitMinutes = paper.timeLimitMinutes || 60
    manualForm.visibility = paper.visibility || 'PUBLIC'
    manualForm.status = paper.status || 'DRAFT'
    selectedQuestions.value = (paper.questions || [])
      .map((question, index) => ({
        problemId: question.problemId,
        problemNo: question.problemNo,
        title: question.title,
        difficulty: question.difficulty,
        score: Number(question.score) || 1,
        sortOrder: question.sortOrder ?? index,
        groupName: question.groupName
      }))
      .sort((a, b) => (a.sortOrder ?? 0) - (b.sortOrder ?? 0))
    manualVisible.value = true
    loadCandidates()
  } catch (error: any) {
    ElMessage.error(error?.message || '试卷详情加载失败')
  } finally {
    editingPaperId.value = null
  }
}

async function loadCandidates() {
  candidateLoading.value = true
  try {
    const data: any = await request.get(`${API_PREFIX}/candidates`, { params: candidateQuery })
    candidateProblems.value = (data?.list || []).map((problem: any) => ({
      id: problem.id,
      problemNo: problem.problemNo,
      title: problem.title,
      difficulty: problem.difficulty,
      tags: normalizeNames(problem.tags),
      companies: normalizeNames(problem.companies)
    }))
    candidateTotal.value = Number(data?.total || 0)
  } catch (error: any) {
    ElMessage.error(error?.message || 'OJ 候选题加载失败')
  } finally {
    candidateLoading.value = false
  }
}

function searchCandidates() {
  candidateQuery.page = 1
  loadCandidates()
}

function changeCandidatePageSize() {
  candidateQuery.page = 1
  loadCandidates()
}

function isQuestionSelected(problemId: number) {
  return selectedQuestions.value.some(question => question.problemId === problemId)
}

function addQuestion(problem: CandidateProblem) {
  if (isQuestionSelected(problem.id)) {
    ElMessage.warning('该题目已在试卷中')
    return
  }
  selectedQuestions.value.push({
    problemId: problem.id,
    problemNo: problem.problemNo,
    title: problem.title,
    difficulty: problem.difficulty,
    score: 10
  })
}

function removeQuestion(index: number) {
  selectedQuestions.value.splice(index, 1)
}

async function saveManualPaper() {
  if (!manualForm.title.trim()) {
    ElMessage.warning('请填写试卷标题')
    return
  }
  if (!selectedQuestions.value.length) {
    ElMessage.warning('请至少添加一道题目')
    return
  }
  if (selectedQuestions.value.some(question => !Number.isFinite(Number(question.score)) || Number(question.score) < 1)) {
    ElMessage.warning('每道题的分值必须至少为 1 分')
    return
  }
  if (!manualForm.timeLimitMinutes || manualForm.timeLimitMinutes < 5 || manualForm.timeLimitMinutes > 300) {
    ElMessage.warning('考试时长需为 5-300 分钟')
    return
  }

  manualSaving.value = true
  try {
    const payload = {
      title: manualForm.title.trim(),
      description: manualForm.description.trim(),
      questions: selectedQuestions.value.map(question => ({
        problemId: question.problemId,
        score: Number(question.score)
      })),
      totalScore: manualTotalScore.value,
      timeLimitMinutes: manualForm.timeLimitMinutes,
      visibility: manualForm.visibility,
      status: manualForm.status,
      knowledgePoints: parseKnowledgePoints(manualForm.knowledgePoints)
    }
    if (manualId.value) {
      await request.put(`${API_PREFIX}/papers/${manualId.value}`, payload)
    } else {
      await request.post(`${API_PREFIX}/papers`, payload)
    }
    ElMessage.success(manualId.value ? '试卷已更新' : '试卷已创建')
    manualVisible.value = false
    await loadPapers()
    loadRecordPaperOptions()
  } catch (error: any) {
    ElMessage.error(error?.message || '保存失败')
  } finally {
    manualSaving.value = false
  }
}

// ==================== AI / 随机组卷 ====================
const generateVisible = ref(false)
const generateLoading = ref(false)
const generateMode = ref<GenerateMode>('AI')
const generateForm = reactive({
  title: '',
  description: '',
  count: 10,
  easyCount: 0,
  mediumCount: 0,
  hardCount: 0,
  knowledgePoints: '',
  totalScore: 100,
  timeLimitMinutes: 60,
  visibility: 'PUBLIC',
  publish: false
})

const generateDialogTitle = computed(() => (generateMode.value === 'AI' ? 'AI 智能组卷' : '随机组卷'))
const difficultyTotal = computed(
  () => (Number(generateForm.easyCount) || 0) + (Number(generateForm.mediumCount) || 0) + (Number(generateForm.hardCount) || 0)
)
const useDefaultDifficulty = computed(() => difficultyTotal.value === 0)
const difficultyMismatch = computed(
  () => !useDefaultDifficulty.value && difficultyTotal.value !== Number(generateForm.count)
)

function openGenerateDialog(mode: GenerateMode) {
  generateMode.value = mode
  generateForm.title = ''
  generateForm.description = ''
  generateForm.count = 10
  generateForm.easyCount = 0
  generateForm.mediumCount = 0
  generateForm.hardCount = 0
  generateForm.knowledgePoints = ''
  generateForm.totalScore = 100
  generateForm.timeLimitMinutes = 60
  generateForm.visibility = 'PUBLIC'
  generateForm.publish = false
  generateVisible.value = true
}

async function generatePaper() {
  if (!generateForm.title.trim()) {
    ElMessage.warning('请填写试卷标题')
    return
  }
  if (!generateForm.count || generateForm.count < 1) {
    ElMessage.warning('总题数必须至少为 1')
    return
  }
  if (difficultyMismatch.value) {
    ElMessage.warning(`自定义难度题数合计为 ${difficultyTotal.value}，必须与总题数 ${generateForm.count} 一致；三者均填 0 可使用默认比例`)
    return
  }
  if (!generateForm.totalScore || generateForm.totalScore < 1) {
    ElMessage.warning('总分必须至少为 1 分')
    return
  }
  if (!generateForm.timeLimitMinutes || generateForm.timeLimitMinutes < 5 || generateForm.timeLimitMinutes > 300) {
    ElMessage.warning('考试时长需为 5-300 分钟')
    return
  }

  generateLoading.value = true
  try {
    const endpoint = generateMode.value === 'AI' ? 'ai' : 'random'
    const data: any = await request.post(`${API_PREFIX}/${endpoint}`, {
      title: generateForm.title.trim(),
      description: generateForm.description.trim(),
      count: generateForm.count,
      easyCount: generateForm.easyCount,
      mediumCount: generateForm.mediumCount,
      hardCount: generateForm.hardCount,
      knowledgePoints: parseKnowledgePoints(generateForm.knowledgePoints),
      totalScore: generateForm.totalScore,
      timeLimitMinutes: generateForm.timeLimitMinutes,
      visibility: generateForm.visibility,
      status: generateForm.publish ? 'PUBLISHED' : 'DRAFT'
    }, { timeout: generateMode.value === 'AI' ? 120000 : 30000 })
    ElMessage.success(`${generateDialogTitle.value}成功${data?.title ? `：${data.title}` : ''}`)
    generateVisible.value = false
    await loadPapers()
    loadRecordPaperOptions()
  } catch (error: any) {
    ElMessage.error(error?.message || `${generateDialogTitle.value}失败`)
  } finally {
    generateLoading.value = false
  }
}

// ==================== 考试记录 ====================
const recordLoading = ref(false)
const records = ref<any[]>([])
const recordTotal = ref(0)
const recordQuery = reactive({
  paperId: undefined as number | undefined,
  userId: undefined as number | undefined,
  keyword: '',
  page: 1,
  pageSize: 10
})
const recordPaperOptions = ref<AlgorithmPaper[]>([])
const recordPaperOptionsLoading = ref(false)

async function loadRecordPaperOptions() {
  recordPaperOptionsLoading.value = true
  try {
    const data: any = await request.get(`${API_PREFIX}/papers`, {
      params: { keyword: '', source: '', status: '', visibility: '', page: 1, pageSize: 100 }
    })
    recordPaperOptions.value = data?.list || []
  } catch (error: any) {
    ElMessage.error(error?.message || '试卷筛选项加载失败')
  } finally {
    recordPaperOptionsLoading.value = false
  }
}

async function loadRecords() {
  recordLoading.value = true
  try {
    const data: any = await request.get(`${API_PREFIX}/records`, { params: recordQuery })
    records.value = data?.list || []
    recordTotal.value = Number(data?.total || 0)
  } catch (error: any) {
    ElMessage.error(error?.message || '考试记录加载失败')
  } finally {
    recordLoading.value = false
  }
}

function searchRecords() {
  recordQuery.page = 1
  loadRecords()
}

function changeRecordPageSize() {
  recordQuery.page = 1
  loadRecords()
}

function handleTabChange(name: string | number) {
  if (name === 'records') {
    loadRecords()
    loadRecordPaperOptions()
  } else if (name === 'papers') {
    loadPapers()
  }
}

function recordStatus(status: string): { type: TagType; text: string } {
  if (['SUBMITTED', 'FINISHED', 'COMPLETED'].includes(status)) return { type: 'success', text: '已交卷' }
  if (['TIMEOUT', 'EXPIRED'].includes(status)) return { type: 'info', text: '已超时' }
  if (['ONGOING', 'IN_PROGRESS'].includes(status)) return { type: 'warning', text: '进行中' }
  return { type: 'info', text: status || '未知' }
}

function formatTime(value?: string) {
  if (!value) return '-'
  return String(value).replace('T', ' ').replace(/\.\d+$/, '')
}

function formatDuration(seconds?: number | null) {
  if (seconds === undefined || seconds === null) return '-'
  const total = Math.max(0, Math.floor(Number(seconds) || 0))
  const hours = Math.floor(total / 3600)
  const minutes = Math.floor((total % 3600) / 60)
  const remainingSeconds = total % 60
  if (hours) return `${hours} 时 ${minutes} 分 ${remainingSeconds} 秒`
  if (minutes) return `${minutes} 分 ${remainingSeconds} 秒`
  return `${remainingSeconds} 秒`
}

function difficultyText(difficulty?: string) {
  const map: Record<string, string> = {
    easy: '简单',
    medium: '中等',
    hard: '困难',
    EASY: '简单',
    MEDIUM: '中等',
    HARD: '困难'
  }
  return difficulty ? map[difficulty] || difficulty : '-'
}

function difficultyTagType(difficulty?: string): TagType {
  const normalized = difficulty?.toLowerCase()
  if (normalized === 'easy' || difficulty === '简单') return 'success'
  if (normalized === 'medium' || difficulty === '中等') return 'warning'
  if (normalized === 'hard' || difficulty === '困难') return 'danger'
  return 'info'
}

// ==================== 记录详情 ====================
const recordVisible = ref(false)
const recordDetailLoading = ref(false)
const recordDetail = ref<any>(null)

async function openRecordDetail(row: any) {
  recordVisible.value = true
  recordDetail.value = null
  recordDetailLoading.value = true
  try {
    recordDetail.value = await request.get(`${API_PREFIX}/records/${row.id}`)
  } catch (error: any) {
    ElMessage.error(error?.message || '考试记录详情加载失败')
  } finally {
    recordDetailLoading.value = false
  }
}

function submissionsFor(problemId: number) {
  const submissions = recordDetail.value?.submissions || []
  return submissions
    .filter((submission: any) => Number(submission.problemId) === Number(problemId))
    .sort((a: any, b: any) => String(a.submitTime || '').localeCompare(String(b.submitTime || '')))
}

function latestSubmissionFor(problemId: number) {
  const submissions = submissionsFor(problemId)
  return submissions.length ? submissions[submissions.length - 1] : null
}

function submissionStatusText(status?: string) {
  const map: Record<string, string> = {
    AC: '已通过',
    WA: '答案错误',
    CE: '编译错误',
    RE: '运行错误',
    TLE: '运行超时',
    ACCEPTED: '已通过',
    WRONG_ANSWER: '答案错误',
    TIME_LIMIT_EXCEEDED: '运行超时',
    MEMORY_LIMIT_EXCEEDED: '内存超限',
    RUNTIME_ERROR: '运行错误',
    COMPILE_ERROR: '编译错误',
    PENDING: '判题中',
    JUDGING: '判题中'
  }
  return status ? map[status] || status : '未提交'
}

function submissionTagType(status?: string): TagType {
  if (status === 'AC' || status === 'ACCEPTED' || status === 'Accepted') return 'success'
  if (status === 'PENDING' || status === 'JUDGING') return 'warning'
  if (!status) return 'info'
  return 'danger'
}

function languageText(language?: string) {
  if (!language || language.toLowerCase() === 'java') return 'Java'
  return language
}

function formatJudgeLog(log: any) {
  if (log === undefined || log === null || log === '') return '暂无判题日志'
  return typeof log === 'string' ? log : JSON.stringify(log, null, 2)
}

onMounted(() => {
  loadPapers()
  loadRecordPaperOptions()
})
</script>

<template>
  <div class="algorithm-exam-manage">
    <el-tabs v-model="activeTab" @tab-change="handleTabChange">
      <el-tab-pane label="竞赛试卷" name="papers">
        <el-card shadow="never">
          <div class="toolbar">
            <el-input
              v-model="paperQuery.keyword"
              placeholder="按竞赛标题搜索"
              clearable
              style="width: 210px"
              @keyup.enter="searchPapers"
              @clear="searchPapers"
            />
            <el-select v-model="paperQuery.source" placeholder="来源" clearable style="width: 125px" @change="searchPapers">
              <el-option label="AI 组卷" value="AI" />
              <el-option label="随机组卷" value="RANDOM" />
              <el-option label="手工组卷" value="MANUAL" />
            </el-select>
            <el-select v-model="paperQuery.status" placeholder="状态" clearable style="width: 120px" @change="searchPapers">
              <el-option label="已发布" value="PUBLISHED" />
              <el-option label="草稿" value="DRAFT" />
              <el-option label="已归档" value="ARCHIVED" />
            </el-select>
            <el-select v-model="paperQuery.visibility" placeholder="可见性" clearable style="width: 120px" @change="searchPapers">
              <el-option label="公开" value="PUBLIC" />
              <el-option label="私有" value="PRIVATE" />
            </el-select>
            <el-button type="primary" @click="searchPapers">查询</el-button>
            <div class="toolbar-right">
              <el-button type="success" @click="openCreatePaper">手工组卷</el-button>
              <el-button type="warning" plain @click="openGenerateDialog('RANDOM')">随机组卷</el-button>
              <el-button type="primary" plain @click="openGenerateDialog('AI')">AI 智能组卷</el-button>
            </div>
          </div>

          <el-table
            :data="papers"
            v-loading="paperLoading"
            border
            stripe
            empty-text="暂无竞赛试卷"
            style="margin-top: 12px"
          >
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="title" label="竞赛标题" min-width="190" show-overflow-tooltip />
            <el-table-column label="来源" width="105">
              <template #default="{ row }">
                <el-tag size="small" :type="sourceTagType(row.source)">{{ sourceText(row.source) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="questionCount" label="题数" width="75" />
            <el-table-column prop="totalScore" label="总分" width="75" />
            <el-table-column prop="timeLimitMinutes" label="时限(分)" width="90" />
            <el-table-column label="可见性" width="85">
              <template #default="{ row }">{{ row.visibility === 'PUBLIC' ? '公开' : '私有' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="95">
              <template #default="{ row }">
                <el-tag size="small" :type="paperStatus(row.status).type">{{ paperStatus(row.status).text }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="创建人" width="110" show-overflow-tooltip>
              <template #default="{ row }">{{ row.createdByName || row.createdBy || '-' }}</template>
            </el-table-column>
            <el-table-column label="创建时间" width="165">
              <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="310" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" :loading="editingPaperId === row.id" @click="openEditPaper(row)">编辑</el-button>
                <el-button
                  v-if="row.status !== 'PUBLISHED'"
                  link
                  type="success"
                  :loading="statusChangingId === row.id"
                  @click="changePaperStatus(row, 'PUBLISHED')"
                >发布</el-button>
                <el-button
                  v-else
                  link
                  type="warning"
                  :loading="statusChangingId === row.id"
                  @click="changePaperStatus(row, 'DRAFT')"
                >下线</el-button>
                <el-button
                  v-if="row.status !== 'ARCHIVED'"
                  link
                  type="info"
                  :loading="statusChangingId === row.id"
                  @click="changePaperStatus(row, 'ARCHIVED')"
                >归档</el-button>
                <el-button
                  link
                  type="danger"
                  :loading="deletingPaperId === row.id"
                  @click="removePaper(row)"
                >删除</el-button>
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
            @size-change="changePaperPageSize"
          />
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="考试记录" name="records">
        <el-card shadow="never">
          <div class="toolbar">
            <el-select
              v-model="recordQuery.paperId"
              placeholder="选择竞赛试卷"
              clearable
              filterable
              :loading="recordPaperOptionsLoading"
              style="width: 230px"
              @change="searchRecords"
            >
              <el-option v-for="paper in recordPaperOptions" :key="paper.id" :label="paper.title" :value="paper.id" />
            </el-select>
            <el-input-number
              v-model="recordQuery.userId"
              :min="1"
              :controls="false"
              placeholder="用户 ID"
              style="width: 130px"
              @change="searchRecords"
            />
            <el-input
              v-model="recordQuery.keyword"
              placeholder="按考生 / 试卷搜索"
              clearable
              style="width: 220px"
              @keyup.enter="searchRecords"
              @clear="searchRecords"
            />
            <el-button type="primary" @click="searchRecords">查询</el-button>
          </div>

          <el-table
            :data="records"
            v-loading="recordLoading"
            border
            stripe
            empty-text="暂无考试记录"
            style="margin-top: 12px"
          >
            <el-table-column prop="id" label="记录ID" width="85" />
            <el-table-column label="考生" min-width="130" show-overflow-tooltip>
              <template #default="{ row }">{{ row.nickname || row.username || row.userId || '-' }}</template>
            </el-table-column>
            <el-table-column prop="paperTitle" label="竞赛试卷" min-width="190" show-overflow-tooltip />
            <el-table-column label="状态" width="95">
              <template #default="{ row }">
                <el-tag size="small" :type="recordStatus(row.status).type">{{ recordStatus(row.status).text }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="score" label="得分" width="85" />
            <el-table-column label="通过题数" width="105">
              <template #default="{ row }">{{ row.acceptedCount ?? 0 }} / {{ row.totalCount ?? 0 }}</template>
            </el-table-column>
            <el-table-column label="用时" width="130">
              <template #default="{ row }">{{ formatDuration(row.durationSeconds) }}</template>
            </el-table-column>
            <el-table-column label="开始时间" width="165">
              <template #default="{ row }">{{ formatTime(row.startedAt) }}</template>
            </el-table-column>
            <el-table-column label="交卷时间" width="165">
              <template #default="{ row }">{{ formatTime(row.submittedAt) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openRecordDetail(row)">查看提交</el-button>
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
            @size-change="changeRecordPageSize"
          />
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <!-- 手工组卷 -->
    <el-dialog
      v-model="manualVisible"
      :title="manualId ? '编辑竞赛试卷' : '手工组卷'"
      width="1100px"
      top="4vh"
      class="manual-paper-dialog"
      :close-on-click-modal="false"
    >
      <el-alert
        title="竞赛题目来自现有 OJ 题库，首版作答语言仅支持 Java。"
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom: 16px"
      />
      <el-form label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="竞赛标题" required>
              <el-input v-model="manualForm.title" maxlength="200" placeholder="例如：Java 算法周赛" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="知识点">
              <el-input v-model="manualForm.knowledgePoints" placeholder="多个知识点用逗号分隔，选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="考试时长" required>
              <el-input-number v-model="manualForm.timeLimitMinutes" :min="5" :max="300" :step="5" />
              <span class="unit">分钟</span>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="可见性">
              <el-select v-model="manualForm.visibility" style="width: 210px">
                <el-option label="公开（所有用户可见）" value="PUBLIC" />
                <el-option label="私有（仅创建人）" value="PRIVATE" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="manualForm.status" style="width: 210px">
                <el-option label="草稿" value="DRAFT" />
                <el-option label="发布" value="PUBLISHED" />
                <el-option label="已归档" value="ARCHIVED" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="自动总分">
              <el-input :model-value="`${manualTotalScore} 分`" disabled style="width: 210px" />
              <span class="unit">由各题分值自动求和</span>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="竞赛说明">
              <el-input
                v-model="manualForm.description"
                type="textarea"
                :rows="2"
                maxlength="500"
                show-word-limit
                placeholder="填写竞赛规则或说明，选填"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <el-divider content-position="left">选择 OJ 题目</el-divider>
      <div class="candidate-toolbar">
        <el-input
          v-model="candidateQuery.keyword"
          placeholder="按题号、标题或标签搜索"
          clearable
          style="width: 260px"
          @keyup.enter="searchCandidates"
          @clear="searchCandidates"
        />
        <el-select
          v-model="candidateQuery.difficulty"
          placeholder="难度"
          clearable
          style="width: 120px"
          @change="searchCandidates"
        >
          <el-option label="简单" value="easy" />
          <el-option label="中等" value="medium" />
          <el-option label="困难" value="hard" />
        </el-select>
        <el-button type="primary" @click="searchCandidates">搜索题目</el-button>
      </div>

      <el-table
        :data="candidateProblems"
        v-loading="candidateLoading"
        border
        stripe
        size="small"
        max-height="260"
        empty-text="暂无符合条件的 OJ 题目"
        style="margin-top: 10px"
      >
        <el-table-column label="题号" width="90">
          <template #default="{ row }">{{ row.problemNo || row.id }}</template>
        </el-table-column>
        <el-table-column prop="title" label="题目" min-width="190" show-overflow-tooltip />
        <el-table-column label="难度" width="80">
          <template #default="{ row }">
            <el-tag size="small" :type="difficultyTagType(row.difficulty)">{{ difficultyText(row.difficulty) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="标签" min-width="160">
          <template #default="{ row }">
            <el-tag v-for="tag in row.tags" :key="tag" size="small" class="meta-tag">{{ tag }}</el-tag>
            <span v-if="!row.tags.length">-</span>
          </template>
        </el-table-column>
        <el-table-column label="企业" min-width="130">
          <template #default="{ row }">
            <el-tag v-for="company in row.companies" :key="company" size="small" type="info" class="meta-tag">
              {{ company }}
            </el-tag>
            <span v-if="!row.companies.length">-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="isQuestionSelected(row.id)" @click="addQuestion(row)">
              {{ isQuestionSelected(row.id) ? '已添加' : '添加' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination
        style="margin-top: 10px; justify-content: flex-end"
        layout="total, prev, pager, next, sizes"
        :total="candidateTotal"
        v-model:current-page="candidateQuery.page"
        v-model:page-size="candidateQuery.pageSize"
        :page-sizes="[5, 10, 20]"
        @current-change="loadCandidates"
        @size-change="changeCandidatePageSize"
      />

      <el-divider content-position="left">
        已选题目（{{ selectedQuestions.length }} 题，共 {{ manualTotalScore }} 分，按添加顺序保存）
      </el-divider>
      <el-table
        :data="selectedQuestions"
        border
        size="small"
        max-height="250"
        empty-text="请从上方候选题中添加，至少选择一道题"
      >
        <el-table-column label="顺序" width="65">
          <template #default="{ $index }">{{ $index + 1 }}</template>
        </el-table-column>
        <el-table-column label="题号" width="90">
          <template #default="{ row }">{{ row.problemNo || row.problemId }}</template>
        </el-table-column>
        <el-table-column prop="title" label="题目" min-width="250" show-overflow-tooltip />
        <el-table-column label="难度" width="90">
          <template #default="{ row }">{{ difficultyText(row.difficulty) }}</template>
        </el-table-column>
        <el-table-column label="分值" width="155">
          <template #default="{ row }">
            <el-input-number v-model="row.score" :min="1" :max="1000" :precision="0" size="small" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeQuestion($index)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="manualVisible = false">取消</el-button>
        <el-button type="primary" :loading="manualSaving" @click="saveManualPaper">
          {{ manualId ? '保存修改' : '创建试卷' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- AI / 随机组卷 -->
    <el-dialog
      v-model="generateVisible"
      :title="generateDialogTitle"
      width="760px"
      top="6vh"
      :close-on-click-modal="false"
    >
      <el-alert type="info" :closable="false" show-icon style="margin-bottom: 16px">
        <template #title>
          {{ generateMode === 'AI' ? 'AI 将根据条件从现有 OJ 题库智能抽题。' : '系统将根据条件从现有 OJ 题库随机抽题。' }}
          首版作答语言仅支持 Java。
        </template>
      </el-alert>
      <el-form label-width="110px">
        <el-form-item label="竞赛标题" required>
          <el-input v-model="generateForm.title" maxlength="200" placeholder="请输入竞赛标题" />
        </el-form-item>
        <el-form-item label="竞赛说明">
          <el-input
            v-model="generateForm.description"
            type="textarea"
            :rows="2"
            maxlength="500"
            show-word-limit
            placeholder="填写竞赛规则或说明，选填"
          />
        </el-form-item>
        <el-form-item label="总题数" required>
          <el-input-number v-model="generateForm.count" :min="1" :max="100" :precision="0" />
          <span class="unit">题</span>
        </el-form-item>
        <el-form-item label="难度题数">
          <div class="count-row">
            <span class="count-label">简单</span>
            <el-input-number v-model="generateForm.easyCount" :min="0" :max="100" :precision="0" size="small" />
            <span class="count-label">中等</span>
            <el-input-number v-model="generateForm.mediumCount" :min="0" :max="100" :precision="0" size="small" />
            <span class="count-label">困难</span>
            <el-input-number v-model="generateForm.hardCount" :min="0" :max="100" :precision="0" size="small" />
          </div>
          <div class="difficulty-tip" :class="{ error: difficultyMismatch }">
            <template v-if="useDefaultDifficulty">
              三种难度均为 0，后端将按总题数使用默认难度比例。
            </template>
            <template v-else>
              自定义难度合计 {{ difficultyTotal }} / {{ generateForm.count }} 题，三者合计必须等于总题数。
            </template>
          </div>
        </el-form-item>
        <el-form-item label="知识点">
          <el-input
            v-model="generateForm.knowledgePoints"
            placeholder="多个知识点用逗号分隔，例如：数组,动态规划；留空不限"
          />
        </el-form-item>
        <el-form-item label="总分" required>
          <el-input-number v-model="generateForm.totalScore" :min="1" :max="10000" :precision="0" />
          <span class="unit">分</span>
        </el-form-item>
        <el-form-item label="考试时长" required>
          <el-input-number v-model="generateForm.timeLimitMinutes" :min="5" :max="300" :step="5" />
          <span class="unit">分钟</span>
        </el-form-item>
        <el-form-item label="可见性">
          <el-select v-model="generateForm.visibility" style="width: 220px">
            <el-option label="公开（所有用户可见）" value="PUBLIC" />
            <el-option label="私有（仅创建人）" value="PRIVATE" />
          </el-select>
        </el-form-item>
        <el-form-item label="是否发布">
          <el-switch
            v-model="generateForm.publish"
            inline-prompt
            active-text="发布"
            inactive-text="草稿"
            active-color="#13ce66"
            inactive-color="#909399"
          />
          <span class="unit">{{ generateForm.publish ? '创建后立即发布' : '创建后保存为草稿' }}</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="generateVisible = false">取消</el-button>
        <el-button type="primary" :loading="generateLoading" @click="generatePaper">
          {{ generateLoading ? '组卷中…' : '开始组卷' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 竞赛提交详情 -->
    <el-drawer v-model="recordVisible" title="竞赛提交详情" size="1050px" :close-on-click-modal="false">
      <div v-loading="recordDetailLoading" class="record-detail-body">
        <template v-if="recordDetail">
          <el-descriptions :column="3" border size="small">
            <el-descriptions-item label="考生">
              {{ recordDetail.record?.nickname || recordDetail.record?.username || recordDetail.record?.userId || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="竞赛试卷" :span="2">
              {{ recordDetail.record?.paperTitle || recordDetail.paper?.title || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              {{ recordStatus(recordDetail.record?.status).text }}
            </el-descriptions-item>
            <el-descriptions-item label="得分">{{ recordDetail.record?.score ?? 0 }}</el-descriptions-item>
            <el-descriptions-item label="通过题数">
              {{ recordDetail.record?.acceptedCount ?? 0 }} / {{ recordDetail.record?.totalCount ?? 0 }}
            </el-descriptions-item>
            <el-descriptions-item label="用时">{{ formatDuration(recordDetail.record?.durationSeconds) }}</el-descriptions-item>
            <el-descriptions-item label="开始时间">{{ formatTime(recordDetail.record?.startedAt) }}</el-descriptions-item>
            <el-descriptions-item label="交卷时间">{{ formatTime(recordDetail.record?.submittedAt) }}</el-descriptions-item>
            <el-descriptions-item v-if="recordDetail.record?.status === 'IN_PROGRESS'" label="剩余时间" :span="3">
              {{ formatDuration(recordDetail.remainingSeconds) }}
            </el-descriptions-item>
          </el-descriptions>

          <el-divider content-position="left">试卷题目与本场提交</el-divider>
          <el-empty
            v-if="!(recordDetail.paper?.questions || []).length"
            description="暂无试卷题目"
            :image-size="80"
          />
          <div
            v-for="(question, questionIndex) in recordDetail.paper?.questions || []"
            :key="question.problemId"
            class="question-item"
          >
            <div class="question-head">
              <div>
                <span class="question-index">{{ Number(questionIndex) + 1 }}.</span>
                <span class="question-title">{{ question.title }}</span>
                <span v-if="question.problemNo" class="question-no">（{{ question.problemNo }}）</span>
              </div>
              <div class="question-tags">
                <el-tag size="small" :type="difficultyTagType(question.difficulty)">
                  {{ difficultyText(question.difficulty) }}
                </el-tag>
                <el-tag size="small" type="warning">{{ question.score }} 分</el-tag>
                <el-tag
                  size="small"
                  :type="submissionTagType(latestSubmissionFor(question.problemId)?.status)"
                >
                  {{ submissionStatusText(latestSubmissionFor(question.problemId)?.status) }}
                </el-tag>
              </div>
            </div>

            <el-empty
              v-if="!submissionsFor(question.problemId).length"
              description="该题暂无提交"
              :image-size="60"
            />
            <div
              v-for="(submission, submissionIndex) in submissionsFor(question.problemId)"
              :key="submission.id ?? `${question.problemId}-${submissionIndex}`"
              class="submission-item"
            >
              <div class="submission-head">
                <span class="submission-title">第 {{ Number(submissionIndex) + 1 }} 次提交</span>
                <div class="submission-tags">
                  <el-tag size="small" :type="submissionTagType(submission.status)">
                    {{ submissionStatusText(submission.status) }}
                  </el-tag>
                  <el-tag size="small" type="info">{{ languageText(submission.language) }}</el-tag>
                  <span>运行时间：{{ submission.runtime ?? '-' }} ms</span>
                  <span>内存：{{ submission.memory ?? '-' }}</span>
                  <span>提交时间：{{ formatTime(submission.submitTime) }}</span>
                </div>
              </div>
              <el-alert
                v-if="submission.errorMessage"
                :title="submission.errorMessage"
                type="error"
                :closable="false"
                class="submission-error"
              />
              <div class="submission-label">Java 代码</div>
              <pre class="code-block">{{ submission.code || '// 未提交代码' }}</pre>
              <div class="submission-label">判题日志</div>
              <pre class="judge-log">{{ formatJudgeLog(submission.judgeLog) }}</pre>
            </div>
          </div>
        </template>
        <el-empty v-else-if="!recordDetailLoading" description="暂无记录详情" />
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.algorithm-exam-manage {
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

.candidate-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.meta-tag {
  margin: 2px 4px 2px 0;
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

.difficulty-tip {
  width: 100%;
  margin-top: 6px;
  color: #409eff;
  font-size: 12px;
  line-height: 1.6;
}

.difficulty-tip.error {
  color: #f56c6c;
}

.record-detail-body {
  min-height: 240px;
}

.question-item {
  border: 1px solid #ebeef5;
  border-radius: 8px;
  padding: 14px;
  margin-bottom: 14px;
}

.question-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}

.question-index,
.question-title {
  color: #303133;
  font-size: 14px;
  font-weight: 600;
  line-height: 1.7;
}

.question-no {
  color: #909399;
  font-size: 12px;
}

.question-tags,
.submission-tags {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  flex-shrink: 0;
}

.submission-item {
  margin-top: 14px;
  padding: 12px;
  background: #f7f8fa;
  border-radius: 6px;
}

.submission-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.submission-title {
  color: #303133;
  font-size: 13px;
  font-weight: 600;
}

.submission-tags {
  color: #909399;
  font-size: 12px;
}

.submission-error {
  margin-top: 10px;
}

.submission-label {
  margin: 12px 0 6px;
  color: #606266;
  font-size: 12px;
  font-weight: 600;
}

.code-block,
.judge-log {
  margin: 0;
  padding: 12px;
  overflow: auto;
  border-radius: 6px;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  line-height: 1.7;
}

.code-block {
  max-height: 360px;
  color: #e6edf3;
  background: #1f2937;
}

.judge-log {
  max-height: 240px;
  color: #606266;
  background: #fff;
  border: 1px solid #e4e7ed;
}

:deep(.manual-paper-dialog .el-dialog__body) {
  max-height: 76vh;
  overflow-y: auto;
}
</style>
