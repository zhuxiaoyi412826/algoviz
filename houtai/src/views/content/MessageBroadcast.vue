<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '@/api/request'

const sending = ref(false)
const lastCount = ref<number | null>(null)
const form = reactive({
  title: '',
  content: '',
  link: ''
})

async function send() {
  if (!form.title.trim()) {
    ElMessage.warning('请填写公告标题')
    return
  }
  if (!form.content.trim()) {
    ElMessage.warning('请填写公告内容')
    return
  }
  try {
    await ElMessageBox.confirm('公告将写入所有正常状态用户的站内消息中心，确认发送？', '群发确认', {
      type: 'warning'
    })
  } catch {
    return
  }
  sending.value = true
  try {
    const res: any = await request.post('/admin/messages/broadcast', {
      title: form.title.trim(),
      content: form.content.trim(),
      link: form.link.trim()
    })
    if (res?.code && res.code !== 200) throw new Error(res.message || '发送失败')
    lastCount.value = Number(res?.data?.count ?? 0)
    ElMessage.success(`公告已发送，覆盖 ${lastCount.value} 名用户`)
    form.title = ''
    form.content = ''
    form.link = ''
  } catch (e: any) {
    ElMessage.error(e.message || '发送失败')
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <div class="message-broadcast">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>站内公告群发</span>
          <span class="hint">公告会出现在前台「个人中心 → 消息中心」，可附带跳转链接</span>
        </div>
      </template>
      <el-form label-width="90px" style="max-width: 760px">
        <el-form-item label="公告标题" required>
          <el-input v-model="form.title" maxlength="200" show-word-limit placeholder="例如：平台维护通知 / 新题单上线" />
        </el-form-item>
        <el-form-item label="公告内容" required>
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="7"
            maxlength="5000"
            show-word-limit
            placeholder="支持换行，前台按纯文本展示"
          />
        </el-form-item>
        <el-form-item label="跳转链接">
          <el-input v-model="form.link" maxlength="500" placeholder="选填，例如 /pages/oj-list.html" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="sending" @click="send">发送公告</el-button>
          <span v-if="lastCount !== null" class="sent-tip">上一次发送覆盖 {{ lastCount }} 名用户</span>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.message-broadcast {
  padding: 4px;
}
.card-header {
  display: flex;
  align-items: baseline;
  gap: 12px;
}
.hint {
  font-size: 12px;
  color: #909399;
}
.sent-tip {
  margin-left: 12px;
  font-size: 12px;
  color: #67c23a;
}
</style>
