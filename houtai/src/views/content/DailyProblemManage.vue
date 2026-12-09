<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'

interface ProblemOption { id: number; problemNo: string; title: string; difficulty: string }
interface DailyEntry {
  id: number
  problemId: number
  problemDate: string
  problemNo: string
  title: string
  difficulty: string
  status: string
  createdBy: string
  createdAt: string
}

const loading = ref(false)
const saving = ref(false)
const entries = ref<DailyEntry[]>([])
const problems = ref<ProblemOption[]>([])
const form = reactive({ date: '', problemId: null as number | null })

function unwrap(res: any) {
  if (res?.success === false) throw new Error(res.message || '请求失败')
  return res?.data ?? res
}

async function loadProblems() {
  try {
    const res: any = await request.get('/problems/all', { params: { status: 'ACTIVE', page: 1, size: 500, sort: 'asc', sortBy: 'id' } })
    const data = unwrap(res)
    problems.value = data.problems || []
  } catch (e: any) {
    ElMessage.error(e.message || '加载题目失败')
  }
}

async function loadData() {
  loading.value = true
  try {
    const res: any = await request.get('/admin/daily-problems')
    const data = unwrap(res)
    entries.value = Array.isArray(data) ? data : (data.list || [])
  } catch (e: any) {
    ElMessage.error(e.message || '加载每日一题失败')
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!form.date || !form.problemId) {
    ElMessage.warning('请选择日期和已上线题目')
    return
  }
  saving.value = true
  try {
    const res: any = await request.put('/admin/daily-problems', { date: form.date, problemId: form.problemId })
    unwrap(res)
    ElMessage.success('每日一题已保存')
    form.problemId = null
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function remove(row: DailyEntry) {
  try {
    await ElMessageBox.confirm(`确定取消 ${row.problemDate} 的平台每日一题吗？未设置时将自动选题。`, '提示', { type: 'warning' })
    const res: any = await request.delete(`/admin/daily-problems/${row.problemDate}`)
    unwrap(res)
    ElMessage.success('已取消')
    await loadData()
  } catch (e: any) {
    if (e !== 'cancel' && e?.message) ElMessage.error(e.message)
  }
}

function edit(row: DailyEntry) {
  form.date = row.problemDate
  form.problemId = Number(row.problemId)
  if (!problems.value.some(p => Number(p.id) === Number(row.problemId))) {
    problems.value.push({ id: Number(row.problemId), problemNo: row.problemNo, title: row.title, difficulty: row.difficulty })
  }
}

onMounted(() => {
  form.date = new Date().toLocaleDateString('sv-SE')
  loadProblems()
  loadData()
})
</script>

<template>
  <div class="daily-page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div><strong>每日一题管理</strong><span>用户有进行中计划时优先展示当天核心题，否则使用此处平台排期。</span></div>
          <el-button @click="loadData">刷新</el-button>
        </div>
      </template>
      <el-form inline>
        <el-form-item label="题目日期">
          <el-date-picker v-model="form.date" type="date" value-format="YYYY-MM-DD" :clearable="false" />
        </el-form-item>
        <el-form-item label="上线题目">
          <el-select v-model="form.problemId" filterable placeholder="搜索题号或标题" style="width: 360px">
            <el-option v-for="p in problems" :key="p.id" :value="Number(p.id)" :label="`#${p.problemNo} ${p.title}`" />
          </el-select>
        </el-form-item>
        <el-form-item><el-button type="primary" :loading="saving" @click="save">保存排期</el-button></el-form-item>
      </el-form>
      <el-alert type="info" :closable="false" title="同一天重复保存会覆盖原排期；取消排期后，系统会从 ACTIVE 题库确定性选题，页面不会为空。" />
    </el-card>

    <el-card shadow="never" class="list-card">
      <el-table v-loading="loading" :data="entries" stripe>
        <el-table-column prop="problemDate" label="日期" width="130" />
        <el-table-column prop="problemNo" label="题号" width="110" />
        <el-table-column prop="title" label="题目" min-width="220" />
        <el-table-column prop="difficulty" label="难度" width="100" />
        <el-table-column label="题目状态" width="110">
          <template #default="{ row }"><el-tag :type="row.status === 'ACTIVE' ? 'success' : 'danger'">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="createdBy" label="设置人" width="130" />
        <el-table-column prop="createdAt" label="设置时间" width="180" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="edit(row)">修改</el-button>
            <el-button link type="danger" @click="remove(row)">取消排期</el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty description="暂无人工排期，平台会自动选题" /></template>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.daily-page { padding: 20px; }
.card-header { display: flex; align-items: center; justify-content: space-between; gap: 20px; }
.card-header span { display: block; color: var(--el-text-color-secondary); font-size: 13px; margin-top: 6px; }
.list-card { margin-top: 16px; }
</style>
