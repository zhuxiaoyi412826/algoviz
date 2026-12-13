<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount } from 'vue'
import {
  ElTable,
  ElTableColumn,
  ElButton,
  ElTag,
  ElAlert,
  ElRadioGroup,
  ElRadio,
  ElInput,
  ElMessage,
  ElMessageBox
} from 'element-plus'
import { Upload, Download, Refresh, Delete } from '@element-plus/icons-vue'
import { backupApi } from '@/api/extension'

interface BackupRecord {
  id: string
  name: string
  size: number
  mode: 'schema' | 'full'
  status: 'processing' | 'completed' | 'failed'
  createTime: string
}

const tableData = ref<BackupRecord[]>([])
const loading = ref(false)
const creating = ref(false)
const backupMode = ref<'schema' | 'full'>('full')
const backupDir = ref('')
const resolvedDir = ref('')
const savingDir = ref(false)
let pollTimer: number | undefined

onMounted(async () => {
  await Promise.all([loadData(), loadDir()])
  if (tableData.value.some((row) => row.status === 'processing')) {
    startPolling()
  }
})

const loadData = async () => {
  loading.value = true
  try {
    const data: any = await backupApi.getList()
    tableData.value = Array.isArray(data) ? data : []
  } catch {
    tableData.value = []
  } finally {
    loading.value = false
  }
}

const loadDir = async () => {
  try {
    const info: any = await backupApi.getDir()
    backupDir.value = info?.dir || ''
    resolvedDir.value = info?.resolvedDir || ''
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

const handleSaveDir = async () => {
  savingDir.value = true
  try {
    const info: any = await backupApi.updateDir(backupDir.value)
    backupDir.value = info?.dir || ''
    resolvedDir.value = info?.resolvedDir || ''
    ElMessage.success('备份目录已保存')
    await loadData()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    savingDir.value = false
  }
}

const startPolling = () => {
  stopPolling()
  pollTimer = window.setInterval(async () => {
    await loadData()
    if (!tableData.value.some((row) => row.status === 'processing')) {
      stopPolling()
    }
  }, 2500)
}

const stopPolling = () => {
  if (pollTimer !== undefined) {
    window.clearInterval(pollTimer)
    pollTimer = undefined
  }
}

onBeforeUnmount(stopPolling)

const handleCreate = async () => {
  const modeLabel = backupMode.value === 'full' ? '全部数据（表结构 + 数据）' : '仅表结构'
  try {
    await ElMessageBox.confirm(`确定创建「${modeLabel}」备份吗？`, '创建备份', { type: 'info' })
  } catch {
    return
  }
  creating.value = true
  try {
    await backupApi.create(backupMode.value)
    ElMessage.success('备份任务已启动，正在后台生成备份文件')
    await loadData()
    startPolling()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    creating.value = false
  }
}

const handleDownload = async (row: BackupRecord) => {
  try {
    const blob: any = await backupApi.download(row.name)
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = row.name
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(url)
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

const handleDelete = async (row: BackupRecord) => {
  if (row.status === 'processing') {
    ElMessage.warning('备份正在进行中，暂时无法删除')
    return
  }
  try {
    await ElMessageBox.confirm(`确定删除备份文件 ${row.name} 吗？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await backupApi.delete(row.name)
    ElMessage.success('删除成功')
    await loadData()
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

const formatSize = (bytes: number) => {
  if (!bytes) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let value = bytes
  let index = 0
  while (value >= 1024 && index < units.length - 1) {
    value /= 1024
    index++
  }
  return `${value.toFixed(index === 0 ? 0 : 1)} ${units[index]}`
}

const modeText = (mode: string) => (mode === 'full' ? '全部数据' : '仅表结构')

const statusText = (status: string) =>
  status === 'completed' ? '已完成' : status === 'processing' ? '进行中' : '失败'

const statusTagType = (status: string) =>
  status === 'completed' ? 'success' : status === 'processing' ? 'warning' : 'danger'
</script>

<template>
  <div class="page-container">
    <div class="page-header">
      <h2>数据备份</h2>
      <el-button :icon="Refresh" :loading="loading" @click="loadData">刷新</el-button>
    </div>

    <div class="card-container">
      <el-alert type="info" :closable="false" show-icon style="margin-bottom: 16px">
        <template #title>备份内容说明</template>
        <div style="line-height: 1.8">
          <div><b>仅表结构</b>：只导出数据库中所有数据表的建表语句，不包含表内数据。</div>
          <div><b>全部数据</b>：导出建表语句 + 每张表的全部数据，可用于完整恢复。</div>
          <div>备份文件保存在服务器，生成完成后可点击「下载」保存到本地（.sql 文件）。</div>
        </div>
      </el-alert>

      <div class="backup-dir-row">
        <span class="label">服务器备份目录：</span>
        <el-input
          v-model="backupDir"
          placeholder="留空使用默认目录 data/backup，例如 D:\backup\algoviz"
          clearable
          style="max-width: 520px"
        />
        <el-button type="primary" plain :loading="savingDir" @click="handleSaveDir">保存目录</el-button>
      </div>
      <div class="dir-hint">
        <span>当前实际目录：<span class="mono">{{ resolvedDir || '-' }}</span></span>
        <span class="tip">修改后仅影响之后创建的备份，已有备份文件仍保留在原目录。</span>
      </div>

      <div class="backup-actions">
        <span class="label">备份模式：</span>
        <el-radio-group v-model="backupMode" :disabled="creating">
          <el-radio value="schema">仅备份数据表结构</el-radio>
          <el-radio value="full">备份全部数据（结构 + 数据）</el-radio>
        </el-radio-group>
        <el-button type="primary" :icon="Upload" :loading="creating" @click="handleCreate">
          创建备份
        </el-button>
      </div>

      <el-table :data="tableData" v-loading="loading" stripe style="margin-top: 16px">
        <el-table-column prop="name" label="文件名" min-width="280" />
        <el-table-column label="大小" width="110">
          <template #default="{ row }">{{ formatSize(row.size) }}</template>
        </el-table-column>
        <el-table-column label="类型" width="110">
          <template #default="{ row }">{{ modeText(row.mode) }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="180" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180">
          <template #default="{ row }">
            <el-button
              :icon="Download"
              link
              :disabled="row.status !== 'completed'"
              @click="handleDownload(row)"
            >下载</el-button>
            <el-button
              type="danger"
              :icon="Delete"
              link
              :disabled="row.status === 'processing'"
              @click="handleDelete(row)"
            >删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<style scoped>
.backup-dir-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.dir-hint {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin: 8px 0 16px;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.dir-hint .mono {
  font-family: Consolas, Monaco, monospace;
  color: var(--el-text-color-regular);
}

.dir-hint .tip {
  color: var(--el-text-color-placeholder);
}

.backup-actions {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

.backup-actions .label,
.backup-dir-row .label {
  font-weight: 600;
  color: var(--el-text-color-regular);
}
</style>
