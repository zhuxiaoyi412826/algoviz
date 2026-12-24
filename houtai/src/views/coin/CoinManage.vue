<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElTabs, ElTabPane } from 'element-plus'
import CoinDashboard from './CoinDashboard.vue'
import CoinPurchase from './CoinPurchase.vue'
import CoinTransaction from './CoinTransaction.vue'

const route = useRoute()
const router = useRouter()
const activeTab = ref('dashboard')
const validTabs = ['dashboard', 'purchases', 'transactions']

watch(() => route.query.tab, (tab) => {
  const value = String(tab || 'dashboard')
  activeTab.value = validTabs.includes(value) ? value : 'dashboard'
}, { immediate: true })

const handleTabChange = (tab: string | number) => {
  router.replace({ path: '/order/coin-manage', query: { ...route.query, tab: String(tab) } })
}
</script>

<template>
  <div class="page-container coin-manage">
    <div class="page-header">
      <div>
        <h2>金币管理</h2>
        <p class="page-note">历史货币按 1:1 统一展示为金币，不改变用户现有余额。</p>
      </div>
    </div>

    <el-tabs v-model="activeTab" @tab-change="handleTabChange">
      <el-tab-pane label="金币收入看板" name="dashboard" lazy>
        <CoinDashboard />
      </el-tab-pane>
      <el-tab-pane label="金币购买记录" name="purchases" lazy>
        <CoinPurchase />
      </el-tab-pane>
      <el-tab-pane label="金币流水" name="transactions" lazy>
        <CoinTransaction />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.coin-manage :deep(.coin-dashboard),
.coin-manage :deep(.coin-purchase),
.coin-manage :deep(.coin-transaction) {
  padding: 0;
}
.page-note {
  margin: 8px 0 0;
  color: #909399;
  font-size: 13px;
}
</style>
