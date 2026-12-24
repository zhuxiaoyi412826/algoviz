<template>
  <div class="coin-rule">
    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span>⚙️ 金币奖励规则配置</span>
          <div>
            <el-button size="small" @click="resetDefault">恢复默认</el-button>
            <el-button type="primary" size="small" :loading="saving" @click="save">保存配置</el-button>
          </div>
        </div>
      </template>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="修改后立即生效：后续首次通过、打卡、发布题解、精选与打赏均按新额度发放，已发放流水不受影响。"
        style="margin-bottom: 18px"
      />

      <el-form label-width="180px" v-loading="loading" style="max-width: 760px">
        <el-form-item v-for="item in rules" :key="item.key" :label="item.label">
          <div class="rule-row">
            <el-input-number v-model="values[item.key]" :min="0" :max="1000000" :step="5" />
            <span class="rule-unit">金币</span>
            <span class="rule-hint">默认 {{ item.defaultValue }} · {{ item.description }}</span>
          </div>
        </el-form-item>

        <el-form-item label="打赏金额档位">
          <div class="rule-row">
            <el-input v-model="tipAmountsText" placeholder="如 10,20,50" style="width: 220px" />
            <span class="rule-hint">英文逗号分隔，最多 5 个档位，前台题解打赏按钮按此展示</span>
          </div>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getCoinRules, updateCoinRules } from '@/api/coin'

const loading = ref(false)
const saving = ref(false)
const rules = ref<any[]>([])
const values = reactive<Record<string, number>>({})
const tipAmountsText = ref('')

async function loadData() {
  loading.value = true
  try {
    const res: any = await getCoinRules()
    rules.value = res.items || []
    rules.value.forEach(item => {
      values[item.key] = Number(item.value)
    })
    tipAmountsText.value = (res.tipAmounts || []).join(',')
  } catch (e: any) {
    ElMessage.error(e?.message || '加载金币规则失败')
  } finally {
    loading.value = false
  }
}

function resetDefault() {
  rules.value.forEach(item => {
    values[item.key] = Number(item.defaultValue)
  })
  tipAmountsText.value = '10,20,50'
}

async function save() {
  const payload: Record<string, any> = {}
  rules.value.forEach(item => {
    payload[item.key] = values[item.key]
  })
  payload['coin.tip.amounts'] = tipAmountsText.value
  saving.value = true
  try {
    const res: any = await updateCoinRules(payload)
    rules.value = res.items || rules.value
    rules.value.forEach(item => {
      values[item.key] = Number(item.value)
    })
    tipAmountsText.value = (res.tipAmounts || []).join(',')
    ElMessage.success('金币规则已保存，立即生效')
  } catch (e: any) {
    ElMessage.error(e?.message || '保存金币规则失败')
  } finally {
    saving.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.coin-rule {
  padding: 20px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.rule-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  width: 100%;
}
.rule-unit {
  color: #909399;
}
.rule-hint {
  font-size: 12px;
  color: #909399;
}
</style>
