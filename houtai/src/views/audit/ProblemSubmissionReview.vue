<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ElButton, ElTag, ElTable, ElTableColumn, ElPagination,
  ElInput, ElSelect, ElOption, ElRadioGroup, ElRadioButton, ElDialog, ElEmpty
} from 'element-plus'
import { Refresh, Check, Close, View } from '@element-plus/icons-vue'
import request from '@/api/request'

type SubmissionType = 'OJ' | 'INTERVIEW'

const activeTab = ref<SubmissionType>('OJ')
const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const query = reactive({ status: 'PENDING', keyword: '', page: 1, pageSize: 20 })

const detailVisible = ref(false)
const detailData = ref<any>({})
const actionLoadingId = ref<number | null>(null)

const loadList = async () => {
  loading.value = true
  try {
    const r: any = await request.get('/admin/problem-submissions', {
      params: { type: activeTab.value, status: query.status, keyword: query.keyword, page: query.page, pageSize: query.pageSize }
    })
    list.value = r?.list || []
    total.value = Number(r?.total ?? 0)
  } catch (e: any) {
    list.value = []
    total.value = 0
    ElMessage.error('加载题目投稿失败：' + (e?.message || '网络错误'))
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.page = 1
  loadList()
}

const handleTypeChange = () => {
  query.page = 1
  loadList()
}

const handlePageChange = (page: number) => {
  query.page = page
  loadList()
}

const statusTag = (status: string) => {
  if (status === 'PASSED') return 'success'
  if (status === 'REJECTED') return 'danger'
  return 'warning'
}

const statusLabel = (status: string) => {
  if (status === 'PASSED') return '已通过'
  if (status === 'REJECTED') return '已驳回'
  return '待审核'
}

const difficultyLabel = (d: string) => {
  if (d === 'easy') return '简单'
  if (d === 'hard') return '困难'
  return '中等'
}

const formatTime = (value: string) => value ? String(value).replace('T', ' ').slice(0, 19) : '-'

const showDetail = (row: any) => {
  detailData.value = row
  detailVisible.value = true
}

const passItem = async (row: any) => {
  try {
    await ElMessageBox.confirm(
      `确认通过题目「${row.title}」？通过后将自动写入题库并生成下线草稿，同时给投稿用户发送站内信。`,
      '审核通过',
      { type: 'warning', confirmButtonText: '通过', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  actionLoadingId.value = row.id
  try {
    await request.put(`/admin/problem-submissions/${row.id}/pass`)
    ElMessage.success('已通过审核，题目已加入题库草稿')
    loadList()
  } catch (e: any) {
    ElMessage.error('操作失败：' + (e?.message || '网络错误'))
  } finally {
    actionLoadingId.value = null
  }
}

const rejectItem = async (row: any) => {
  let comment = ''
  try {
    const result: any = await ElMessageBox.prompt(
      '请填写驳回原因，用户会在站内信中看到该说明。',
      `驳回题目「${row.title}」`,
      {
        type: 'warning',
        confirmButtonText: '驳回',
        cancelButtonText: '取消',
        inputType: 'textarea',
        inputPlaceholder: '例如：题面描述不完整 / 与现有题目重复',
        inputValidator: (value: string) => (value && value.trim() ? true : '请填写驳回原因')
      }
    )
    comment = (result?.value || '').trim()
  } catch {
    return
  }
  actionLoadingId.value = row.id
  try {
    await request.put(`/admin/problem-submissions/${row.id}/reject`, { comment })
    ElMessage.success('已驳回并通知投稿用户')
    loadList()
  } catch (e: any) {
    ElMessage.error('操作失败：' + (e?.message || '网络错误'))
  } finally {
    actionLoadingId.value = null
  }
}

onMounted(loadList)
</script>

<template>
  <div class="page-container">
    <el-radio-group v-model="activeTab" style="margin-bottom: 14px;" @change="handleTypeChange">
      <el-radio-button label="OJ">OJ 题目审核</el-radio-button>
      <el-radio-button label="INTERVIEW">面试题目审核</el-radio-button>
    </el-radio-group>

    <div style="display: flex; gap: 10px; margin-bottom: 14px; flex-wrap: wrap;">
      <el-input v-model="query.keyword" placeholder="搜索标题/投稿人" clearable style="width: 220px"
                @clear="handleSearch" @keyup.enter="handleSearch" />
      <el-select v-model="query.status" placeholder="审核状态" clearable style="width: 140px" @change="handleSearch">
        <el-option label="全部" value="" />
        <el-option label="待审核" value="PENDING" />
        <el-option label="已通过" value="PASSED" />
        <el-option label="已驳回" value="REJECTED" />
      </el-select>
      <el-button :icon="Refresh" @click="loadList">刷新</el-button>
    </div>

    <el-table :data="list" v-loading="loading" border style="width: 100%">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="title" label="标题" min-width="220" show-overflow-tooltip />
      <el-table-column prop="username" label="投稿人" width="120" />
      <el-table-column label="难度" width="90">
        <template #default="{ row }">{{ difficultyLabel(row.difficulty) }}</template>
      </el-table-column>
      <el-table-column prop="tags" label="标签" min-width="150" show-overflow-tooltip />
      <el-table-column v-if="activeTab === 'INTERVIEW'" prop="category" label="分类" width="120" show-overflow-tooltip />
      <el-table-column label="审核状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="投稿时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="240" fixed="right">
        <template #default="{ row }">
          <el-button size="small" :icon="View" @click="showDetail(row)">查看</el-button>
          <template v-if="row.status === 'PENDING'">
            <el-button size="small" type="success" :icon="Check" :loading="actionLoadingId === row.id"
                       @click="passItem(row)">通过</el-button>
            <el-button size="small" type="danger" :icon="Close" :loading="actionLoadingId === row.id"
                       @click="rejectItem(row)">驳回</el-button>
          </template>
          <span v-else style="color: #909399; font-size: 12px;">已处理</span>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无题目投稿" />
      </template>
    </el-table>

    <div style="margin-top: 14px; display: flex; justify-content: center;">
      <el-pagination background layout="total, prev, pager, next" :total="total"
                     v-model:current-page="query.page" @current-change="handlePageChange" />
    </div>

    <el-dialog v-model="detailVisible" title="投稿详情" width="760px" destroy-on-close>
      <div class="detail-wrap">
        <div class="detail-row"><span class="label">类型：</span>{{ detailData.type === 'OJ' ? 'OJ 题目' : '面试题目' }}</div>
        <div class="detail-row"><span class="label">标题：</span>{{ detailData.title }}</div>
        <div class="detail-row"><span class="label">投稿人：</span>{{ detailData.username }}</div>
        <div class="detail-row"><span class="label">难度：</span>{{ difficultyLabel(detailData.difficulty) }}</div>
        <div class="detail-row" v-if="detailData.tags"><span class="label">标签：</span>{{ detailData.tags }}</div>
        <div class="detail-row" v-if="detailData.category"><span class="label">分类：</span>{{ detailData.category }}</div>
        <div class="detail-row"><span class="label">审核状态：</span>
          <el-tag :type="statusTag(detailData.status)">{{ statusLabel(detailData.status) }}</el-tag>
        </div>
        <div class="detail-row" v-if="detailData.reviewComment"><span class="label">审核意见：</span>{{ detailData.reviewComment }}</div>

        <div class="detail-block">
          <div class="label">题目描述（Markdown）</div>
          <pre class="md-box">{{ detailData.description }}</pre>
        </div>
        <div class="detail-block" v-if="detailData.inputFormat">
          <div class="label">输入格式</div>
          <pre class="md-box">{{ detailData.inputFormat }}</pre>
        </div>
        <div class="detail-block" v-if="detailData.outputFormat">
          <div class="label">输出格式</div>
          <pre class="md-box">{{ detailData.outputFormat }}</pre>
        </div>
        <div class="detail-block" v-if="detailData.codeTemplate">
          <div class="label">代码模板</div>
          <pre class="md-box">{{ detailData.codeTemplate }}</pre>
        </div>
        <div class="detail-block" v-if="detailData.solution">
          <div class="label">参考答案</div>
          <pre class="md-box">{{ detailData.solution }}</pre>
        </div>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <template v-if="detailData.status === 'PENDING'">
          <el-button type="success" :loading="actionLoadingId === detailData.id" @click="passItem(detailData); detailVisible = false">通过</el-button>
          <el-button type="danger" :loading="actionLoadingId === detailData.id" @click="rejectItem(detailData); detailVisible = false">驳回</el-button>
        </template>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.detail-wrap { max-height: 60vh; overflow-y: auto; }
.detail-row { margin-bottom: 8px; font-size: 14px; color: var(--el-text-color-primary); }
.detail-row .label { color: var(--el-text-color-secondary); }
.detail-block { margin-top: 14px; }
.detail-block .label { margin-bottom: 6px; font-weight: 600; color: var(--el-text-color-regular); }
.md-box {
  margin: 0;
  padding: 12px;
  background: var(--el-fill-color-light);
  border-radius: 6px;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: inherit;
  font-size: 13px;
  line-height: 1.7;
  color: var(--el-text-color-primary);
}
</style>
