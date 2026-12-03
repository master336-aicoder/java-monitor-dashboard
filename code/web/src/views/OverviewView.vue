<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">运维总览</h1>
        <p class="page-subtitle">数据生成时间：{{ generatedAtText }}</p>
      </div>
      <button class="btn btn-outline-primary btn-sm" @click="load"><i class="bi bi-arrow-clockwise"></i> 刷新</button>
    </div>

    <div class="row g-3 section-gap">
      <div class="col-6 col-xl-3">
        <div class="card stat-card">
          <div class="stat-label">主机总数</div>
          <div class="stat-value">{{ data.hosts?.total ?? 0 }}</div>
          <div class="stat-hint">
            在线 <span class="text-success">{{ data.hosts?.online ?? 0 }}</span> ·
            离线 <span class="text-danger">{{ data.hosts?.offline ?? 0 }}</span> ·
            未知 {{ data.hosts?.unknown ?? 0 }}
          </div>
        </div>
      </div>
      <div class="col-6 col-xl-3">
        <div class="card stat-card">
          <div class="stat-label">中间件实例</div>
          <div class="stat-value">{{ data.components?.total ?? 0 }}</div>
          <div class="stat-hint">运行中 {{ data.components?.running ?? 0 }} · 异常 {{ data.components?.stopped ?? 0 }}</div>
        </div>
      </div>
      <div class="col-6 col-xl-3">
        <div class="card stat-card">
          <div class="stat-label">活动告警</div>
          <div class="stat-value" :class="{ 'text-danger': (data.alerts?.active ?? 0) > 0 }">{{ data.alerts?.active ?? 0 }}</div>
          <div class="stat-hint">
            <span v-for="(v, k) in data.alerts?.byLevel || {}" :key="k" class="me-2">{{ k }}: {{ v }}</span>
          </div>
        </div>
      </div>
      <div class="col-6 col-xl-3">
        <div class="card stat-card">
          <div class="stat-label">采集任务</div>
          <div class="stat-value">{{ data.collection?.tasks ?? 0 }}</div>
          <div class="stat-hint">启用 {{ data.collection?.enabled ?? 0 }} · 最近执行 {{ formatDateTime(data.collection?.lastRunAt) }}</div>
        </div>
      </div>
    </div>

    <div class="row g-3 section-gap">
      <div class="col-lg-7">
        <div class="card h-100">
          <div class="card-header">CPU 使用率 Top 5</div>
          <table class="table table-hover">
            <thead><tr><th>主机</th><th>IP</th><th class="text-end">CPU 使用率</th><th>采集时间</th></tr></thead>
            <tbody>
              <tr v-for="row in data.topHosts || []" :key="row.hostId">
                <td>{{ row.hostname }}</td>
                <td class="mono">{{ row.ip || '—' }}</td>
                <td class="text-end">{{ formatPercent(row.value) }}</td>
                <td class="text-muted-3">{{ formatDateTime(row.ts) }}</td>
              </tr>
              <tr v-if="!(data.topHosts || []).length">
                <td colspan="4"><div class="empty-state"><i class="bi bi-inbox"></i>暂无指标数据，请先配置采集任务</div></td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
      <div class="col-lg-5">
        <div class="card h-100">
          <div class="card-header">操作系统分布</div>
          <ChartBox v-if="osChartOption" :option="osChartOption" height="240px" />
          <div v-else class="empty-state"><i class="bi bi-pie-chart"></i>暂无数据</div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-header d-flex justify-content-between">
        <span>最近告警</span>
        <router-link to="/alerts" class="text-muted-3">查看全部 <i class="bi bi-arrow-right"></i></router-link>
      </div>
      <table class="table table-hover">
        <thead><tr><th>级别</th><th>规则</th><th>对象</th><th>指标</th><th>值</th><th>状态</th><th>首次发生</th></tr></thead>
        <tbody>
          <tr v-for="a in data.recentAlerts || []" :key="a.id">
            <td><StatusBadge :value="a.level" kind="level" /></td>
            <td>{{ a.ruleName }}</td>
            <td>{{ a.objectName || a.objectId }}</td>
            <td class="mono">{{ a.metricKey }}</td>
            <td>{{ a.value }}</td>
            <td><StatusBadge :value="a.status" kind="alert" /></td>
            <td class="text-muted-3">{{ formatDateTime(a.firstAt) }}</td>
          </tr>
          <tr v-if="!(data.recentAlerts || []).length">
            <td colspan="7"><div class="empty-state"><i class="bi bi-shield-check"></i>当前没有告警记录</div></td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { overviewApi } from '../api'
import ChartBox from '../components/ChartBox.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const data = ref({})

const generatedAtText = computed(() => formatDateTime(data.value.generatedAt))

const osChartOption = computed(() => {
  const byOs = data.value.hosts?.byOsType || {}
  const entries = Object.entries(byOs)
  if (!entries.length) return null
  return {
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, textStyle: { fontSize: 11, color: '#5a6675' } },
    color: ['#1b3a5c', '#2e6ba8', '#5b8fc4', '#8fb9e0', '#c3d8ec'],
    series: [{
      type: 'pie',
      radius: ['45%', '68%'],
      center: ['50%', '44%'],
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      label: { fontSize: 11, color: '#5a6675' },
      data: entries.map(([name, value]) => ({ name, value }))
    }]
  }
})

function formatPercent (v) {
  if (v === null || v === undefined) return '—'
  return `${Number(v).toFixed(1)}%`
}

async function load () {
  try {
    data.value = await overviewApi.get()
  } catch (e) {
    toast(e.message, 'danger')
  }
}

onMounted(load)
</script>