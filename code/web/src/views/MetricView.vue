<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">指标中心</h1>
        <p class="page-subtitle">指标查询、指标定义维护与采集覆盖核对</p>
      </div>
      <button v-if="canEdit" class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增指标定义</button>
    </div>

    <ul class="nav nav-tabs mb-3">
      <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'query' }" href="#" @click.prevent="tab = 'query'">指标查询</a></li>
      <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'defs' }" href="#" @click.prevent="switchTab('defs')">指标定义</a></li>
      <li class="nav-item"><a class="nav-link" :class="{ active: tab === 'coverage' }" href="#" @click.prevent="switchTab('coverage')">采集覆盖</a></li>
    </ul>

    <template v-if="tab === 'query'">
      <div class="card">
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
                <option v-for="d in queryMetrics" :key="d.metricKey" :value="d.metricKey">{{ d.name }} ({{ d.metricKey }})</option>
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
              <button class="btn btn-primary btn-sm w-100" @click="loadSeries()">查询</button>
            </div>
          </div>
          <div class="mt-3">
            <ChartBox v-if="chartOption" :option="chartOption" height="320px" />
            <div v-else class="empty-state"><i class="bi bi-graph-up"></i>暂无数据，请选择对象与指标后查询</div>
          </div>
        </div>
      </div>
    </template>

    <template v-else-if="tab === 'defs'">
      <div class="card">
        <div class="filter-bar">
          <input v-model="keyword" class="form-control form-control-sm" placeholder="指标键 / 名称" @keyup.enter="reloadDefs" />
          <select v-model="defFilter.objectType" class="form-select form-select-sm" @change="reloadDefs">
            <option value="">全部对象类型</option><option value="HOST">主机</option><option value="COMPONENT">中间件</option>
          </select>
          <select v-model="defFilter.category" class="form-select form-select-sm" @change="reloadDefs">
            <option value="">全部分类</option>
            <option v-for="c in categories" :key="c" :value="c">{{ c }}</option>
          </select>
          <select v-model="defFilter.enabled" class="form-select form-select-sm" @change="reloadDefs">
            <option value="">全部状态</option><option value="1">启用</option><option value="0">停用</option>
          </select>
          <select v-model="defFilter.source" class="form-select form-select-sm" @change="reloadDefs">
            <option value="">全部来源</option><option value="SEED">内置</option><option value="MANUAL">手工</option><option value="AUTO">采集端上报</option>
          </select>
          <button class="btn btn-primary btn-sm" @click="reloadDefs">查询</button>
        </div>
        <table class="table table-hover align-middle">
          <thead>
            <tr><th>指标键</th><th>名称</th><th>分类</th><th>对象类型</th><th>单位</th><th>来源</th><th>状态</th><th class="text-end">操作</th></tr>
          </thead>
          <tbody>
            <tr v-for="d in defRows" :key="d.id">
              <td class="mono">
                {{ d.metricKey }}
                <span v-if="d.source === 'AUTO' && d.enabled === 0" class="tag tag-warn ms-1">待确认</span>
              </td>
              <td>{{ d.name }}</td>
              <td>{{ d.category || '—' }}</td>
              <td>{{ objectTypeLabel(d.objectType) }}</td>
              <td>{{ d.unit || '—' }}</td>
              <td><span class="tag">{{ sourceLabel(d.source) }}</span></td>
              <td>
                <div class="form-check form-switch mb-0">
                  <input class="form-check-input" type="checkbox" :checked="d.enabled === 1" :disabled="!canEdit" @change="toggle(d, $event)" />
                </div>
              </td>
              <td class="text-end text-nowrap">
                <button class="btn btn-outline-secondary btn-sm me-1" :disabled="!canEdit" @click="openEdit(d)">编辑</button>
                <button class="btn btn-outline-danger btn-sm" :disabled="!canEdit" @click="removeDef(d)">删除</button>
              </td>
            </tr>
            <tr v-if="!defRows.length"><td colspan="8"><div class="empty-state"><i class="bi bi-list-ul"></i>没有符合条件的指标定义</div></td></tr>
          </tbody>
        </table>
        <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="loadDefs" @update:size="reloadDefs" />
      </div>
    </template>

    <template v-else>
      <div class="card">
        <div class="filter-bar">
          <select v-model="coverage.objectType" class="form-select form-select-sm" @change="loadCoverage">
            <option value="HOST">主机</option><option value="COMPONENT">中间件</option>
          </select>
          <select v-model.number="coverage.hours" class="form-select form-select-sm" @change="loadCoverage">
            <option :value="1">近 1 小时</option><option :value="6">近 6 小时</option>
            <option :value="24">近 24 小时</option><option :value="168">近 7 天</option>
          </select>
          <button class="btn btn-outline-secondary btn-sm" @click="loadCoverage">刷新</button>
          <span class="ms-auto text-muted-3 small">
            已覆盖 {{ coverageSummary.covered }} / {{ coverageSummary.total }} 个启用指标
          </span>
        </div>
        <table class="table table-hover align-middle">
          <thead>
            <tr><th>指标键</th><th>名称</th><th>分类</th><th>状态</th><th>最近上报</th><th>对象数</th><th>覆盖对象</th></tr>
          </thead>
          <tbody>
            <tr v-for="r in coverageRows" :key="r.id">
              <td class="mono">{{ r.metricKey }}</td>
              <td>{{ r.name }}</td>
              <td>{{ r.category || '—' }}</td>
              <td>
                <span class="tag" :class="r.covered ? 'tag-ok' : 'tag-danger'">{{ r.covered ? '有数据' : '无数据' }}</span>
                <span v-if="r.enabled === 0" class="tag ms-1">已停用</span>
              </td>
              <td class="text-muted-3">{{ r.lastTimestamp ? formatDateTime(r.lastTimestamp) : '—' }}</td>
              <td>{{ r.objectCount || 0 }}</td>
              <td class="text-muted-3 small text-truncate" style="max-width: 320px">
                {{ (r.objectIds || []).join(', ') || '—' }}
              </td>
            </tr>
            <tr v-if="!coverageRows.length"><td colspan="7"><div class="empty-state"><i class="bi bi-clipboard-check"></i>暂无覆盖数据，请先执行采集任务</div></td></tr>
          </tbody>
        </table>
      </div>
    </template>

    <ModalDialog v-model="showForm" :title="defForm.id ? '编辑指标定义' : '新增指标定义'" @confirm="saveDef">
      <div class="row g-2">
        <div class="col-6">
          <label class="form-label">指标键 *</label>
          <input v-model="defForm.metricKey" class="form-control" placeholder="cpu.usage" :disabled="!!defForm.id" />
        </div>
        <div class="col-6"><label class="form-label">名称 *</label><input v-model="defForm.name" class="form-control" /></div>
        <div class="col-6"><label class="form-label">分类</label><input v-model="defForm.category" class="form-control" placeholder="cpu / memory / disk" /></div>
        <div class="col-6">
          <label class="form-label">对象类型</label>
          <select v-model="defForm.objectType" class="form-select"><option value="HOST">主机</option><option value="COMPONENT">中间件</option></select>
        </div>
        <div class="col-6"><label class="form-label">单位</label><input v-model="defForm.unit" class="form-control" placeholder="% / MB / count" /></div>
        <div class="col-6">
          <label class="form-label">值类型</label>
          <select v-model="defForm.valueType" class="form-select">
            <option value="GAUGE">GAUGE 瞬时值</option><option value="COUNTER">COUNTER 累计值</option>
          </select>
        </div>
        <div class="col-6">
          <label class="form-label">状态</label>
          <select v-model.number="defForm.enabled" class="form-select"><option :value="1">启用</option><option :value="0">停用</option></select>
        </div>
        <div class="col-12"><label class="form-label">描述</label><input v-model="defForm.description" class="form-control" placeholder="指标含义说明" /></div>
        <div class="col-12"><label class="form-label">备注</label><input v-model="defForm.remark" class="form-control" /></div>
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
import { can } from '../stores/auth'
import { formatDateTime } from '../utils/format'

const tab = ref('query')
const canEdit = computed(() => can('metric:edit'))

const definitions = ref([])
const defRows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const keyword = ref('')
const categories = ref([])
const defFilter = reactive({ objectType: '', category: '', enabled: '', source: '' })
const hosts = ref([])
const components = ref([])
const series = ref([])
const showForm = ref(false)
const query = reactive({ objectType: 'HOST', objectId: '', metricKey: 'cpu.usage', hours: 24 })
const defForm = reactive({})
const coverage = reactive({ objectType: 'HOST', hours: 24 })
const coverageRows = ref([])

const objectOptions = computed(() =>
  query.objectType === 'HOST'
    ? hosts.value.map((h) => ({ value: String(h.id), label: `${h.hostname} (${h.ip})` }))
    : components.value.map((c) => ({ value: String(c.id), label: `${c.name} (${c.compType})` }))
)

const queryMetrics = computed(() => definitions.value.filter((d) => d.objectType === query.objectType))

const coverageSummary = computed(() => {
  const rows = coverageRows.value
  return { total: rows.length, covered: rows.filter((r) => r.covered).length }
})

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

watch(() => query.objectType, () => {
  query.objectId = objectOptions.value[0]?.value || ''
  if (!queryMetrics.value.some((d) => d.metricKey === query.metricKey)) {
    query.metricKey = queryMetrics.value[0]?.metricKey || ''
  }
})

function objectTypeLabel (v) {
  return v === 'HOST' ? '主机' : v === 'COMPONENT' ? '中间件' : v
}

function sourceLabel (v) {
  return { SEED: '内置', MANUAL: '手工', AUTO: '采集端上报' }[v] || v || '内置'
}

async function loadDefs () {
  try {
    const data = await metricApi.definitions({
      page: page.value,
      size: size.value,
      keyword: keyword.value,
      objectType: defFilter.objectType,
      category: defFilter.category,
      enabled: defFilter.enabled === '' ? '' : defFilter.enabled,
      source: defFilter.source
    })
    defRows.value = data.records || []
    total.value = data.total || 0
  } catch (e) { toast(e.message, 'danger') }
}

function reloadDefs () { page.value = 1; loadDefs() }

function switchTab (name) {
  tab.value = name
  if (name === 'defs' && !defRows.value.length) loadDefs()
  if (name === 'coverage' && !coverageRows.value.length) loadCoverage()
}

async function loadSeries (silent = true) {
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

async function loadCoverage () {
  try {
    const data = await metricApi.coverage({ objectType: coverage.objectType, hours: coverage.hours })
    coverageRows.value = data.rows || []
  } catch (e) { toast(e.message, 'danger') }
}

function resetDefForm (source) {
  Object.assign(defForm, {
    id: null, metricKey: '', name: '', category: '', objectType: 'HOST',
    unit: '', valueType: 'GAUGE', enabled: 1, description: '', remark: ''
  }, source || {})
}

function openCreate () { resetDefForm(); showForm.value = true }

function openEdit (d) { resetDefForm(d); showForm.value = true }

async function saveDef () {
  if (!defForm.metricKey || !defForm.name) { toast('指标键与名称必填', 'warning'); return }
  try {
    const body = { ...defForm, enabled: Number(defForm.enabled) }
    if (defForm.id) await metricApi.updateDefinition(defForm.id, body)
    else await metricApi.saveDefinition(body)
    toast('已保存', 'success')
    showForm.value = false
    await refreshDefinitions()
    loadDefs()
  } catch (e) { toast(e.message, 'danger') }
}

async function toggle (d, event) {
  const enabled = event.target.checked
  try {
    await metricApi.toggleDefinition(d.id, enabled)
    d.enabled = enabled ? 1 : 0
    toast(enabled ? '指标已启用' : '指标已停用', 'success')
  } catch (e) {
    event.target.checked = !enabled
    toast(e.message, 'danger')
  }
}

async function removeDef (d) {
  if (!confirm(`删除指标定义 ${d.metricKey}？`)) return
  try {
    await metricApi.removeDefinition(d.id)
    toast('已删除', 'success')
    await refreshDefinitions()
    loadDefs()
  } catch (e) { toast(e.message, 'danger') }
}

async function refreshDefinitions () {
  definitions.value = await metricApi.allDefinitions().catch(() => [])
  categories.value = await metricApi.categories().catch(() => [])
}

onMounted(async () => {
  await refreshDefinitions()
  hosts.value = await hostApi.all().catch(() => [])
  components.value = await componentApi.all().catch(() => [])
  query.objectId = objectOptions.value[0]?.value || ''
  await loadSeries(true)
})
</script>

<style scoped>
.filter-bar { display: flex; gap: 8px; padding: 10px 14px; border-bottom: 1px solid var(--mon-border); flex-wrap: wrap; align-items: center; }
.filter-bar .form-control { width: 200px; }
.filter-bar .form-select { width: 150px; }
.tag { display: inline-block; padding: 1px 6px; border-radius: 2px; font-size: 11px; background: #eef1f5; color: var(--mon-text-2); }
.tag-ok { background: #e6f4ea; color: #1e7e34; }
.tag-danger { background: #fdecec; color: #c0392b; }
.tag-warn { background: #fff4e5; color: #b26a00; }
.nav-tabs .nav-link { color: var(--mon-text-2); font-size: 13px; }
.nav-tabs .nav-link.active { color: var(--mon-primary); font-weight: 600; }
</style>