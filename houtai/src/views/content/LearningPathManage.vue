<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { learningApi } from '@/api/learning'
import { problemApi } from '@/api/content'

function unwrap(res: any) {
  if (res?.success === false) throw new Error(res.message || '请求失败')
  return res?.data ?? res
}

const loading = ref(false)
const saving = ref(false)
const list = ref<any[]>([])
const filters = reactive({ keyword: '', status: '' })

const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const form = reactive<any>({
  title: '', subtitle: '', description: '', level: 'BEGINNER', cover: '', tags: '',
  estimatedDays: 30, sortOrder: 0, status: 'PUBLISHED', isVip: 0, priceCash: 0, priceCoin: 0
})

const problemsVisible = ref(false)
const currentPath = ref<any>(null)
const pathProblems = ref<any[]>([])
const problemKeyword = ref('')
const problemOptions = ref<any[]>([])
const addStage = ref('')
const batchText = ref('')

async function loadData() {
  loading.value = true
  try {
    const data = unwrap(await learningApi.paths({ keyword: filters.keyword || undefined, status: filters.status || undefined }))
    list.value = Array.isArray(data) ? data : (data.list || [])
  } catch (e: any) {
    ElMessage.error(e.message || '加载学习计划失败')
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  filters.keyword = ''
  filters.status = ''
  loadData()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    title: '', subtitle: '', description: '', level: 'BEGINNER', cover: '', tags: '',
    estimatedDays: 30, sortOrder: 0, status: 'PUBLISHED', isVip: 0, priceCash: 0, priceCoin: 0
  })
  dialogVisible.value = true
}

function openEdit(row: any) {
  editingId.value = row.id
  Object.assign(form, {
    title: row.title || '', subtitle: row.subtitle || '', description: row.description || '',
    level: row.level || 'BEGINNER', cover: row.cover || '', tags: row.tags || '',
    estimatedDays: Number(row.estimatedDays || 30), sortOrder: Number(row.sortOrder || 0),
    status: row.status || 'PUBLISHED', isVip: Number(row.isVip ?? 0) === 1 ? 1 : 0,
    priceCash: Number(row.priceCash || 0), priceCoin: Number(row.priceCoin || 0)
  })
  dialogVisible.value = true
}

async function savePath() {
  if (!form.title || !form.title.trim()) {
    ElMessage.warning('请填写计划名称')
    return
  }
  saving.value = true
  try {
    if (editingId.value) await learningApi.updatePath(editingId.value, { ...form })
    else await learningApi.createPath({ ...form })
    ElMessage.success('已保存')
    dialogVisible.value = false
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function removePath(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除学习计划《${row.title}》吗？计划题目与用户进度也会一并删除。`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    unwrap(await learningApi.deletePath(row.id))
    ElMessage.success('已删除')
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '删除失败')
  }
}

async function openProblems(row: any) {
  currentPath.value = row
  problemsVisible.value = true
  batchText.value = ''
  problemKeyword.value = ''
  problemOptions.value = []
  await loadPathProblems()
}

async function loadPathProblems() {
  if (!currentPath.value) return
  try {
    const data = unwrap(await learningApi.pathProblems(currentPath.value.id))
    const rows = Array.isArray(data) ? data : (data.list || [])
    pathProblems.value = rows.map((item: any, index: number) => ({
      problemId: Number(item.problemId),
      stage: item.stage || '',
      sortOrder: Number(item.sortOrder || index + 1),
      title: item.title || ''
    }))
  } catch (e: any) {
    ElMessage.error(e.message || '加载计划题目失败')
  }
}

async function searchProblems() {
  try {
    const data: any = await problemApi.getList({ page: 1, size: 30, keyword: problemKeyword.value || undefined })
    problemOptions.value = (data?.list || []).map((item: any) => ({
      id: Number(item.id),
      problemNo: item.problemNo || item.problem_no,
      title: item.title,
      difficulty: item.difficulty
    }))
  } catch (e: any) {
    ElMessage.error(e.message || '题库搜索失败')
  }
}

function addProblem(problem: any) {
  if (pathProblems.value.some((item) => item.problemId === problem.id)) {
    ElMessage.warning('该题目已在计划中')
    return
  }
  pathProblems.value.push({
    problemId: problem.id,
    title: problem.title,
    stage: addStage.value || '',
    sortOrder: pathProblems.value.length + 1
  })
}

function importBatch() {
  const lines = batchText.value.split(/\r?\n/).map((line) => line.trim()).filter(Boolean)
  let added = 0
  lines.forEach((line) => {
    const [idText, stageText] = line.split('|')
    const problemId = Number(idText.trim())
    if (!problemId || Number.isNaN(problemId)) return
    if (pathProblems.value.some((item) => item.problemId === problemId)) return
    pathProblems.value.push({
      problemId,
      title: '',
      stage: (stageText || '').trim(),
      sortOrder: pathProblems.value.length + 1
    })
    added += 1
  })
  batchText.value = ''
  ElMessage.success(`已导入 ${added} 道题目`)
}

function move(index: number, offset: number) {
  const target = index + offset
  if (target < 0 || target >= pathProblems.value.length) return
  const rows = pathProblems.value
  const temp = rows[index]
  rows[index] = rows[target]
  rows[target] = temp
  rows.forEach((item, i) => { item.sortOrder = i + 1 })
}

function removeProblem(index: number) {
  pathProblems.value.splice(index, 1)
  pathProblems.value.forEach((item, i) => { item.sortOrder = i + 1 })
}

async function savePathProblems() {
  if (!currentPath.value) return
  saving.value = true
  try {
    unwrap(await learningApi.savePathProblems(currentPath.value.id, pathProblems.value.map((item, index) => ({
      problemId: item.problemId,
      stage: item.stage || null,
      sortOrder: index + 1
    }))))
    ElMessage.success('题目配置已保存')
    problemsVisible.value = false
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

function levelText(level: string) {
  return level === 'ADVANCED' ? '高阶' : (level === 'INTERMEDIATE' ? '进阶' : '入门')
}

function statusText(status: string) {
  return status === 'PUBLISHED' ? '已发布' : '草稿'
}

function difficultyText(difficulty: string) {
  const value = String(difficulty || '').toLowerCase()
  return value === 'easy' ? '简单' : (value === 'hard' ? '困难' : '中等')
}

onMounted(loadData)
</script>

<template>
  <div class="learning-path-page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div>
            <strong>学习计划管理</strong>
            <span>前台「学习中心 → 系统化学习计划」，用户加入后按题目自动追踪完成进度。</span>
          </div>
          <div>
            <el-button @click="loadData">刷新</el-button>
            <el-button type="primary" @click="openCreate">新增学习计划</el-button>
          </div>
        </div>
      </template>

      <el-form inline>
        <el-form-item label="关键词">
          <el-input v-model="filters.keyword" placeholder="计划名称" clearable style="width: 220px" @keyup.enter="loadData" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="filters.status" placeholder="全部" clearable style="width: 140px">
            <el-option label="已发布" value="PUBLISHED" />
            <el-option label="草稿" value="DRAFT" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="loadData">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="学习计划" min-width="240">
          <template #default="{ row }">
            <div>{{ row.title }}</div>
            <div class="muted">{{ row.subtitle || row.tags }}</div>
          </template>
        </el-table-column>
        <el-table-column label="难度" width="90">
          <template #default="{ row }">{{ levelText(row.level) }}</template>
        </el-table-column>
        <el-table-column prop="problemCount" label="题目数" width="90" />
        <el-table-column prop="estimatedDays" label="建议天数" width="100" />
        <el-table-column prop="subscriberCount" label="加入人数" width="100" />
        <el-table-column prop="sortOrder" label="排序" width="80" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PUBLISHED' ? 'success' : 'info'" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openProblems(row)">题目配置</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="removePath(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑学习计划' : '新增学习计划'" width="720px">
      <el-form label-width="96px">
        <el-form-item label="计划名称" required>
          <el-input v-model="form.title" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="副标题">
          <el-input v-model="form.subtitle" maxlength="200" />
        </el-form-item>
        <el-form-item label="计划说明">
          <el-input v-model="form.description" type="textarea" :rows="4" />
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="form.level" style="width: 160px">
            <el-option label="入门" value="BEGINNER" />
            <el-option label="进阶" value="INTERMEDIATE" />
            <el-option label="高阶" value="ADVANCED" />
          </el-select>
        </el-form-item>
        <el-form-item label="标签">
          <el-input v-model="form.tags" placeholder="多个标签用英文逗号分隔，如：数组,字符串" />
        </el-form-item>
        <el-form-item label="封面地址">
          <el-input v-model="form.cover" placeholder="可留空" />
        </el-form-item>
        <el-form-item label="建议天数">
          <el-input-number v-model="form.estimatedDays" :min="1" :max="365" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio value="PUBLISHED">已发布</el-radio>
            <el-radio value="DRAFT">草稿</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="访问权限">
          <el-radio-group v-model="form.isVip">
            <el-radio :value="0">公开</el-radio>
            <el-radio :value="1">会员专属</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="现金价格">
          <el-input-number v-model="form.priceCash" :min="0" :precision="0" />
          <span class="muted" style="margin-left: 8px;">分，约 ¥{{ (form.priceCash / 100).toFixed(2) }}</span>
        </el-form-item>
        <el-form-item label="金币价格">
          <el-input-number v-model="form.priceCoin" :min="0" :precision="0" />
          <span class="muted" style="margin-left: 8px;">金币，0 表示不支持金币购买</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePath">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="problemsVisible" :title="`题目配置 - ${currentPath?.title || ''}`" width="960px">
      <el-row :gutter="16">
        <el-col :span="10">
          <div class="panel-title">从题库添加</div>
          <div style="display: flex; gap: 8px; margin-bottom: 8px;">
            <el-input v-model="problemKeyword" placeholder="题号 / 标题关键词" clearable @keyup.enter="searchProblems" />
            <el-button @click="searchProblems">搜索</el-button>
          </div>
          <el-table :data="problemOptions" height="360" border size="small">
            <el-table-column prop="problemNo" label="题号" width="80" />
            <el-table-column prop="title" label="题目" min-width="150" show-overflow-tooltip />
            <el-table-column label="难度" width="70">
              <template #default="{ row }">{{ difficultyText(row.difficulty) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="70">
              <template #default="{ row }">
                <el-button link type="primary" @click="addProblem(row)">添加</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="panel-title" style="margin-top: 12px;">批量导入</div>
          <el-input v-model="batchText" type="textarea" :rows="3" placeholder="每行一个题目 ID，可用 ID|阶段名 指定阶段" />
          <el-button size="small" style="margin-top: 8px;" @click="importBatch">导入</el-button>
        </el-col>
        <el-col :span="14">
          <div class="panel-title">已配置题目（保存后前台按此顺序展示）</div>
          <div style="display: flex; gap: 8px; margin-bottom: 8px;">
            <el-input v-model="addStage" placeholder="新增题目默认阶段名（可留空）" clearable />
          </div>
          <el-table :data="pathProblems" height="420" border size="small">
            <el-table-column prop="sortOrder" label="#" width="50" />
            <el-table-column prop="problemId" label="题目ID" width="90" />
            <el-table-column label="阶段" min-width="140">
              <template #default="{ row }">
                <el-input v-model="row.stage" size="small" placeholder="阶段名" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150">
              <template #default="{ $index }">
                <el-button link @click="move($index, -1)">上移</el-button>
                <el-button link @click="move($index, 1)">下移</el-button>
                <el-button link type="danger" @click="removeProblem($index)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-col>
      </el-row>
      <template #footer>
        <el-button @click="problemsVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="savePathProblems">保存题目配置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.card-header { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.card-header span { display: block; margin-top: 4px; font-size: 12px; color: #909399; }
.muted { color: #909399; font-size: 12px; }
.panel-title { font-size: 13px; font-weight: 600; margin-bottom: 8px; }
</style>
