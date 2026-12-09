<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'

const route = useRoute()
const router = useRouter()

const problems = ref<any[]>([])
const versions = ref<any[]>([])
const problemId = ref<number | null>(null)
const fromVersionId = ref<number | null>(null)
const toVersionId = ref<number | null>(null)
const fromVersion = ref<any>(null)
const toVersion = ref<any>(null)
const loading = ref(false)
const comparing = ref(false)
const rollingBack = ref(false)

const fields = [
  { key: 'problemNo', label: '题号' }, { key: 'title', label: '标题' },
  { key: 'difficulty', label: '难度' }, { key: 'tags', label: '标签' },
  { key: 'companies', label: '企业' }, { key: 'status', label: '状态' },
  { key: 'description', label: '题目描述', multiline: true }, { key: 'template', label: '代码模板', multiline: true }
]

const sortedVersions = computed(() => [...versions.value].sort((a, b) => Number(b.versionNo) - Number(a.versionNo)))
const diffRows = computed(() => {
  if (!fromVersion.value || !toVersion.value) return []
  return fields.map(field => ({
    ...field,
    before: stringify(fromVersion.value[field.key]),
    after: stringify(toVersion.value[field.key]),
    changed: stringify(fromVersion.value[field.key]) !== stringify(toVersion.value[field.key])
  }))
})

function stringify(value: any) {
  if (value == null) return ''
  return typeof value === 'string' ? value : JSON.stringify(value, null, 2)
}
function unwrap(res: any) {
  if (res?.success === false) throw new Error(res.message || '请求失败')
  return res?.data ?? res
}
function versionList(data: any) { return Array.isArray(data) ? data : (data.versions || data.list || []) }
function versionDetail(data: any) { return data.version || data }

async function loadProblems() {
  try {
    const res: any = await request.get('/problems/all', { params: { page: 1, size: 500, sort: 'asc', sortBy: 'id' } })
    problems.value = unwrap(res).problems || []
  } catch (e: any) { ElMessage.error(e.message || '加载题目失败') }
}

async function loadVersions() {
  if (!problemId.value) { versions.value = []; return }
  loading.value = true
  fromVersion.value = null; toVersion.value = null
  try {
    const res: any = await request.get(`/problems/${problemId.value}/versions`)
    versions.value = versionList(unwrap(res))
    const sorted = sortedVersions.value
    toVersionId.value = sorted[0]?.id || null
    fromVersionId.value = sorted[1]?.id || sorted[0]?.id || null
    if (toVersionId.value) await compare()
  } catch (e: any) {
    ElMessage.error(e.message || '加载版本失败')
  } finally { loading.value = false }
}

async function fetchVersion(id: number) {
  const res: any = await request.get(`/problems/${problemId.value}/versions/${id}`)
  return versionDetail(unwrap(res))
}

async function compare() {
  if (!fromVersionId.value || !toVersionId.value) {
    ElMessage.warning('请选择两个版本')
    return
  }
  comparing.value = true
  try {
    const [before, after] = await Promise.all([fetchVersion(fromVersionId.value), fetchVersion(toVersionId.value)])
    fromVersion.value = before; toVersion.value = after
  } catch (e: any) { ElMessage.error(e.message || '加载版本详情失败') }
  finally { comparing.value = false }
}

function selectBefore(row: any) { fromVersionId.value = row.id; compare() }
function selectAfter(row: any) { toVersionId.value = row.id; compare() }

async function rollback(row: any) {
  try {
    await ElMessageBox.confirm(`将以 v${row.versionNo} 的内容更新当前题目，并自动生成一个新版本。是否继续？`, '回滚题目', { type: 'warning' })
    rollingBack.value = true
    const res: any = await request.post(`/admin/problems/${problemId.value}/versions/${row.id}/rollback`, { changeNote: `回滚到 v${row.versionNo}` })
    unwrap(res)
    ElMessage.success('回滚成功，已生成新版本')
    await loadVersions()
  } catch (e: any) {
    if (e !== 'cancel' && e?.message) ElMessage.error(e.message)
  } finally { rollingBack.value = false }
}

// 从 OJ 题目管理跳转时通过 query 带入题目，直接加载该题版本
async function init() {
  await loadProblems()
  const fromQuery = Number(route.query.problemId)
  if (fromQuery) {
    problemId.value = fromQuery
    await loadVersions()
  }
}

onMounted(init)
</script>

<template>
  <div class="version-page">
    <el-card shadow="never">
      <template #header>
        <div class="header">
          <div><strong>题目版本管理</strong><span>新增、编辑自动留存快照；回滚不会覆盖历史，而是生成新版本。</span></div>
          <el-button link type="primary" @click="router.push('/content/problem')">返回题目列表</el-button>
        </div>
      </template>
      <el-form inline>
        <el-form-item label="选择题目">
          <el-select v-model="problemId" filterable placeholder="搜索题号或标题" style="width: 400px" @change="loadVersions">
            <el-option v-for="p in problems" :key="p.id" :value="Number(p.id)" :label="`#${p.problemNo} ${p.title}（${p.status}）`" />
          </el-select>
        </el-form-item>
        <el-form-item><el-button :disabled="!problemId" @click="loadVersions">刷新版本</el-button></el-form-item>
      </el-form>
    </el-card>

    <el-card v-if="problemId" shadow="never" class="section-card">
      <template #header><strong>版本记录</strong></template>
      <el-table v-loading="loading" :data="sortedVersions" stripe>
        <el-table-column label="版本" width="90"><template #default="{ row }"><el-tag>v{{ row.versionNo }}</el-tag></template></el-table-column>
        <el-table-column prop="title" label="标题" min-width="180" />
        <el-table-column prop="changeNote" label="变更说明" min-width="180" show-overflow-tooltip />
        <el-table-column prop="createdBy" label="操作人" width="120" />
        <el-table-column prop="createdAt" label="创建时间" width="180" />
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="{ row }"><el-button link @click="selectBefore(row)">设为旧版</el-button><el-button link @click="selectAfter(row)">设为新版</el-button><el-button link type="warning" :loading="rollingBack" @click="rollback(row)">回滚到此版</el-button></template>
        </el-table-column>
        <template #empty><el-empty description="该题暂无版本记录" /></template>
      </el-table>
    </el-card>

    <el-card v-if="problemId" shadow="never" class="section-card">
      <template #header><strong>字段级差异</strong></template>
      <el-form inline class="compare-form">
        <el-form-item label="旧版本"><el-select v-model="fromVersionId" style="width: 190px"><el-option v-for="v in versions" :key="v.id" :value="v.id" :label="`v${v.versionNo} · ${v.createdAt || ''}`" /></el-select></el-form-item>
        <el-form-item label="新版本"><el-select v-model="toVersionId" style="width: 190px"><el-option v-for="v in versions" :key="v.id" :value="v.id" :label="`v${v.versionNo} · ${v.createdAt || ''}`" /></el-select></el-form-item>
        <el-form-item><el-button type="primary" :loading="comparing" @click="compare">对比</el-button></el-form-item>
      </el-form>
      <el-table v-loading="comparing" :data="diffRows" :row-class-name="({ row }: any) => row.changed ? 'changed-row' : ''">
        <el-table-column prop="label" label="字段" width="110" />
        <el-table-column label="旧版本" min-width="300"><template #default="{ row }"><pre :class="{ multiline: row.multiline }">{{ row.before || '（空）' }}</pre></template></el-table-column>
        <el-table-column label="新版本" min-width="300"><template #default="{ row }"><pre :class="{ multiline: row.multiline }">{{ row.after || '（空）' }}</pre></template></el-table-column>
        <el-table-column label="结果" width="90"><template #default="{ row }"><el-tag :type="row.changed ? 'warning' : 'info'">{{ row.changed ? '有变化' : '一致' }}</el-tag></template></el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<style scoped>
.version-page { padding: 20px; }
.header { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.header span { display: block; color: var(--el-text-color-secondary); font-size: 13px; margin-top: 6px; }
.section-card { margin-top: 16px; }
.compare-form { margin-bottom: 12px; }
pre { margin: 0; white-space: pre-wrap; word-break: break-word; font-family: inherit; }
pre.multiline { max-height: 260px; overflow: auto; font-family: Consolas, monospace; font-size: 12px; }
:deep(.changed-row) { background: var(--el-color-warning-light-9); }
</style>
