<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">自定义看板</h1>
        <p class="page-subtitle">拖拽调整面板顺序与宽度，所见即所得地组合关键指标</p>
      </div>
      <div class="d-flex gap-2 flex-wrap justify-content-end">
        <select v-model.number="currentId" class="form-select form-select-sm" style="width: 180px" @change="onSwitch">
          <option v-for="d in dashboards" :key="d.id" :value="d.id">{{ d.name }}</option>
        </select>
        <select v-model.number="hours" class="form-select form-select-sm" style="width: 110px" @change="render">
          <option :value="1">1 小时</option><option :value="6">6 小时</option>
          <option :value="24">24 小时</option><option :value="168">7 天</option>
        </select>
        <button v-if="!editing" class="btn btn-primary btn-sm" @click="openCreate">
          <i class="bi bi-plus-lg"></i> 新建看板
        </button>
        <template v-else>
          <button class="btn btn-outline-primary btn-sm" @click="openPanel()">
            <i class="bi bi-plus-lg"></i> 添加面板
          </button>
          <button class="btn btn-outline-secondary btn-sm" @click="openSettings">
            <i class="bi bi-gear"></i> 看板设置
          </button>
          <button class="btn btn-outline-danger btn-sm" @click="removeDashboard">
            <i class="bi bi-trash"></i>
          </button>
          <button class="btn btn-primary btn-sm" @click="saveLayout">
            <i class="bi bi-check2"></i> 保存布局
          </button>
        </template>
        <button v-if="currentId" class="btn btn-outline-secondary btn-sm" @click="toggleEdit">
          <i class="bi" :class="editing ? 'bi-x-lg' : 'bi-pencil-square'"></i>
          {{ editing ? '退出编辑' : '编辑布局' }}
        </button>
      </div>
    </div>

    <div v-if="editing" class="alert alert-light border d-flex align-items-center gap-2 py-2 section-gap">
      <i class="bi bi-info-circle text-primary"></i>
      <span class="small">编辑模式：拖动面板卡片调整顺序，卡片右上角可改宽度、编辑数据源或删除；完成后点击「保存布局」。</span>
    </div>

    <div v-if="!panels.length" class="card">
      <div class="empty-state py-5">
        <i class="bi bi-grid-1x2"></i>
        <p>{{ editing ? '当前看板没有面板，点击「添加面板」开始配置' : '当前看板没有面板，或尚未创建看板' }}</p>
      </div>
    </div>

    <div class="row g-3">
      <div
        v-for="(p, idx) in panels"
        :key="p.id || 'panel-' + idx"
        :class="[panelClass(p), { 'panel-dragging': dragIndex === idx, 'panel-drop-target': dropIndex === idx && dragIndex !== idx }]"
        :draggable="editing"
        @dragstart="onDragStart(idx, $event)"
        @dragover.prevent="onDragOver(idx)"
        @dragleave="onDragLeave(idx)"
        @drop.prevent="onDrop(idx)"
        @dragend="onDragEnd"
      >
        <div class="card h-100">
          <div class="card-header d-flex justify-content-between align-items-center gap-2">
            <span class="d-flex align-items-center gap-2 text-truncate">
              <i v-if="editing" class="bi bi-grip-vertical panel-handle" title="按住拖动调整顺序"></i>
              <span class="text-truncate">{{ p.title || p.metricKey || '未命名面板' }}</span>
            </span>
            <span v-if="!editing" class="mono text-muted-3 text-nowrap">{{ p.type === 'stat' ? '' : (p.latest ?? '—') }}</span>
            <span v-else class="d-flex align-items-center gap-1">
              <button class="btn btn-light btn-sm border" title="上移" :disabled="idx === 0" @click="move(idx, -1)"><i class="bi bi-arrow-up"></i></button>
              <button class="btn btn-light btn-sm border" title="下移" :disabled="idx === panels.length - 1" @click="move(idx, 1)"><i class="bi bi-arrow-down"></i></button>
              <select class="form-select form-select-sm" style="width: 88px" :value="Number(p.span || 6)" title="面板宽度" @change="setSpan(idx, $event.target.value)">
                <option v-for="w in WIDTHS" :key="w.span" :value="w.span">{{ w.label }}</option>
              </select>
              <button class="btn btn-light btn-sm border" title="编辑面板" @click="openPanel(idx)"><i class="bi bi-sliders"></i></button>
              <button class="btn btn-light btn-sm border text-danger" title="删除面板" @click="removePanel(idx)"><i class="bi bi-trash"></i></button>
            </span>
          </div>
          <div class="p-2" :class="{ 'panel-body-locked': editing }">
            <div v-if="p.error" class="empty-state"><i class="bi bi-exclamation-triangle"></i>{{ p.error }}</div>
            <ChartBox v-else-if="(p.series || []).length" :option="panelOption(p)" height="220px" />
            <ChartBox v-else-if="(p.rows || []).length" :option="barOption(p)" height="220px" />
            <div v-else-if="typeof p.value === 'number'" class="stat-value px-2 py-3">{{ p.value }}</div>
            <div v-else class="empty-state"><i class="bi bi-graph-up"></i>暂无数据</div>
          </div>
        </div>
      </div>
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '看板设置' : '新建看板'" width="560px" @confirm="saveDashboard">
      <div class="row g-2">
        <div class="col-8"><label class="form-label">看板名称 *</label><input v-model="form.name" class="form-control" /></div>
        <div class="col-4">
          <label class="form-label">共享</label>
          <select v-model.number="form.shared" class="form-select"><option :value="1">共享</option><option :value="0">私有</option></select>
        </div>
        <div class="col-12"><div class="form-text">面板通过「添加面板」按需配置，无需手写配置内容。</div></div>
      </div>
    </ModalDialog>

    <ModalDialog v-model="showPanel" :title="panelIndex === null ? '添加面板' : '编辑面板'" width="640px" @confirm="savePanel">
      <div class="row g-2">
        <div class="col-8"><label class="form-label">面板标题 *</label><input v-model="panelForm.title" class="form-control" placeholder="如 在线主机数" /></div>
        <div class="col-4">
          <label class="form-label">宽度</label>
          <select v-model.number="panelForm.span" class="form-select">
            <option v-for="w in WIDTHS" :key="w.span" :value="w.span">{{ w.label }}</option>
          </select>
        </div>
        <div class="col-6">
          <label class="form-label">展示类型</label>
          <select v-model="panelForm.type" class="form-select">
            <option value="stat">数值卡</option>
            <option value="line">折线图</option>
            <option value="bar">柱状图</option>
          </select>
        </div>
        <div class="col-6">
          <label class="form-label">数据来源</label>
          <select v-model="panelForm.kind" class="form-select">
            <option value="overview">概览指标</option>
            <option value="metric">指标序列</option>
          </select>
        </div>

        <template v-if="panelForm.kind === 'overview'">
          <div class="col-12">
            <label class="form-label">概览指标</label>
            <select v-model="panelForm.field" class="form-select">
              <option v-for="f in OVERVIEW_FIELDS" :key="f.value" :value="f.value">{{ f.label }}（{{ f.value }}）</option>
            </select>
            <div class="form-text">概览指标由平台实时汇总，数值卡展示当前值，Top 榜单以柱状图展示。</div>
          </div>
        </template>

        <template v-else>
          <div class="col-4">
            <label class="form-label">对象类型</label>
            <select v-model="panelForm.objectType" class="form-select" @change="onObjectTypeChange">
              <option value="HOST">主机</option>
              <option value="COMPONENT">中间件</option>
            </select>
          </div>
          <div class="col-8">
            <label class="form-label">监控对象</label>
            <select v-model="panelForm.objectId" class="form-select">
              <option value="">请选择对象</option>
              <option v-for="o in objectOptions" :key="o.id" :value="String(o.id)">{{ o.label }}</option>
            </select>
          </div>
          <div class="col-12">
            <label class="form-label">指标</label>
            <select v-model="panelForm.metricKey" class="form-select">
              <option value="">请选择指标</option>
              <option v-for="m in metricOptions" :key="m.metricKey" :value="m.metricKey">{{ m.name || m.metricKey }}（{{ m.metricKey }}）</option>
            </select>
          </div>
        </template>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { componentApi, dashboardApi, hostApi, metricApi } from '../api'
import ChartBox from '../components/ChartBox.vue'
import ModalDialog from '../components/ModalDialog.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const WIDTHS = [
  { span: 3, label: '1/4 宽' },
  { span: 4, label: '1/3 宽' },
  { span: 6, label: '1/2 宽' },
  { span: 8, label: '2/3 宽' },
  { span: 12, label: '整行' }
]

const OVERVIEW_FIELDS = [
  { value: 'hosts.total', label: '主机总数' },
  { value: 'hosts.online', label: '在线主机数' },
  { value: 'hosts.offline', label: '离线主机数' },
  { value: 'components.total', label: '中间件总数' },
  { value: 'components.running', label: '运行中中间件' },
  { value: 'components.stopped', label: '已停止中间件' },
  { value: 'alerts.active', label: '活动告警数' },
  { value: 'collection.tasks', label: '采集任务数' },
  { value: 'collection.enabled', label: '启用中的采集任务' },
  { value: 'topHosts', label: 'CPU 使用率 Top 主机' }
]

const dashboards = ref([])
const currentId = ref(null)
const panels = ref([])
const hours = ref(24)
const editing = ref(false)
const showForm = ref(false)
const showPanel = ref(false)
const panelIndex = ref(null)
const form = reactive({ id: null, name: '', shared: 1 })
const panelForm = reactive({
  title: '', type: 'stat', span: 3, kind: 'overview', field: 'hosts.online',
  objectType: 'HOST', objectId: '', metricKey: ''
})
const hosts = ref([])
const components = ref([])
const definitions = ref([])
const dragIndex = ref(null)
const dropIndex = ref(null)

const objectOptions = computed(() => {
  if (panelForm.objectType === 'COMPONENT') {
    return components.value.map((c) => ({ id: c.id, label: `${c.name}（${c.type || '组件'} · ${c.ip || ''}:${c.port || ''}）` }))
  }
  return hosts.value.map((h) => ({ id: h.id, label: `${h.hostname}（${h.ip || '—'}）` }))
})

const metricOptions = computed(() => {
  const type = panelForm.objectType
  const list = definitions.value.filter((d) => !d.objectType || d.objectType === type)
  return list.length ? list : definitions.value
})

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

function onDragStart (idx, event) {
  dragIndex.value = idx
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('text/plain', String(idx))
  }
}

function onDragOver (idx) {
  if (dragIndex.value === null) return
  dropIndex.value = idx
}

function onDragLeave (idx) {
  if (dropIndex.value === idx) dropIndex.value = null
}

function onDrop (idx) {
  const from = dragIndex.value
  dragIndex.value = null
  dropIndex.value = null
  if (from === null || from === idx) return
  const list = panels.value.slice()
  const [moved] = list.splice(from, 1)
  list.splice(idx, 0, moved)
  panels.value = list
}

function onDragEnd () {
  dragIndex.value = null
  dropIndex.value = null
}

function move (idx, delta) {
  const target = idx + delta
  if (target < 0 || target >= panels.value.length) return
  const list = panels.value.slice()
  const [moved] = list.splice(idx, 1)
  list.splice(target, 0, moved)
  panels.value = list
}

function setSpan (idx, value) {
  panels.value[idx].span = Number(value)
}

function removePanel (idx) {
  panels.value.splice(idx, 1)
}

function toggleEdit () {
  editing.value = !editing.value
  if (!editing.value) render()
}

function onSwitch () {
  editing.value = false
  render()
}

function openCreate () {
  Object.assign(form, { id: null, name: '', shared: 1 })
  showForm.value = true
}

function openSettings () {
  const current = dashboards.value.find((d) => d.id === currentId.value)
  if (!current) return
  Object.assign(form, { id: current.id, name: current.name, shared: current.shared ?? 1 })
  showForm.value = true
}

function openPanel (idx = null) {
  panelIndex.value = idx
  if (idx === null) {
    Object.assign(panelForm, {
      title: '', type: 'stat', span: 3, kind: 'overview', field: 'hosts.online',
      objectType: 'HOST', objectId: hosts.value[0] ? String(hosts.value[0].id) : '', metricKey: ''
    })
  } else {
    const p = panels.value[idx]
    const query = p.query || {}
    const kind = query.kind === 'metric' || p.metricKey ? 'metric' : 'overview'
    Object.assign(panelForm, {
      title: p.title || '',
      type: p.type || 'line',
      span: Number(p.span || 6),
      kind,
      field: query.field || 'hosts.online',
      objectType: p.objectType || query.objectType || 'HOST',
      objectId: (p.objectId || query.objectId) ? String(p.objectId || query.objectId) : '',
      metricKey: p.metricKey || query.metricKey || ''
    })
  }
  showPanel.value = true
}

function onObjectTypeChange () {
  panelForm.objectId = ''
  panelForm.metricKey = ''
}

function savePanel () {
  if (!panelForm.title) { toast('请填写面板标题', 'warning'); return }
  if (panelForm.kind === 'metric' && (!panelForm.objectId || !panelForm.metricKey)) {
    toast('请选择监控对象与指标', 'warning')
    return
  }
  const base = {
    id: panelIndex.value === null ? `p${Date.now()}` : (panels.value[panelIndex.value].id || `p${Date.now()}`),
    type: panelForm.type,
    title: panelForm.title,
    span: Number(panelForm.span)
  }
  const definition = panelForm.kind === 'overview'
    ? { ...base, query: { kind: 'overview', field: panelForm.field } }
    : { ...base, objectType: panelForm.objectType, objectId: String(panelForm.objectId), metricKey: panelForm.metricKey }
  if (panelIndex.value === null) panels.value.push(definition)
  else panels.value.splice(panelIndex.value, 1, definition)
  showPanel.value = false
}

function cleanPanel (p) {
  const out = { id: p.id, type: p.type || 'line', title: p.title || '', span: Number(p.span || 6) }
  if (p.query && p.query.kind) out.query = { ...p.query }
  if (p.metricKey) {
    out.metricKey = p.metricKey
    out.objectType = p.objectType || 'HOST'
    out.objectId = String(p.objectId || '')
  }
  return out
}

async function loadList () {
  try {
    dashboards.value = await dashboardApi.list()
    if (!dashboards.value.length) { panels.value = []; return }
    if (!currentId.value || !dashboards.value.some((d) => d.id === currentId.value)) {
      currentId.value = dashboards.value[0].id
    }
    await render()
  } catch (e) { toast(e.message, 'danger') }
}

async function render () {
  if (!currentId.value) { panels.value = []; return }
  try {
    const to = Date.now()
    const from = to - hours.value * 3600 * 1000
    const data = await dashboardApi.render(currentId.value, from, to)
    panels.value = (data.panels || []).map((p) => ({ ...p }))
  } catch (e) {
    panels.value = []
    toast(e.message, 'danger')
  }
}

async function saveDashboard () {
  if (!form.name) { toast('看板名称必填', 'warning'); return }
  try {
    const saved = await dashboardApi.save({ ...form })
    toast('已保存', 'success')
    showForm.value = false
    if (saved && saved.id) currentId.value = saved.id
    await loadList()
  } catch (e) { toast(e.message, 'danger') }
}

async function saveLayout () {
  if (!currentId.value) return
  const current = dashboards.value.find((d) => d.id === currentId.value) || {}
  const payload = panels.value.map(cleanPanel)
  try {
    await dashboardApi.save({
      id: currentId.value,
      name: current.name,
      shared: current.shared ?? 1,
      panels: JSON.stringify(payload),
      layout: JSON.stringify({ panels: payload })
    })
    toast('布局已保存', 'success')
    editing.value = false
    await loadList()
  } catch (e) { toast(e.message, 'danger') }
}

async function removeDashboard () {
  if (!currentId.value) return
  const current = dashboards.value.find((d) => d.id === currentId.value)
  if (!confirm(`删除看板 ${current?.name || ''}？`)) return
  try {
    await dashboardApi.remove(currentId.value)
    toast('已删除', 'success')
    editing.value = false
    currentId.value = null
    await loadList()
  } catch (e) { toast(e.message, 'danger') }
}

async function loadRefs () {
  const [hostList, componentList, definitionList] = await Promise.all([
    hostApi.all().catch(() => []),
    componentApi.all().catch(() => []),
    metricApi.allDefinitions().catch(() => [])
  ])
  hosts.value = hostList || []
  components.value = componentList || []
  definitions.value = definitionList || []
}

onMounted(async () => {
  await loadRefs()
  await loadList()
})
</script>

<style scoped>
.panel-handle {
  cursor: grab;
  color: var(--mon-text-3, #8a94a6);
}
.panel-handle:active {
  cursor: grabbing;
}
.panel-dragging {
  opacity: 0.45;
}
.panel-drop-target :deep(.card) {
  outline: 2px dashed var(--mon-accent, #2e6ba8);
  outline-offset: 2px;
}
.panel-body-locked {
  pointer-events: none;
  user-select: none;
}
</style>