<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">报表中心</h1>
        <p class="page-subtitle">资产、告警、版本类报表的生成与下载</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新建报表任务</button>
    </div>

    <div class="row g-3 section-gap">
      <div v-for="t in templates" :key="t.id" class="col-6 col-lg-3">
        <div class="card stat-card">
          <div class="stat-label">{{ typeLabel(t.type) }}</div>
          <div class="fw-600">{{ t.name }}</div>
          <div class="stat-hint">{{ t.enabled === 1 ? '可用' : '停用' }}</div>
        </div>
      </div>
    </div>

    <div class="card section-gap">
      <div class="card-header">报表任务</div>
      <table class="table table-hover">
        <thead><tr><th>任务名称</th><th>模板</th><th>状态</th><th>大小</th><th>创建时间</th><th>完成时间</th><th class="text-end">操作</th></tr></thead>
        <tbody>
          <tr v-for="t in tasks" :key="t.id">
            <td>{{ t.name }}</td>
            <td>{{ templateName(t.templateId) }}</td>
            <td><StatusBadge :value="t.status" kind="run" /></td>
            <td>{{ formatSize(t.fileSize) }}</td>
            <td class="text-muted-3">{{ formatDateTime(t.createdAt) }}</td>
            <td class="text-muted-3">{{ formatDateTime(t.finishedAt) }}</td>
            <td class="text-end">
              <button class="btn btn-outline-primary btn-sm me-1" @click="generate(t)">生成</button>
              <button class="btn btn-outline-secondary btn-sm me-1" :disabled="!t.filePath" @click="download(t)">下载</button>
              <button class="btn btn-outline-danger btn-sm" @click="removeTask(t)">删除</button>
            </td>
          </tr>
          <tr v-if="!tasks.length"><td colspan="7"><div class="empty-state"><i class="bi bi-file-earmark-text"></i>暂无报表任务</div></td></tr>
        </tbody>
      </table>
      <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="loadTasks" @update:size="reload" />
    </div>

    <div class="card">
      <div class="card-header">订阅（定时生成）</div>
      <table class="table">
        <thead><tr><th>名称</th><th>模板</th><th>Cron</th><th>接收人</th><th>状态</th><th>最近执行</th><th class="text-end">操作</th></tr></thead>
        <tbody>
          <tr v-for="s in subscriptions" :key="s.id">
            <td>{{ s.name }}</td>
            <td>{{ templateName(s.templateId) }}</td>
            <td class="mono">{{ s.cron }}</td>
            <td>{{ s.receivers || '—' }}</td>
            <td><StatusBadge :value="s.enabled === 1" kind="enabled" /></td>
            <td class="text-muted-3">{{ formatDateTime(s.lastRunAt) }}</td>
            <td class="text-end"><button class="btn btn-outline-danger btn-sm" @click="removeSub(s)">删除</button></td>
          </tr>
          <tr v-if="!subscriptions.length"><td colspan="7" class="text-center text-muted-3 py-3">暂无订阅</td></tr>
        </tbody>
      </table>
    </div>

    <ModalDialog v-model="showForm" title="新建报表任务" @confirm="save">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">任务名称 *</label><input v-model="form.name" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">报表模板</label>
          <select v-model.number="form.templateId" class="form-select">
            <option v-for="t in templates" :key="t.id" :value="t.id">{{ t.name }}</option>
          </select>
        </div>
        <div class="col-12">
          <label class="form-label">报表参数</label>
          <KeyValueEditor v-model="form.params" :presets="reportPresets" hint="按模板需要填写筛选条件，留空表示全部。" />
        </div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { reportApi } from '../api'
import http from '../api/http'
import AppPagination from '../components/AppPagination.vue'
import KeyValueEditor from '../components/KeyValueEditor.vue'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const templates = ref([])
const tasks = ref([])
const subscriptions = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const showForm = ref(false)
const form = reactive({ name: '', templateId: null, params: '{}' })

function templateName (id) {
  return templates.value.find((t) => t.id === id)?.name || '—'
}

const REPORT_PRESETS = {
  HOST: [
    { key: 'bizSystem', label: '业务系统' },
    { key: 'osType', label: '操作系统类型' },
    { key: 'status', label: '状态' }
  ],
  COMPONENT: [
    { key: 'type', label: '中间件类型' },
    { key: 'status', label: '状态' }
  ],
  ALERT: [
    { key: 'level', label: '告警级别' },
    { key: 'from', label: '开始时间' },
    { key: 'to', label: '结束时间' }
  ],
  OS_VERSION: [
    { key: 'product', label: '产品' },
    { key: 'eolBucket', label: '生命周期区间' }
  ]
}

const reportPresets = computed(() => {
  const template = templates.value.find((t) => t.id === form.templateId)
  return REPORT_PRESETS[template?.type] || []
})

const TYPE_LABELS = {
  HOST: '主机清单',
  COMPONENT: '中间件清单',
  ALERT: '告警汇总',
  OS_VERSION: '操作系统版本与生命周期'
}

function typeLabel (type) {
  return TYPE_LABELS[type] || type || '—'
}

function formatSize (bytes) {
  if (!bytes) return '—'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

async function loadTasks () {
  try {
    const data = await reportApi.tasks({ page: page.value, size: size.value })
    tasks.value = data.records || []
    total.value = data.total || 0
  } catch (e) { toast(e.message, 'danger') }
}

function reload () { page.value = 1; loadTasks() }

async function loadRefs () {
  templates.value = await reportApi.templates().catch(() => [])
  subscriptions.value = await reportApi.subscriptions().catch(() => [])
  if (!form.templateId && templates.value.length) form.templateId = templates.value[0].id
}

function openCreate () {
  form.name = ''
  form.params = '{}'
  if (templates.value.length) form.templateId = templates.value[0].id
  showForm.value = true
}

async function save () {
  if (!form.name) { toast('任务名称必填', 'warning'); return }
  try {
    await reportApi.createTask({ ...form })
    toast('已创建', 'success')
    showForm.value = false
    loadTasks()
  } catch (e) { toast(e.message, 'danger') }
}

async function generate (t) {
  try {
    await reportApi.generate(t.id)
    toast('报表已生成', 'success')
    loadTasks()
  } catch (e) { toast(e.message, 'danger') }
}

async function download (t) {
  try {
    const res = await http.get(`/reports/tasks/${t.id}/download`, { responseType: 'blob' })
    const blob = new Blob([res])
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `${t.name}.xlsx`
    a.click()
    URL.revokeObjectURL(url)
  } catch (e) { toast(e.message || '下载失败', 'danger') }
}

async function removeTask (t) {
  if (!confirm(`删除任务 ${t.name}？`)) return
  try { await reportApi.removeTask(t.id); loadTasks() } catch (e) { toast(e.message, 'danger') }
}

async function removeSub (s) {
  if (!confirm(`删除订阅 ${s.name}？`)) return
  try { await reportApi.removeSubscription(s.id); loadRefs() } catch (e) { toast(e.message, 'danger') }
}

onMounted(async () => { await loadRefs(); loadTasks() })
</script>

<style scoped>
.fw-600 { font-weight: 600; font-size: 13px; }
</style>