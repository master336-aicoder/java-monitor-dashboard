<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">静默规则</h1>
        <p class="page-subtitle">维护窗口内命中的告警仍会记录事件，但不发送任何通知，共 {{ rows.length }} 条</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新建静默</button>
    </div>

    <div class="card">
      <table class="table table-hover">
        <thead>
          <tr><th>规则</th><th>对象类型</th><th>对象表达式</th><th>指标前缀</th><th>开始</th><th>结束</th><th>状态</th><th>原因</th><th>创建人</th><th class="text-end">操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="s in rows" :key="s.id">
            <td>{{ ruleName(s.ruleId) }}</td>
            <td>{{ s.objectType || '全部' }}</td>
            <td class="mono">{{ s.objectExpr || '*' }}</td>
            <td class="mono">{{ s.metricKey || '*' }}</td>
            <td class="text-muted-3">{{ formatDateTime(s.startAt) }}</td>
            <td class="text-muted-3">{{ formatDateTime(s.endAt) }}</td>
            <td><span class="badge-soft" :class="stateClass(s)">{{ stateLabel(s) }}</span></td>
            <td>{{ s.reason || '—' }}</td>
            <td class="text-muted-3">{{ s.createdBy || '—' }}</td>
            <td class="text-end text-nowrap">
              <button class="btn btn-outline-primary btn-sm me-1" @click="openEdit(s)">编辑</button>
              <button class="btn btn-outline-danger btn-sm" @click="remove(s)">删除</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="10"><div class="empty-state"><i class="bi bi-bell-slash"></i>暂无静默规则</div></td></tr>
        </tbody>
      </table>
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '编辑静默规则' : '新建静默规则'" @confirm="submit">
      <div class="row g-3">
        <div class="col-12">
          <label class="form-label">告警规则</label>
          <select v-model="form.ruleId" class="form-select">
            <option :value="null">匹配全部规则</option>
            <option v-for="r in rules" :key="r.id" :value="r.id">{{ r.name }}</option>
          </select>
        </div>
        <div class="col-6">
          <label class="form-label">对象类型</label>
          <select v-model="form.objectType" class="form-select">
            <option value="">全部</option><option value="HOST">主机</option><option value="COMPONENT">中间件</option>
          </select>
        </div>
        <div class="col-6">
          <label class="form-label">指标前缀</label>
          <input v-model="form.metricKey" class="form-control" placeholder="如 cpu. 留空表示全部" />
        </div>
        <div class="col-12">
          <label class="form-label">对象表达式</label>
          <input v-model="form.objectExpr" class="form-control" placeholder="如 192.168.1.11 或 1,2，* 表示全部" />
        </div>
        <div class="col-6">
          <label class="form-label">开始时间</label>
          <input v-model="form.startAt" type="datetime-local" class="form-control" />
        </div>
        <div class="col-6">
          <label class="form-label">结束时间</label>
          <input v-model="form.endAt" type="datetime-local" class="form-control" />
        </div>
        <div class="col-12">
          <label class="form-label">静默原因</label>
          <input v-model="form.reason" class="form-control" placeholder="如：版本发布窗口" />
        </div>
        <div class="col-12">
          <div class="form-check">
            <input v-model="form.enabled" class="form-check-input" type="checkbox" id="silenceEnabled" />
            <label class="form-check-label" for="silenceEnabled">启用</label>
          </div>
        </div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { alertApi, ruleApi } from '../api'
import ModalDialog from '../components/ModalDialog.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const rows = ref([])
const rules = ref([])
const showForm = ref(false)
const form = reactive(emptyForm())

function emptyForm () {
  const now = new Date()
  const later = new Date(now.getTime() + 2 * 60 * 60 * 1000)
  return {
    id: null, ruleId: null, objectType: '', objectExpr: '', metricKey: '',
    startAt: toLocalInput(now), endAt: toLocalInput(later), reason: '', enabled: true
  }
}

function toLocalInput (date) {
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function ruleName (id) {
  if (!id) return '全部规则'
  const rule = rules.value.find(r => r.id === id)
  return rule ? rule.name : `#${id}`
}

function stateLabel (s) {
  if (!s.enabled) return '已停用'
  const now = Date.now()
  const start = new Date(s.startAt).getTime()
  const end = new Date(s.endAt).getTime()
  if (now < start) return '未开始'
  if (now > end) return '已结束'
  return '静默中'
}

function stateClass (s) {
  const label = stateLabel(s)
  if (label === '静默中') return 'state-active'
  if (label === '已停用') return 'state-off'
  return 'state-idle'
}

async function load () {
  try {
    rows.value = await alertApi.silences()
    if (!rules.value.length) rules.value = await ruleApi.all()
  } catch (e) { toast(e.message, 'danger') }
}

function openCreate () {
  Object.assign(form, emptyForm())
  showForm.value = true
}

function openEdit (s) {
  Object.assign(form, {
    id: s.id,
    ruleId: s.ruleId ?? null,
    objectType: s.objectType || '',
    objectExpr: s.objectExpr || '',
    metricKey: s.metricKey || '',
    startAt: toLocalInput(new Date(s.startAt)),
    endAt: toLocalInput(new Date(s.endAt)),
    reason: s.reason || '',
    enabled: !!s.enabled
  })
  showForm.value = true
}

async function submit () {
  if (new Date(form.endAt) <= new Date(form.startAt)) {
    toast('结束时间必须晚于开始时间', 'danger')
    return
  }
  const body = {
    ruleId: form.ruleId,
    objectType: form.objectType || null,
    objectExpr: form.objectExpr || null,
    metricKey: form.metricKey || null,
    startAt: form.startAt.length === 16 ? `${form.startAt}:00` : form.startAt,
    endAt: form.endAt.length === 16 ? `${form.endAt}:00` : form.endAt,
    reason: form.reason || null,
    enabled: form.enabled ? 1 : 0
  }
  try {
    if (form.id) await alertApi.updateSilence(form.id, body)
    else await alertApi.saveSilence(body)
    toast('已保存', 'success')
    showForm.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function remove (s) {
  if (!window.confirm(`删除该静默规则？${s.reason || ''}`)) return
  try {
    await alertApi.removeSilence(s.id)
    toast('已删除', 'success')
    load()
  } catch (e) { toast(e.message, 'danger') }
}

onMounted(load)
</script>

<style scoped>
.badge-soft { border-radius: 2px; padding: 1px 6px; font-size: 12px; background: #eef2f7; color: #4a5a6a; }
.state-active { background: #fdecea; color: #b03a2e; }
.state-idle { background: #eef2f7; color: #4a5a6a; }
.state-off { background: #f1f3f5; color: #8794a3; }
</style>