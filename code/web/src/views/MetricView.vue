<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">指标查询</h1>
        <p class="page-subtitle">指标定义与时间序列查询</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="showForm = true"><i class="bi bi-plus-lg"></i> 新增指标定义</button>
    </div>

    <div class="card section-gap">
      <div class="card-header">时间序列查询</div>
      <div class="p-3">
        <div class="row g-2 align-items-end">
          <div class="col-md-2">
            <label class="form-label">对象类型</label>
            <select v-model="query.objectType" class="form-select form-select-sm">
              <option value="HOST">主机</option><option value="COMPONENT">中间件</option>
            </select>
          </div>
          <div class="col-md-3">
            <label class="form-label">对象</label>
            <select v-model="query.objectId" class="form-select form-select-sm">
              <option v-for="o in objectOptions" :key="o.value" :value="o.value">{{ o.label }}</option>
            </select>
          </div>
          <div class="col-md-3">
            <label class="form-label">指标</label>
            <select v-model="query.metricKey" class="form-select form-select-sm">
              <option v-for="d in definitions" :key="d.metricKey" :value="d.metricKey">{{ d.name }} ({{ d.metricKey }})</option>
            </select>
          </div>
          <div class="col-md-2">
            <label class="form-label">时间范围</label>
            <select v-model.number="query.hours" class="form-select form-select-sm">
              <option :value="1">1 小时</option><option :value="6">6 小时</option>
              <option :value="24">24 小时</option><option :value="168">7 天</option><option :value="720">30 天</option>
            </select>
          </div>
          <div class="col-md-2">
            <button class="btn btn-primary btn-sm w-100" @click="loadSeries">查询</button>
          </div>
        </div>
        <div class="mt-3">
          <ChartBox v-if="chartOption" :option="chartOption" height="320px" />
          <div v-else class="empty-state"><i class="bi bi-graph-up"></i>暂无数据，请选择对象与指标后查询</div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-header d-flex justify-content-between align-items-center">
        <span>指标定义（{{ total }}）</span>
        <input v-model="keyword" class="form-control form-control-sm" style="width: 200px" placeholder="搜索指标" @keyup.enter="reload" />
      </div>
      <table class="table table-hover">
        <thead><tr><th>指标键</th><th>名称</th><th>分类</th><th>对象类型</th><th>单位</th><th>描述</th><th class="text-end">操作</th></tr></thead>
        <tbody>
          <tr v-for="d in defRows" :key="d.id">
            <td class="mono">{{ d.metricKey }}</td>
            <td>{{ d.name }}</td>
            <td>{{ d.category || '—' }}</td>
            <td>{{ d.objectType }}</td>
            <td>{{ d.unit || '—' }}</td>
            <td class="text-truncate" style="max-width: 260px">{{ d.description || '—' }}</td>
            <td class="text-end"><button class="btn btn-outline-danger btn-sm" @click="removeDef(d)">删除</button></td>
          </tr>
          <tr v-if="!defRows.length"><td colspan="7"><div class="empty-state"><i class="bi bi-list-ul"></i>暂无指标定义</div></td></tr>
        </tbody>
      </table>
      <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="loadDefs" @update:size="reload" />
    </div>

    <ModalDialog v-model="showForm" title="新增指标定义" @confirm="saveDef">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">指标键 *</label><input v-model="defForm.metricKey" class="form-control" placeholder="cpu.usage" /></div>
        <div class="col-6"><label class="form-label">名称 *</label><input v-model="defForm.name" class="form-control" /></div>
        <div class="col-6"><label class="form-label">分类</label><input v-model="defForm.category" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">对象类型</label>
          <select v-model="defForm.objectType" class="form-select"><option value="HOST">主机</option><option value="COMPONENT">中间件</option></select>
        </div>
        <div class="col-6"><label class="form-label">单位</label><input v-model="defForm.unit" class="form-control" /></div>
        <div class="col-12"><label class="form-label">描述</label><input v-model="defForm.description" class="form-control" placeholder="指标含义说明" /></div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { componentApi, hostApi, metricApi } from '../api'
import AppPagination from '../components/AppPagination.vue'
import ChartBox from '../components/ChartBox.vue'
import ModalDialog from '../components/ModalDialog.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const definitions = ref([])
const defRows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const keyword = ref('')
const hosts = ref([])
const components = ref([])
const series = ref([])
const showForm = ref(false)
const query = reactive({ objectType: 'HOST', objectId: '', metricKey: 'cpu.usage', hours: 24 })
const defForm = reactive({ metricKey: '', name: '', category: '', objectType: 'HOST', unit: '', description: '' })

const objectOptions = computed(() =>
  query.objectType === 'HOST'
    ? hosts.value.map((h) => ({ value: String(h.id), label: `${h.hostname} (${h.ip})` }))
    : components.value.map((c) => ({ value: String(c.id), label: `${c.name} (${c.compType})` }))
)

const chartOption = computed(() => {
  if (!series.value.length) return null
  return {
    grid: { left: 8, right: 24, top: 24, bottom: 8, containLabel: true },
    tooltip: {
      trigger: 'axis',
      valueFormatter: (v) => (v === null || v === undefined ? '—' : String(v))
    },
    xAxis: {
      type: 'category',
      data: series.value.map((p) => formatDateTime(p.timestamp)),
      axisLabel: { fontSize: 10, color: '#8a94a6', rotate: 30 },
      axisLine: { lineStyle: { color: '#e4e8ee' } }
    },
    yAxis: { type: 'value', axisLabel: { fontSize: 10, color: '#8a94a6' }, splitLine: { lineStyle: { color: '#f0f3f7' } } },
    series: [{
      type: 'line', smooth: true, showSymbol: false,
      lineStyle: { color: '#1b3a5c', width: 2 },
      areaStyle: { color: 'rgba(46,107,168,0.10)' },
      data: series.value.map((p) => p.value)
    }]
  }
})

watch(() => query.objectType, () => { query.objectId = objectOptions.value[0]?.value || '' })

async function loadDefs () {
  try {
    const data = await metricApi.definitions({ page: page.value, size: size.value, keyword: keyword.value })
    defRows.value = data.records || []
    total.value = data.total || 0
  } catch (e) { toast(e.message, 'danger') }
}

function reload () { page.value = 1; loadDefs() }

async function loadSeries (silent = false) {
  if (!query.objectId) { if (!silent) toast('请选择对象', 'warning'); return }
  const to = Date.now()
  const from = to - query.hours * 3600 * 1000
  try {
    series.value = await metricApi.series({
      objectType: query.objectType, objectId: query.objectId,
      metricKey: query.metricKey, from, to, maxPoints: 400
    })
    if (!series.value.length && !silent) toast('所选范围内没有数据', 'info')
  } catch (e) { if (!silent) toast(e.message, 'danger') }
}

async function saveDef () {
  if (!defForm.metricKey || !defForm.name) { toast('指标键与名称必填', 'warning'); return }
  try {
    await metricApi.saveDefinition({ ...defForm })
    toast('已保存', 'success')
    showForm.value = false
    defForm.metricKey = ''
    defForm.name = ''
    definitions.value = await metricApi.allDefinitions()
    loadDefs()
  } catch (e) { toast(e.message, 'danger') }
}

async function removeDef (d) {
  if (!confirm(`删除指标定义 ${d.metricKey}？`)) return
  try {
    await metricApi.removeDefinition(d.id)
    loadDefs()
  } catch (e) { toast(e.message, 'danger') }
}

onMounted(async () => {
  definitions.value = await metricApi.allDefinitions().catch(() => [])
  hosts.value = await hostApi.all().catch(() => [])
  components.value = await componentApi.all().catch(() => [])
  query.objectId = objectOptions.value[0]?.value || ''
  loadDefs()
  // Render the default series straight away so the panel is never an empty box.
  await loadSeries(true)
})
</script>