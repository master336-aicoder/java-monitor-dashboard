<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">{{ host.hostname || '主机详情' }}</h1>
        <p class="page-subtitle">{{ host.ip }} · {{ host.osName }} {{ host.osVersion }}</p>
      </div>
      <router-link to="/hosts" class="btn btn-outline-secondary btn-sm"><i class="bi bi-arrow-left"></i> 返回列表</router-link>
    </div>

    <div class="row g-3">
      <div class="col-lg-4">
        <div class="card section-gap">
          <div class="card-header">基础信息</div>
          <table class="table">
            <tbody>
              <tr v-for="item in basics" :key="item.label">
                <th class="w-45">{{ item.label }}</th>
                <td>{{ item.value || '—' }}</td>
              </tr>
              <tr><th>状态</th><td><StatusBadge :value="host.status" kind="host" /></td></tr>
            </tbody>
          </table>
        </div>
        <div class="card">
          <div class="card-header">标签</div>
          <div class="p-3">
            <div class="d-flex flex-wrap gap-2 mb-2">
              <span v-for="t in tags" :key="t.id" class="badge badge-soft-info">{{ t.tagKey }}: {{ t.tagValue }}</span>
              <span v-if="!tags.length" class="text-muted-3">暂无标签</span>
            </div>
            <div class="d-flex gap-2">
              <input v-model="tagKey" class="form-control form-control-sm" placeholder="键" />
              <input v-model="tagValue" class="form-control form-control-sm" placeholder="值" />
              <button class="btn btn-primary btn-sm" @click="addTag">添加</button>
            </div>
          </div>
        </div>
      </div>

      <div class="col-lg-8">
        <div class="card section-gap">
          <div class="card-header d-flex justify-content-between align-items-center">
            <span>指标趋势</span>
            <div class="d-flex gap-2">
              <select v-model="metricKey" class="form-select form-select-sm" style="width: 180px" @change="loadSeries">
                <option v-for="d in definitions" :key="d.metricKey" :value="d.metricKey">{{ d.name }} ({{ d.metricKey }})</option>
              </select>
              <select v-model="rangeHours" class="form-select form-select-sm" style="width: 110px" @change="loadSeries">
                <option :value="1">1 小时</option>
                <option :value="6">6 小时</option>
                <option :value="24">24 小时</option>
                <option :value="168">7 天</option>
              </select>
            </div>
          </div>
          <div class="p-2">
            <ChartBox v-if="chartOption" :option="chartOption" height="300px" />
            <div v-else class="empty-state"><i class="bi bi-graph-up"></i>暂无指标数据</div>
          </div>
        </div>

        <div class="card">
          <div class="card-header">最新指标值</div>
          <table class="table">
            <thead><tr><th>指标</th><th class="text-end">当前值</th><th>采集时间</th></tr></thead>
            <tbody>
              <tr v-for="m in latestRows" :key="m.key">
                <td>{{ m.name }} <span class="mono text-muted-3">{{ m.key }}</span></td>
                <td class="text-end">{{ m.value ?? '—' }}</td>
                <td class="text-muted-3">{{ formatDateTime(m.ts) }}</td>
              </tr>
              <tr v-if="!latestRows.length"><td colspan="3"><div class="empty-state"><i class="bi bi-database"></i>暂无最新值</div></td></tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { hostApi, metricApi } from '../api'
import ChartBox from '../components/ChartBox.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const route = useRoute()
const hostId = route.params.id
const host = ref({})
const tags = ref([])
const tagKey = ref('')
const tagValue = ref('')
const definitions = ref([])
const metricKey = ref('cpu.usage')
const rangeHours = ref(24)
const series = ref([])
const latestRows = ref([])

const basics = computed(() => [
  { label: '业务系统', value: host.value.bizSystem },
  { label: '环境', value: host.value.env },
  { label: '重要级别', value: host.value.importance },
  { label: '责任人', value: host.value.owner },
  { label: '机房', value: host.value.idc },
  { label: '采集方式', value: host.value.collectMode === 'AGENT' ? 'Agent' : '主动检查' },
  { label: 'CPU 核数', value: host.value.cpuCores },
  { label: '内存 (MB)', value: host.value.memTotalMb },
  { label: '磁盘 (GB)', value: host.value.diskTotalGb },
  { label: '最后心跳', value: host.value.lastHeartbeatAt }
])

const chartOption = computed(() => {
  if (!series.value.length) return null
  return {
    grid: { left: 48, right: 20, top: 24, bottom: 40 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: series.value.map((p) => p.timestamp),
      axisLabel: {
        fontSize: 10,
        color: '#8a94a6',
        formatter: (v) => formatDateTime(Number(v)).slice(5, 16)
      },
      axisLine: { lineStyle: { color: '#e4e8ee' } }
    },
    yAxis: {
      type: 'value',
      axisLabel: { fontSize: 10, color: '#8a94a6' },
      splitLine: { lineStyle: { color: '#f0f3f7' } }
    },
    series: [{
      type: 'line',
      smooth: true,
      showSymbol: false,
      lineStyle: { color: '#2e6ba8', width: 2 },
      areaStyle: { color: 'rgba(46,107,168,0.10)' },
      data: series.value.map((p) => p.value)
    }]
  }
})

async function loadSeries () {
  const to = Date.now()
  const from = to - rangeHours.value * 3600 * 1000
  try {
    series.value = await metricApi.series({
      objectType: 'HOST', objectId: String(hostId), metricKey: metricKey.value, from, to, maxPoints: 300
    })
  } catch (e) {
    series.value = []
    toast(e.message, 'danger')
  }
}

async function loadLatest () {
  const keys = definitions.value.slice(0, 12).map((d) => d.metricKey)
  if (!keys.length) return
  try {
    const map = await metricApi.latest({ objectType: 'HOST', objectId: String(hostId), metricKeys: keys })
    latestRows.value = keys.map((k) => {
      const def = definitions.value.find((d) => d.metricKey === k)
      const point = map[k]
      return { key: k, name: def?.name || k, value: point?.value, ts: point?.ts }
    })
  } catch {
    latestRows.value = []
  }
}

async function addTag () {
  if (!tagKey.value || !tagValue.value) return
  const next = [...tags.value, { hostId: Number(hostId), tagKey: tagKey.value, tagValue: tagValue.value }]
  try {
    await hostApi.replaceTags(hostId, next)
    tags.value = next
    tagKey.value = ''
    tagValue.value = ''
  } catch (e) {
    toast(e.message, 'danger')
  }
}

onMounted(async () => {
  try {
    host.value = await hostApi.get(hostId)
    tags.value = await hostApi.tags(hostId)
    definitions.value = await metricApi.allDefinitions()
    if (!definitions.value.some((d) => d.metricKey === metricKey.value)) {
      metricKey.value = definitions.value[0]?.metricKey || 'cpu.usage'
    }
    await Promise.all([loadSeries(), loadLatest()])
  } catch (e) {
    toast(e.message, 'danger')
  }
})
</script>

<style scoped>
.w-45 { width: 45%; }
</style>