<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/api/request'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const reports = ref<any[]>([])
const total = ref(0)
const query = reactive({ status: 'PENDING', keyword: '', page: 1, size: 10 })
const current = ref<any>(null)
const handleForm = reactive({ status: 'RESOLVED', adminReply: '' })

const typeNames: Record<string, string> = { DESCRIPTION: '题面错误', TESTCASE: '测试数据', SOLUTION: '题解问题', OTHER: '其他纠错' }

function unwrap(res: any) {
  if (res?.success === false) throw new Error(res.message || '请求失败')
  return res?.data ?? res
}

async function loadData() {
  loading.value = true
  try {
    const res: any = await request.get('/admin/problem-reports', { params: {
      status: query.status || undefined,
      keyword: query.keyword || undefined,
      page: query.page,
      size: query.size,
      pageSize: query.size
    } })
    const data = unwrap(res)
    reports.value = Array.isArray(data) ? data : (data.list || data.records || [])
    total.value = Number(data.total || reports.value.length)
  } catch (e: any) {
    ElMessage.error(e.message || '加载举报失败')
  } finally {
    loading.value = false
  }
}

function search() { query.page = 1; loadData() }
function reset() { query.status = ''; query.keyword = ''; query.page = 1; loadData() }
function openHandle(row: any) {
  current.value = row
  handleForm.status = row.status === 'REJECTED' ? 'REJECTED' : 'RESOLVED'
  handleForm.adminReply = row.adminReply || ''
  dialogVisible.value = true
}

async function submitHandle() {
  if (!current.value) return
  saving.value = true
  try {
    const res: any = await request.put(`/admin/problem-reports/${current.value.id}`, {
      status: handleForm.status,
      adminReply: handleForm.adminReply
    })
    unwrap(res)
    ElMessage.success('处理结果已保存')
    dialogVisible.value = false
    await loadData()
  } catch (e: any) {
    ElMessage.error(e.message || '处理失败')
  } finally {
    saving.value = false
  }
}

onMounted(loadData)
</script>

<template>
  <div class="report-page">
    <el-card shadow="never">
      <template #header><strong>题目举报纠错</strong></template>
      <el-form inline>
        <el-form-item label="处理状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 150px">
            <el-option label="待处理" value="PENDING" /><el-option label="已解决" value="RESOLVED" /><el-option label="已驳回" value="REJECTED" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词"><el-input v-model="query.keyword" clearable placeholder="题号、标题或举报内容" @keyup.enter="search" /></el-form-item>
        <el-form-item><el-button type="primary" @click="search">查询</el-button><el-button @click="reset">重置</el-button></el-form-item>
      </el-form>
      <el-table v-loading="loading" :data="reports" stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="题目" min-width="180">
          <template #default="{ row }">#{{ row.problemNo || row.problemId }} {{ row.problemTitle || row.title || '' }}</template>
        </el-table-column>
        <el-table-column label="类型" width="110"><template #default="{ row }">{{ typeNames[row.type] || row.type }}</template></el-table-column>
        <el-table-column prop="description" label="用户说明" min-width="260" show-overflow-tooltip />
        <el-table-column label="用户" width="120"><template #default="{ row }">{{ row.username || row.userId }}</template></el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><el-tag :type="row.status === 'PENDING' ? 'warning' : row.status === 'RESOLVED' ? 'success' : 'info'">{{ row.status === 'PENDING' ? '待处理' : row.status === 'RESOLVED' ? '已解决' : '已驳回' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="createdAt" label="提交时间" width="175" />
        <el-table-column label="操作" width="100" fixed="right"><template #default="{ row }"><el-button link type="primary" @click="openHandle(row)">{{ row.status === 'PENDING' ? '处理' : '查看' }}</el-button></template></el-table-column>
        <template #empty><el-empty description="暂无举报记录" /></template>
      </el-table>
      <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" class="pager" background layout="total, sizes, prev, pager, next" :total="total" :page-sizes="[10, 20, 50]" @current-change="loadData" @size-change="search" />
    </el-card>

    <el-dialog v-model="dialogVisible" title="处理举报" width="620px">
      <template v-if="current">
        <el-descriptions :column="2" border class="report-detail">
          <el-descriptions-item label="题目">#{{ current.problemNo || current.problemId }} {{ current.problemTitle || '' }}</el-descriptions-item>
          <el-descriptions-item label="类型">{{ typeNames[current.type] || current.type }}</el-descriptions-item>
          <el-descriptions-item label="用户说明" :span="2"><div class="description">{{ current.description }}</div></el-descriptions-item>
        </el-descriptions>
        <el-form label-width="90px">
          <el-form-item label="处理结果"><el-radio-group v-model="handleForm.status"><el-radio value="RESOLVED">已解决</el-radio><el-radio value="REJECTED">驳回</el-radio></el-radio-group></el-form-item>
          <el-form-item label="回复用户"><el-input v-model="handleForm.adminReply" type="textarea" :rows="5" maxlength="2000" show-word-limit placeholder="说明核实情况、修复内容或驳回原因" /></el-form-item>
        </el-form>
      </template>
      <template #footer><el-button @click="dialogVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="submitHandle">保存处理结果</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.report-page { padding: 20px; }
.pager { margin-top: 16px; justify-content: flex-end; }
.report-detail { margin-bottom: 20px; }
.description { white-space: pre-wrap; word-break: break-word; }
</style>
