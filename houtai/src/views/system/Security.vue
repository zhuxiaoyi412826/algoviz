<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import {
  ElForm, ElFormItem, ElInput, ElSwitch, ElSelect, ElOption,
  ElButton, ElMessage, ElMessageBox, ElDivider, ElInputNumber,
  ElTable, ElTableColumn, ElTag, ElDialog, ElAlert, ElTooltip
} from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { Check, Plus, Refresh } from '@element-plus/icons-vue'
import { aiServiceConfigApi } from '@/api/system'
import type {
  AIServiceConfig,
  AIServiceConfigPayload,
  AIServiceConfigTestPayload,
  AIServiceProvider
} from '@/types'

const loading = ref(false)

const rateLimitForm = reactive({
  enableRateLimit: true,
  defaultLimit: 100,
  windowMs: 60,
  banDuration: 30
})

const captchaForm = reactive({
  enableCaptcha: true,
  captchaType: 'slider',
  captchaExpiry: 300,
  maxAttempts: 5
})

const wechatForm = reactive({
  enableWechatLogin: true,
  appId: 'wx*************',
  appSecret: '****************************',
  callbackUrl: 'https://algo.example.com/auth/wechat/callback'
})

const sslForm = reactive({
  enableSSL: true,
  sslCert: '',
  sslKey: '',
  autoRenew: true
})

const securityForm = reactive({
  tokenExpiry: 24,
  refreshTokenExpiry: 168,
  sessionLimit: 3
})

const handleSave = async () => {
  loading.value = true
  try {
    await new Promise(resolve => setTimeout(resolve, 500))
    ElMessage.success('保存成功')
  } finally {
    loading.value = false
  }
}

const handleTestConnection = () => {
  ElMessage.success('微信接口连接测试成功')
}

// ==================== AI 服务配置 ====================
interface AIServiceConfigForm extends AIServiceConfigPayload {
  apiKey: string
}

interface AIProviderPreset {
  value: AIServiceProvider
  label: string
  apiUrl: string
  models: string[]
}

type AIRowOperation = {
  id: string
  type: 'activate' | 'delete'
}

const aiProviderPresets: AIProviderPreset[] = [
  {
    value: 'deepseek',
    label: 'DeepSeek',
    apiUrl: 'https://api.deepseek.com',
    models: ['deepseek-v4-flash', 'deepseek-v4-pro']
  },
  {
    value: 'qwen',
    label: '阿里千问',
    apiUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1',
    models: ['qwen-plus', 'qwen-turbo', 'qwen-max']
  },
  {
    value: 'openai',
    label: 'OpenAI 兼容',
    apiUrl: 'https://api.openai.com/v1',
    models: []
  }
]

const createAIForm = (): AIServiceConfigForm => ({
  name: '',
  provider: 'deepseek',
  apiUrl: 'https://api.deepseek.com',
  model: 'deepseek-v4-pro',
  maxTokens: 4096,
  temperature: 0.7,
  requestTimeout: 30000,
  apiKey: ''
})

const aiConfigs = ref<AIServiceConfig[]>([])
const aiListLoading = ref(false)
const aiDialogVisible = ref(false)
const aiSubmitting = ref(false)
const aiTesting = ref(false)
const aiEditingId = ref<string | null>(null)
const aiRowOperation = ref<AIRowOperation | null>(null)
const aiFormRef = ref<FormInstance>()
const aiForm = reactive<AIServiceConfigForm>(createAIForm())
const aiIsEditing = computed(() => aiEditingId.value !== null)
const aiModelOptions = computed(() =>
  aiProviderPresets.find(item => item.value === aiForm.provider)?.models || []
)

const getErrorMessage = (error: unknown, fallback: string) => {
  if (error && typeof error === 'object') {
    const requestError = error as {
      response?: { data?: { message?: string } }
      message?: string
    }
    return requestError.response?.data?.message || requestError.message || fallback
  }
  return fallback
}

const validateAIApiKey = (_rule: unknown, value: string, callback: (error?: Error) => void) => {
  if (!aiIsEditing.value && !value?.trim()) {
    callback(new Error('新增配置时必须输入 API Key'))
    return
  }
  callback()
}

const aiFormRules: FormRules = {
  name: [
    { required: true, whitespace: true, message: '请输入配置名称', trigger: 'blur' },
    { max: 100, message: '配置名称不能超过 100 个字符', trigger: 'blur' }
  ],
  provider: [{ required: true, message: '请选择服务商', trigger: 'change' }],
  apiUrl: [
    { required: true, whitespace: true, message: '请输入 API 地址', trigger: 'blur' },
    { pattern: /^https?:\/\/.+/, message: 'API 地址必须以 http:// 或 https:// 开头', trigger: 'blur' }
  ],
  apiKey: [{ validator: validateAIApiKey, trigger: 'blur' }],
  model: [{ required: true, whitespace: true, message: '请选择或输入模型名称', trigger: 'change' }],
  maxTokens: [
    { required: true, type: 'number', message: '请输入最大 Token 数', trigger: 'change' },
    { type: 'number', min: 100, max: 32768, message: '最大 Token 数范围为 100-32768', trigger: 'change' }
  ],
  temperature: [
    { required: true, type: 'number', message: '请输入 Temperature', trigger: 'change' },
    { type: 'number', min: 0, max: 2, message: 'Temperature 范围为 0-2', trigger: 'change' }
  ],
  requestTimeout: [
    { required: true, type: 'number', message: '请输入请求超时时间', trigger: 'change' },
    { type: 'number', min: 5000, max: 120000, message: '请求超时范围为 5000-120000 毫秒', trigger: 'change' }
  ]
}

const loadAIConfigs = async () => {
  aiListLoading.value = true
  try {
    const list = await aiServiceConfigApi.getList()
    aiConfigs.value = Array.isArray(list) ? list : []
  } catch (error: unknown) {
    ElMessage.error(getErrorMessage(error, 'AI 服务配置加载失败'))
  } finally {
    aiListLoading.value = false
  }
}

onMounted(loadAIConfigs)

const handleAIProviderChange = () => {
  const preset = aiProviderPresets.find(item => item.value === aiForm.provider)
  if (!preset) return
  aiForm.apiUrl = preset.apiUrl
  aiForm.model = preset.models[0] || ''
}

const handleAIAdd = () => {
  aiEditingId.value = null
  Object.assign(aiForm, createAIForm())
  aiDialogVisible.value = true
}

const handleAIEdit = (row: AIServiceConfig) => {
  aiEditingId.value = row.id
  Object.assign(aiForm, {
    name: row.name,
    provider: row.provider,
    apiUrl: row.apiUrl,
    model: row.model,
    maxTokens: row.maxTokens,
    temperature: row.temperature,
    requestTimeout: row.requestTimeout,
    apiKey: ''
  })
  aiDialogVisible.value = true
}

const validateAIForm = async () => {
  if (!aiFormRef.value) return false
  try {
    await aiFormRef.value.validate()
    return true
  } catch {
    return false
  }
}

const buildAIConfigPayload = (): AIServiceConfigPayload => {
  const payload: AIServiceConfigPayload = {
    name: aiForm.name.trim(),
    provider: aiForm.provider,
    apiUrl: aiForm.apiUrl.trim(),
    model: aiForm.model.trim(),
    maxTokens: aiForm.maxTokens,
    temperature: aiForm.temperature,
    requestTimeout: aiForm.requestTimeout
  }
  const apiKey = aiForm.apiKey.trim()
  if (apiKey || !aiIsEditing.value) {
    payload.apiKey = apiKey
  }
  return payload
}

const handleAISubmit = async () => {
  if (aiSubmitting.value || aiTesting.value || !(await validateAIForm())) return
  aiSubmitting.value = true
  const editingId = aiEditingId.value
  try {
    const payload = buildAIConfigPayload()
    if (editingId === null) {
      await aiServiceConfigApi.create(payload)
      ElMessage.success('AI 配置新增成功')
    } else {
      await aiServiceConfigApi.update(editingId, payload)
      ElMessage.success('AI 配置修改成功')
    }
    aiDialogVisible.value = false
    await loadAIConfigs()
  } catch (error: unknown) {
    ElMessage.error(getErrorMessage(error, 'AI 配置保存失败'))
  } finally {
    aiSubmitting.value = false
  }
}

const handleAITest = async () => {
  if (aiTesting.value || aiSubmitting.value || !(await validateAIForm())) return
  aiTesting.value = true
  try {
    const payload: AIServiceConfigTestPayload = buildAIConfigPayload()
    if (aiEditingId.value !== null) {
      payload.id = aiEditingId.value
    }
    await aiServiceConfigApi.test(payload)
    ElMessage.success('AI 服务连接测试成功')
  } catch (error: unknown) {
    ElMessage.error(getErrorMessage(error, 'AI 服务连接测试失败'))
  } finally {
    aiTesting.value = false
  }
}

const handleAIActivate = async (row: AIServiceConfig) => {
  if (row.active || aiRowOperation.value) return
  aiRowOperation.value = { id: row.id, type: 'activate' }
  try {
    await aiServiceConfigApi.activate(row.id)
    ElMessage.success(`已切换为「${row.name}」，配置立即生效`)
    await loadAIConfigs()
  } catch (error: unknown) {
    ElMessage.error(getErrorMessage(error, '切换 AI 配置失败'))
  } finally {
    aiRowOperation.value = null
  }
}

const handleAIDelete = async (row: AIServiceConfig) => {
  if (row.active) {
    ElMessage.warning('当前启用的配置不可删除，请先切换其他配置')
    return
  }
  if (aiRowOperation.value) return
  try {
    await ElMessageBox.confirm(`确定删除 AI 配置「${row.name}」吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }

  aiRowOperation.value = { id: row.id, type: 'delete' }
  try {
    await aiServiceConfigApi.delete(row.id)
    ElMessage.success('AI 配置删除成功')
    await loadAIConfigs()
  } catch (error: unknown) {
    ElMessage.error(getErrorMessage(error, '删除 AI 配置失败'))
  } finally {
    aiRowOperation.value = null
  }
}

const getAIProviderLabel = (provider: AIServiceProvider) =>
  aiProviderPresets.find(item => item.value === provider)?.label || provider
</script>

<template>
  <div class="page-container">
    <div class="page-header">
      <h2>安全设置</h2>
      <el-button type="primary" :icon="Check" :loading="loading" @click="handleSave">保存设置</el-button>
    </div>

    <div class="card-container ai-config-card">
      <div class="ai-config-header">
        <div>
          <h3>AI 服务配置</h3>
          <p>管理多套 AI 服务配置，切换当前配置后立即在后端生效。</p>
        </div>
        <div class="ai-config-actions">
          <el-button :icon="Refresh" :loading="aiListLoading" @click="loadAIConfigs">刷新</el-button>
          <el-button type="primary" :icon="Plus" @click="handleAIAdd">新增配置</el-button>
        </div>
      </div>
      <el-alert
        title="当前启用的配置不可删除；测试连接使用对话框中的最新内容，编辑时 Key 留空将复用已保存的 Key。"
        type="info"
        :closable="false"
        show-icon
        class="ai-config-alert"
      />
      <el-table
        :data="aiConfigs"
        v-loading="aiListLoading"
        row-key="id"
        stripe
        empty-text="暂无 AI 配置，请点击右上角新增"
      >
        <el-table-column prop="name" label="配置名称" min-width="150" show-overflow-tooltip />
        <el-table-column label="服务商" min-width="120">
          <template #default="{ row }">
            {{ getAIProviderLabel(row.provider) }}
          </template>
        </el-table-column>
        <el-table-column prop="model" label="模型" min-width="170" show-overflow-tooltip />
        <el-table-column label="API Key" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.hasApiKey">{{ row.maskedApiKey || '已保存' }}</span>
            <span v-else class="empty-key">未配置</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.active" type="success" size="small">当前启用</el-tag>
            <el-tag v-else type="info" size="small">未启用</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="270" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link :disabled="!!aiRowOperation" @click="handleAIEdit(row)">编辑</el-button>
            <el-button
              type="success"
              link
              :disabled="row.active || !!aiRowOperation"
              :loading="aiRowOperation?.type === 'activate' && aiRowOperation.id === row.id"
              @click="handleAIActivate(row)"
            >
              切换为当前
            </el-button>
            <el-tooltip
              :disabled="!row.active"
              content="当前启用的配置不可删除，请先切换其他配置"
              placement="top"
            >
              <span class="delete-button-wrapper">
                <el-button
                  type="danger"
                  link
                  :disabled="row.active || !!aiRowOperation"
                  :loading="aiRowOperation?.type === 'delete' && aiRowOperation.id === row.id"
                  @click="handleAIDelete(row)"
                >
                  删除
                </el-button>
              </span>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="card-container">
      <el-form label-width="160px" style="max-width: 800px">
        <el-divider content-position="left">访问频率限制</el-divider>
        <el-form-item label="开启频率限制">
          <el-switch v-model="rateLimitForm.enableRateLimit" />
          <span class="form-tip">防止恶意刷接口和暴力破解</span>
        </el-form-item>
        <el-form-item label="默认访问限制">
          <el-input-number v-model="rateLimitForm.defaultLimit" :min="10" :max="1000" />
          <span style="margin-left: 8px">次 /</span>
          <el-input-number v-model="rateLimitForm.windowMs" :min="1" :max="3600" style="margin-left: 8px; width: 120px" />
          <span style="margin-left: 8px">秒</span>
        </el-form-item>
        <el-form-item label="封禁时长">
          <el-input-number v-model="rateLimitForm.banDuration" :min="1" :max="1440" />
          <span style="margin-left: 8px">分钟</span>
        </el-form-item>

        <el-divider content-position="left">验证码设置</el-divider>
        <el-form-item label="开启验证码">
          <el-switch v-model="captchaForm.enableCaptcha" />
        </el-form-item>
        <el-form-item label="验证码类型">
          <el-select v-model="captchaForm.captchaType" style="width: 200px">
            <el-option label="滑动验证码" value="slider" />
            <el-option label="图形验证码" value="image" />
            <el-option label="极验验证" value="geetest" />
          </el-select>
        </el-form-item>
        <el-form-item label="验证码有效期">
          <el-input-number v-model="captchaForm.captchaExpiry" :min="60" :max="3600" />
          <span style="margin-left: 8px">秒</span>
        </el-form-item>
        <el-form-item label="最大尝试次数">
          <el-input-number v-model="captchaForm.maxAttempts" :min="3" :max="10" />
          <span style="margin-left: 8px">次</span>
          <span class="form-tip">超过后需等待验证码过期</span>
        </el-form-item>

        <el-divider content-position="left">微信登录配置</el-divider>
        <el-form-item label="开启微信登录">
          <el-switch v-model="wechatForm.enableWechatLogin" />
        </el-form-item>
        <el-form-item label="AppID">
          <el-input v-model="wechatForm.appId" />
        </el-form-item>
        <el-form-item label="AppSecret">
          <el-input v-model="wechatForm.appSecret" type="password" show-password />
        </el-form-item>
        <el-form-item label="回调地址">
          <el-input v-model="wechatForm.callbackUrl" />
        </el-form-item>
        <el-form-item>
          <el-button @click="handleTestConnection">测试连接</el-button>
        </el-form-item>

        <el-divider content-position="left">SSL证书配置</el-divider>
        <el-form-item label="启用HTTPS">
          <el-switch v-model="sslForm.enableSSL" />
        </el-form-item>
        <el-form-item label="SSL证书">
          <el-input v-model="sslForm.sslCert" type="textarea" :rows="4" placeholder="请粘贴证书内容" />
        </el-form-item>
        <el-form-item label="SSL私钥">
          <el-input v-model="sslForm.sslKey" type="textarea" :rows="4" placeholder="请粘贴私钥内容" />
        </el-form-item>
        <el-form-item label="自动续期">
          <el-switch v-model="sslForm.autoRenew" />
          <span class="form-tip">证书到期前30天自动续期</span>
        </el-form-item>

        <el-divider content-position="left">其他安全设置</el-divider>
        <el-form-item label="JWT密钥">
          <el-input type="password" show-password placeholder="用于生成Token的密钥" />
          <div class="form-tip">建议使用32位以上的随机字符串，定期更换</div>
        </el-form-item>
        <el-form-item label="Token有效期">
          <el-input-number v-model="securityForm.tokenExpiry" :min="1" :max="168" />
          <span style="margin-left: 8px">小时</span>
        </el-form-item>
        <el-form-item label="刷新Token有效期">
          <el-input-number v-model="securityForm.refreshTokenExpiry" :min="1" :max="720" />
          <span style="margin-left: 8px">小时</span>
        </el-form-item>
        <el-form-item label="登录会话限制">
          <el-input-number v-model="securityForm.sessionLimit" :min="1" :max="10" />
          <span style="margin-left: 8px">个</span>
          <span class="form-tip">同一账号最多同时在线会话数</span>
        </el-form-item>
      </el-form>
    </div>

    <el-dialog
      v-model="aiDialogVisible"
      :title="aiIsEditing ? '编辑 AI 配置' : '新增 AI 配置'"
      width="640px"
      :close-on-click-modal="false"
      @closed="aiFormRef?.clearValidate()"
    >
      <el-form
        ref="aiFormRef"
        :model="aiForm"
        :rules="aiFormRules"
        label-width="130px"
      >
        <el-form-item label="配置名称" prop="name">
          <el-input v-model="aiForm.name" placeholder="例如：DeepSeek 生产环境" maxlength="100" />
        </el-form-item>
        <el-form-item label="服务商" prop="provider">
          <el-select v-model="aiForm.provider" style="width: 100%" @change="handleAIProviderChange">
            <el-option
              v-for="preset in aiProviderPresets"
              :key="preset.value"
              :label="preset.label"
              :value="preset.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="API 地址" prop="apiUrl">
          <el-input v-model="aiForm.apiUrl" placeholder="https://api.example.com/v1" />
        </el-form-item>
        <el-form-item label="API Key" prop="apiKey" :required="!aiIsEditing">
          <el-input
            v-model="aiForm.apiKey"
            type="password"
            show-password
            autocomplete="new-password"
            :placeholder="aiIsEditing ? '留空表示不修改已保存的 Key' : '请输入 API Key'"
          />
          <div class="field-tip">
            {{ aiIsEditing ? '留空时不提交 Key，保存及测试连接均复用原 Key。' : '新增配置必须填写 API Key，密钥仅提交保存，不在列表中明文展示。' }}
          </div>
        </el-form-item>
        <el-form-item label="模型名称" prop="model">
          <el-select
            v-model="aiForm.model"
            filterable
            allow-create
            default-first-option
            placeholder="选择或输入模型名称"
            style="width: 100%"
          >
            <el-option v-for="model in aiModelOptions" :key="model" :label="model" :value="model" />
          </el-select>
          <div class="field-tip">支持直接输入其他兼容模型名称。</div>
        </el-form-item>
        <el-form-item label="最大 Token 数" prop="maxTokens">
          <el-input-number v-model="aiForm.maxTokens" :min="100" :max="32768" :step="100" />
        </el-form-item>
        <el-form-item label="Temperature" prop="temperature">
          <el-input-number v-model="aiForm.temperature" :min="0" :max="2" :step="0.1" :precision="2" />
        </el-form-item>
        <el-form-item label="请求超时" prop="requestTimeout">
          <el-input-number v-model="aiForm.requestTimeout" :min="5000" :max="120000" :step="1000" />
          <span class="unit-text">毫秒</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button :loading="aiTesting" :disabled="aiSubmitting" @click="handleAITest">测试连接</el-button>
          <div>
            <el-button :disabled="aiSubmitting || aiTesting" @click="aiDialogVisible = false">取消</el-button>
            <el-button type="primary" :loading="aiSubmitting" :disabled="aiTesting" @click="handleAISubmit">保存</el-button>
          </div>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.form-tip {
  margin-left: 12px;
  font-size: 12px;
  color: var(--color-text-secondary);
}

.ai-config-card {
  margin-bottom: 20px;
}

.ai-config-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  margin-bottom: 16px;

  h3 {
    margin: 0;
    font-size: 16px;
    color: var(--color-text-primary);
  }

  p {
    margin: 6px 0 0;
    font-size: 12px;
    color: var(--color-text-secondary);
  }
}

.ai-config-actions {
  display: flex;
  flex-shrink: 0;
}

.ai-config-alert {
  margin-bottom: 16px;
}

.empty-key {
  color: var(--color-text-secondary);
}

.delete-button-wrapper {
  display: inline-block;
}

.field-tip {
  width: 100%;
  margin-top: 4px;
  font-size: 12px;
  line-height: 18px;
  color: var(--color-text-secondary);
}

.unit-text {
  margin-left: 8px;
}

.dialog-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
