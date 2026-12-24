<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { learningApi } from '@/api/learning'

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
  title: '', subtitle: '', summary: '', cover: '', category: '面试', level: 'BEGINNER',
  author: 'AlgoVize 教研组', isFree: 1, priceCoin: 0, sortOrder: 0, status: 'PUBLISHED'
})

const chaptersVisible = ref(false)
const currentCourse = ref<any>(null)
const chapters = ref<any[]>([])
const chapterVisible = ref(false)
const chapterEditingId = ref<number | null>(null)
const chapterForm = reactive<any>({ chapterNo: null, title: '', content: '', isFree: 1, sortOrder: 0 })

async function loadData() {
  loading.value = true
  try {
    const data = unwrap(await learningApi.courses({ keyword: filters.keyword || undefined, status: filters.status || undefined }))
    list.value = Array.isArray(data) ? data : (data.list || [])
  } catch (e: any) {
    ElMessage.error(e.message || '加载专栏失败')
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
    title: '', subtitle: '', summary: '', cover: '', category: '面试', level: 'BEGINNER',
    author: 'AlgoVize 教研组', isFree: 1, priceCoin: 0, sortOrder: 0, status: 'PUBLISHED'
  })
  dialogVisible.value = true
}

function openEdit(row: any) {
  editingId.value = row.id
  Object.assign(form, {
    title: row.title || '', subtitle: row.subtitle || '', summary: row.summary || '',
    cover: row.cover || '', category: row.category || '', level: row.level || 'BEGINNER',
    author: row.author || '', isFree: Number(row.isFree) === 1 ? 1 : 0,
    priceCoin: Number(row.priceCoin || 0), sortOrder: Number(row.sortOrder || 0),
    status: row.status || 'PUBLISHED'
  })
  dialogVisible.value = true
}

async function saveCourse() {
  if (!form.title || !form.title.trim()) {
    ElMessage.warning('请填写专栏名称')
    return
  }
  saving.value = true
  try {
    if (editingId.value) await learningApi.updateCourse(editingId.value, { ...form })
    else await learningApi.createCourse({ ...form })
    ElMessage.success('已保存')
    dialogVisible.value = false
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function removeCourse(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除专栏《${row.title}》吗？其章节与订阅记录也会一并删除。`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    unwrap(await learningApi.deleteCourse(row.id))
    ElMessage.success('已删除')
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '删除失败')
  }
}

async function openChapters(row: any) {
  currentCourse.value = row
  chaptersVisible.value = true
  await loadChapters()
}

async function loadChapters() {
  if (!currentCourse.value) return
  try {
    const data = unwrap(await learningApi.chapters(currentCourse.value.id))
    chapters.value = Array.isArray(data) ? data : (data.list || [])
  } catch (e: any) {
    ElMessage.error(e.message || '加载章节失败')
  }
}

function openChapterCreate() {
  chapterEditingId.value = null
  Object.assign(chapterForm, {
    chapterNo: chapters.value.length + 1,
    title: '', content: '', isFree: currentCourse.value && Number(currentCourse.value.isFree) === 1 ? 1 : 0,
    sortOrder: chapters.value.length + 1
  })
  chapterVisible.value = true
}

async function openChapterEdit(row: any) {
  chapterEditingId.value = row.id
  Object.assign(chapterForm, { chapterNo: row.chapterNo, title: row.title, content: '', isFree: Number(row.isFree), sortOrder: row.sortOrder })
  chapterVisible.value = true
  // 列表接口不返回正文，编辑时按需加载详情
  try {
    const detail = unwrap(await learningApi.chapterDetail(currentCourse.value.id, row.id))
    if (detail && detail.content != null) chapterForm.content = detail.content
  } catch {
    // 详情加载失败时保留空正文，保存会覆盖为输入内容，需谨慎
    ElMessage.warning('章节正文加载失败，保存前请确认正文内容')
  }
}

async function saveChapter() {
  if (!chapterForm.title || !chapterForm.title.trim()) {
    ElMessage.warning('请填写章节标题')
    return
  }
  if (!currentCourse.value) return
  saving.value = true
  try {
    if (chapterEditingId.value) {
      await learningApi.updateChapter(currentCourse.value.id, chapterEditingId.value, { ...chapterForm })
    } else {
      await learningApi.createChapter(currentCourse.value.id, { ...chapterForm })
    }
    ElMessage.success('章节已保存')
    chapterVisible.value = false
    await loadChapters()
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '章节保存失败')
  } finally {
    saving.value = false
  }
}

async function removeChapter(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除章节《${row.title}》吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    unwrap(await learningApi.deleteChapter(currentCourse.value.id, row.id))
    ElMessage.success('已删除')
    await loadChapters()
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '删除失败')
  }
}

function levelText(level: string) {
  return level === 'ADVANCED' ? '高阶' : (level === 'INTERMEDIATE' ? '进阶' : '入门')
}

function statusText(status: string) {
  return status === 'PUBLISHED' ? '已发布' : '草稿'
}

onMounted(loadData)
</script>

<template>
  <div class="learning-course-page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div>
            <strong>专栏课程管理</strong>
            <span>前台「学习中心 → LeetBook 专栏」，免费章节可直接阅读，付费专栏订阅后解锁全部章节。</span>
          </div>
          <div>
            <el-button @click="loadData">刷新</el-button>
            <el-button type="primary" @click="openCreate">新增专栏</el-button>
          </div>
        </div>
      </template>

      <el-form inline>
        <el-form-item label="关键词">
          <el-input v-model="filters.keyword" placeholder="专栏标题" clearable style="width: 220px" @keyup.enter="loadData" />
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
        <el-table-column label="专栏" min-width="240">
          <template #default="{ row }">
            <div>{{ row.title }}</div>
            <div class="muted">{{ row.subtitle || row.summary }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column label="难度" width="90">
          <template #default="{ row }">{{ levelText(row.level) }}</template>
        </el-table-column>
        <el-table-column label="价格" width="120">
          <template #default="{ row }">
            <el-tag v-if="Number(row.isFree) === 1" type="success" size="small">免费</el-tag>
            <span v-else>{{ row.priceCoin }}<el-icon class="coin-unit"><Coin /></el-icon></span>
          </template>
        </el-table-column>
        <el-table-column prop="chapterCount" label="章节" width="80" />
        <el-table-column prop="subscriberCount" label="订阅" width="80" />
        <el-table-column prop="sortOrder" label="排序" width="80" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PUBLISHED' ? 'success' : 'info'" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openChapters(row)">章节配置</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="removeCourse(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑专栏' : '新增专栏'" width="720px">
      <el-form label-width="96px">
        <el-form-item label="专栏名称" required>
          <el-input v-model="form.title" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="副标题">
          <el-input v-model="form.subtitle" maxlength="200" />
        </el-form-item>
        <el-form-item label="专栏简介">
          <el-input v-model="form.summary" type="textarea" :rows="3" maxlength="1000" show-word-limit />
        </el-form-item>
        <el-form-item label="封面地址">
          <el-input v-model="form.cover" placeholder="可留空，使用默认渐变封面" />
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="form.category" placeholder="如：面试 / 算法专题" style="width: 220px" />
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="form.level" style="width: 160px">
            <el-option label="入门" value="BEGINNER" />
            <el-option label="进阶" value="INTERMEDIATE" />
            <el-option label="高阶" value="ADVANCED" />
          </el-select>
        </el-form-item>
        <el-form-item label="作者">
          <el-input v-model="form.author" style="width: 260px" />
        </el-form-item>
        <el-form-item label="是否免费">
          <el-switch v-model="form.isFree" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item v-if="Number(form.isFree) !== 1" label="订阅金币">
          <el-input-number v-model="form.priceCoin" :min="0" :max="100000" />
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
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCourse">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="chaptersVisible" :title="`章节配置 - ${currentCourse?.title || ''}`" width="900px">
      <div style="margin-bottom: 12px;">
        <el-button type="primary" size="small" @click="openChapterCreate">新增章节</el-button>
        <span class="muted" style="margin-left: 12px;">章节正文支持 Markdown，前台按 Markdown 渲染</span>
      </div>
      <el-table :data="chapters" border>
        <el-table-column prop="chapterNo" label="章号" width="80" />
        <el-table-column prop="title" label="标题" min-width="220" />
        <el-table-column label="试读" width="90">
          <template #default="{ row }">
            <el-tag :type="Number(row.isFree) === 1 ? 'success' : 'info'" size="small">
              {{ Number(row.isFree) === 1 ? '可试读' : '需订阅' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="sortOrder" label="排序" width="80" />
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button link type="primary" @click="openChapterEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="removeChapter(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="chapterVisible" :title="chapterEditingId ? '编辑章节' : '新增章节'" width="820px">
      <el-form label-width="90px">
        <el-form-item label="章号">
          <el-input-number v-model="chapterForm.chapterNo" :min="1" :max="999" />
        </el-form-item>
        <el-form-item label="标题" required>
          <el-input v-model="chapterForm.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="试读">
          <el-switch v-model="chapterForm.isFree" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="chapterForm.sortOrder" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="正文">
          <el-input v-model="chapterForm.content" type="textarea" :rows="14" placeholder="支持 Markdown 语法" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="chapterVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveChapter">保存章节</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.card-header { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.card-header span { display: block; margin-top: 4px; font-size: 12px; color: #909399; }
.muted { color: #909399; font-size: 12px; }
</style>
