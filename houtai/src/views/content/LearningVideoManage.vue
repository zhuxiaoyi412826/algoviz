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
  title: '', description: '', cover: '', videoUrl: '../avi/1.mp4',
  durationMinutes: 10, category: '入门导览', level: 'BEGINNER', sortOrder: 0, status: 'PUBLISHED'
})

async function loadData() {
  loading.value = true
  try {
    const data = unwrap(await learningApi.videos({ keyword: filters.keyword || undefined, status: filters.status || undefined }))
    list.value = Array.isArray(data) ? data : (data.list || [])
  } catch (e: any) {
    ElMessage.error(e.message || '加载视频课程失败')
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
    title: '', description: '', cover: '', videoUrl: '../avi/1.mp4',
    durationMinutes: 10, category: '入门导览', level: 'BEGINNER', sortOrder: 0, status: 'PUBLISHED'
  })
  dialogVisible.value = true
}

function openEdit(row: any) {
  editingId.value = row.id
  Object.assign(form, {
    title: row.title || '', description: row.description || '', cover: row.cover || '',
    videoUrl: row.videoUrl || '', durationMinutes: Number(row.durationMinutes || 0),
    category: row.category || '', level: row.level || 'BEGINNER',
    sortOrder: Number(row.sortOrder || 0), status: row.status || 'PUBLISHED'
  })
  dialogVisible.value = true
}

async function saveVideo() {
  if (!form.title || !form.title.trim()) {
    ElMessage.warning('请填写视频标题')
    return
  }
  if (!form.videoUrl || !form.videoUrl.trim()) {
    ElMessage.warning('请填写视频地址')
    return
  }
  saving.value = true
  try {
    if (editingId.value) await learningApi.updateVideo(editingId.value, { ...form })
    else await learningApi.createVideo({ ...form })
    ElMessage.success('已保存')
    dialogVisible.value = false
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function removeVideo(row: any) {
  try {
    await ElMessageBox.confirm(`确定删除视频《${row.title}》吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    unwrap(await learningApi.deleteVideo(row.id))
    ElMessage.success('已删除')
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '删除失败')
  }
}

function levelText(level: string) {
  return level === 'ADVANCED' ? '高阶' : (level === 'INTERMEDIATE' ? '进阶' : '入门')
}

onMounted(loadData)
</script>

<template>
  <div class="learning-video-page">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <div>
            <strong>视频课程管理</strong>
            <span>前台「学习中心 → 视频课程」，视频地址支持相对路径或完整 URL。</span>
          </div>
          <div>
            <el-button @click="loadData">刷新</el-button>
            <el-button type="primary" @click="openCreate">新增视频</el-button>
          </div>
        </div>
      </template>

      <el-form inline>
        <el-form-item label="关键词">
          <el-input v-model="filters.keyword" placeholder="视频标题" clearable style="width: 220px" @keyup.enter="loadData" />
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
        <el-table-column prop="title" label="视频标题" min-width="220" />
        <el-table-column prop="category" label="分类" width="120" />
        <el-table-column label="难度" width="90">
          <template #default="{ row }">{{ levelText(row.level) }}</template>
        </el-table-column>
        <el-table-column prop="durationMinutes" label="时长(分钟)" width="110" />
        <el-table-column prop="viewCount" label="播放量" width="90" />
        <el-table-column prop="sortOrder" label="排序" width="80" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PUBLISHED' ? 'success' : 'info'" size="small">
              {{ row.status === 'PUBLISHED' ? '已发布' : '草稿' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="removeVideo(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑视频课程' : '新增视频课程'" width="680px">
      <el-form label-width="100px">
        <el-form-item label="视频标题" required>
          <el-input v-model="form.title" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="视频简介">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="1000" show-word-limit />
        </el-form-item>
        <el-form-item label="视频地址" required>
          <el-input v-model="form.videoUrl" placeholder="如 ../avi/1.mp4 或 https://..." />
        </el-form-item>
        <el-form-item label="封面地址">
          <el-input v-model="form.cover" placeholder="可留空" />
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="form.category" style="width: 220px" placeholder="如：入门导览 / 算法专题" />
        </el-form-item>
        <el-form-item label="难度">
          <el-select v-model="form.level" style="width: 160px">
            <el-option label="入门" value="BEGINNER" />
            <el-option label="进阶" value="INTERMEDIATE" />
            <el-option label="高阶" value="ADVANCED" />
          </el-select>
        </el-form-item>
        <el-form-item label="时长(分钟)">
          <el-input-number v-model="form.durationMinutes" :min="0" :max="9999" />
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
        <el-button type="primary" :loading="saving" @click="saveVideo">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.card-header { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.card-header span { display: block; margin-top: 4px; font-size: 12px; color: #909399; }
</style>
