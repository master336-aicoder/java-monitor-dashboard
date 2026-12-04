<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">自定义看板</h1>
        <p class="page-subtitle">按面板组合展示关键指标</p>
      </div>
      <div class="d-flex gap-2">
        <select v-model.number="currentId" class="form-select form-select-sm" style="width: 200px" @change="render">
          <option v-for="d in dashboards" :key="d.id" :value="d.id">{{ d.name }}</option>
        </select>
        <select v-model.number="hours" class="form-select form-select-sm" style="width: 120px" @change="render">
          <option :value="1">1 小时</option><option :value="6">6 小时</option>
          <option :value="24">24 小时</option><option :value="168">7 天</option>
        </select>
        <button class="btn btn-primary btn-sm" @click="showForm = true"><i class="bi bi-plus-lg"></i> 新建看板</button>
      </div>
    </div>

    <div v-if="!panels.length" class="card">
      <div class="empty-state py-5">
        <i class="bi bi-grid-1x2"></i>
        <p>当前看板没有面板，或尚未创建看板</p>
      </div>
    </div>

    <div class="row g-3">
      <div v-for="(p, idx) in panels" :key="idx" :class="panelClass(p)">
        <div class="card h-100">
          <div class="card-header d-flex justify-content-between align-items-center">
            <span>{{ p.title || p.metricKey }}</span>
            <span class="mono text-muted-3">{{ p.type === 'stat' ? '' : (p.latest ?? '—') }}</span>
          </div>
          <div class="p-2">
            <div v-if="p.error" class="empty-state"><i class="bi bi-exclamation-triangle"></i>{{ p.error }}</div>
            <ChartBox v-else-if="(p.series || []).length" :option="panelOption(p)" height="220px" />
            <ChartBox v-else-if="(p.rows || []).length" :option="barOption(p)" height="220px" />
            <div v-else-if="typeof p.value === 'number'" class="stat-value px-2 py-3">{{ p.value }}</div>
            <div v-else class="empty-state"><i class="bi bi-graph-up"></i>暂无数据</div>
          </div>
        </div>
      </div>
    </div>

    <ModalDialog v-model="showForm" title="新建看板" width="640px" @confirm="save">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">看板名称 *</label><input v-model="form.name" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">共享</label>
          <select v-model.number="form.shared" class="form-select"><option :value="1">共享</option><option :value="0">私有</option></select>
        </div>
        <div class="col-12">
          <label class="form-label">面板配置 (JSON 数组)</label>
          <textarea v-model="form.panels" class="form-control mono" rows="8" placeholder='[{"title":"CPU","objectType":"HOST","objectId":"1","metricKey":"cpu.usage","span":6}]'></textarea>
        </div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { dashboardApi } from '../api'
import ChartBox from '../components/ChartBox.vue'
import ModalDialog from '../components/ModalDialog.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const dashboards = ref([])
const currentId = ref(null)
const panels = ref([])
const hours = ref(24)
const showForm = ref(false)
const form = reactive({ name: '', shared: 1, panels: '[]', layout: '[]' })

function panelClass (p) {
  const span = Number(p.span || 6)
  return `col-12 col-lg-${Math.min(12, Math.max(3, span))}`
}

function panelOption (p) {
  return {
    grid: { left: 44, right: 16, top: 16, bottom: 32 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: (p.series || []).map((s) => s.timestamp),
      axisLabel: {
        fontSize: 9,
        color: '#8a94a6',
        formatter: (v) => formatDateTime(Number(v)).slice(5, 16)
      },
      axisLine: { lineStyle: { color: '#e4e8ee' } }
    },
    yAxis: { type: 'value', axisLabel: { fontSize: 9, color: '#8a94a6' }, splitLine: { lineStyle: { color: '#f0f3f7' } } },
    series: [{
      type: 'line', smooth: true, showSymbol: false,
      lineStyle: { color: '#2e6ba8', width: 1.6 },
      areaStyle: { color: 'rgba(46,107,168,0.08)' },
      data: (p.series || []).map((s) => s.value)
    }]
  }
}

function barOption (p) {
  const rows = p.rows || []
  return {
    grid: { left: 44, right: 16, top: 16, bottom: 48, containLabel: true },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: rows.map((r) => r.hostname || r.hostId),
      axisLabel: { fontSize: 9, color: '#8a94a6', rotate: 20, interval: 0 },
      axisLine: { lineStyle: { color: '#e4e8ee' } }
    },
    yAxis: { type: 'value', axisLabel: { fontSize: 9, color: '#8a94a6' }, splitLine: { lineStyle: { color: '#f0f3f7' } } },
    series: [{
      type: 'bar',
      barMaxWidth: 28,
      itemStyle: { color: '#2e6ba8', borderRadius: [2, 2, 0, 0] },
      data: rows.map((r) => r.value)
    }]
  }
}

async function loadList () {
  try {
    dashboards.value = await dashboardApi.list()
    if (!currentId.value && dashboards.value.length) currentId.value = dashboards.value[0].id
    await render()
  } catch (e) { toast(e.message, 'danger') }
}

async function render () {
  if (!currentId.value) { panels.value = []; return }
  try {
    const to = Date.now()
    const from = to - hours.value * 3600 * 1000
    const data = await dashboardApi.render(currentId.value, from, to)
    panels.value = data.panels || []
  } catch (e) {
    panels.value = []
    toast(e.message, 'danger')
  }
}

async function save () {
  if (!form.name) { toast('看板名称必填', 'warning'); return }
  try {
    JSON.parse(form.panels || '[]')
  } catch {
    toast('面板配置不是合法 JSON', 'warning')
    return
  }
  try {
    await dashboardApi.save({ ...form })
    toast('已保存', 'success')
    showForm.value = false
    form.name = ''
    loadList()
  } catch (e) { toast(e.message, 'danger') }
}

onMounted(loadList)
</script>