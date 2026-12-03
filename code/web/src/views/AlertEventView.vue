<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">告警事件</h1>
        <p class="page-subtitle">活动告警 {{ stats.active ?? 0 }} 条，共 {{ total }} 条记录</p>
      </div>
      <div class="d-flex gap-2">
        <span class="text-muted-3 align-self-center">{{ autoRefresh ? '自动刷新中（30s）' : '自动刷新已暂停' }}</span>
        <button class="btn btn-outline-secondary btn-sm" @click="toggleAuto">{{ autoRefresh ? '暂停' : '开启' }}</button>
        <button class="btn btn-outline-primary btn-sm" @click="load"><i class="bi bi-arrow-clockwise"></i> 刷新</button>
      </div>
    </div>

    <div class="row g-3 section-gap">
      <div v-for="lvl in ['P1', 'P2', 'P3', 'P4']" :key="lvl" class="col-6 col-lg-3">
        <div class="card stat-card">
          <div class="stat-label">{{ lvl }} 活动告警</div>
          <div class="stat-value" :class="{ 'text-danger': (stats.byLevel?.[lvl] ?? 0) > 0 }">{{ stats.byLevel?.[lvl] ?? 0 }}</div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="filter-bar">
        <input v-model="filters.keyword" class="form-control form-control-sm" placeholder="规则 / 对象" @keyup.enter="reload" />
        <select v-model="filters.status" class="form-select form-select-sm" @change="reload">
          <option value="">全部状态</option>
          <option value="PENDING">待确认</option><option value="FIRING">告警中</option>
          <option value="ACK">已确认</option><option value="RESOLVED">已恢复</option><option value="CLOSED">已关闭</option>
        </select>
        <select v-model="filters.level" class="form-select form-select-sm" @change="reload">
          <option value="">全部级别</option>
          <option value="P1">P1</option><option value="P2">P2</option><option value="P3">P3</option><option value="P4">P4</option>
        </select>
        <button class="btn btn-primary btn-sm" @click="reload">查询</button>
      </div>
      <table class="table table-hover">
        <thead>
          <tr><th>级别</th><th>规则</th><th>对象</th><th>指标</th><th class="text-end">当前值</th><th class="text-end">阈值</th>
            <th>状态</th><th>首次发生</th><th>最近发生</th><th>通知次数</th><th class="text-end">操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="a in rows" :key="a.id" :class="{ 'row-firing': a.status === 'FIRING' }">
            <td><StatusBadge :value="a.level" kind="level" /></td>
            <td>{{ a.ruleName }}</td>
            <td>{{ a.objectName || a.objectId }}</td>
            <td class="mono">{{ a.metricKey }}</td>
            <td class="text-end">{{ a.value ?? '—' }}</td>
            <td class="text-end">{{ a.threshold ?? '—' }}</td>
            <td><StatusBadge :value="a.status" kind="alert" /></td>
            <td class="text-muted-3">{{ formatDateTime(a.firstAt) }}</td>
            <td class="text-muted-3">{{ formatDateTime(a.lastAt) }}</td>
            <td>{{ a.notifyCount ?? 0 }}</td>
            <td class="text-end">
              <button v-if="a.status !== 'ACK' && a.status !== 'CLOSED'" class="btn btn-outline-primary btn-sm me-1" @click="ack(a)">确认</button>
              <button v-if="a.status !== 'CLOSED'" class="btn btn-outline-secondary btn-sm" @click="openClose(a)">关闭</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="11"><div class="empty-state"><i class="bi bi-shield-check"></i>没有符合条件的告警</div></td></tr>
        </tbody>
      </table>
      <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="load" @update:size="reload" />
    </div>

    <ModalDialog v-model="showClose" title="关闭告警" @confirm="submitClose">
      <label class="form-label">关闭说明</label>
      <textarea v-model="closeNote" class="form-control" rows="3" placeholder="如：已人工处理 / 误报"></textarea>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { alertApi } from '../api'
import AppPagination from '../components/AppPagination.vue'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const stats = ref({})
const autoRefresh = ref(true)
const showClose = ref(false)
const closeNote = ref('')
const current = ref(null)
const filters = reactive({ keyword: '', status: '', level: '' })
let timer = null

async function load () {
  try {
    const data = await alertApi.page({ page: page.value, size: size.value, ...filters })
    rows.value = data.records || []
    total.value = data.total || 0
    stats.value = await alertApi.stats()
  } catch (e) { toast(e.message, 'danger') }
}

function reload () { page.value = 1; load() }

function toggleAuto () {
  autoRefresh.value = !autoRefresh.value
  setupTimer()
}

function setupTimer () {
  clearInterval(timer)
  if (autoRefresh.value) timer = setInterval(load, 30000)
}

async function ack (a) {
  try {
    await alertApi.ack(a.id)
    toast('已确认', 'success')
    load()
  } catch (e) { toast(e.message, 'danger') }
}

function openClose (a) {
  current.value = a
  closeNote.value = ''
  showClose.value = true
}

async function submitClose () {
  try {
    await alertApi.close(current.value.id, closeNote.value)
    toast('已关闭', 'success')
    showClose.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}

onMounted(() => { load(); setupTimer() })
onBeforeUnmount(() => clearInterval(timer))
</script>

<style scoped>
.filter-bar { display: flex; gap: 8px; padding: 10px 14px; border-bottom: 1px solid var(--mon-border); flex-wrap: wrap; }
.filter-bar .form-control, .filter-bar .form-select { width: 150px; }
.row-firing { background: #fdf5f5; }
</style>