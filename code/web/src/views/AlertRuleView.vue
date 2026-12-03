<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">告警规则</h1>
        <p class="page-subtitle">阈值 / 基线 / 表达式 / 无数据 四类规则</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增规则</button>
    </div>

    <div class="card">
      <div class="filter-bar">
        <input v-model="filters.keyword" class="form-control form-control-sm" placeholder="规则名称" @keyup.enter="reload" />
        <select v-model="filters.ruleType" class="form-select form-select-sm" @change="reload">
          <option value="">全部类型</option>
          <option value="THRESHOLD">阈值</option><option value="BASELINE">基线</option>
          <option value="EXPRESSION">表达式</option><option value="NO_DATA">无数据</option>
        </select>
        <select v-model="filters.level" class="form-select form-select-sm" @change="reload">
          <option value="">全部级别</option>
          <option value="P1">P1</option><option value="P2">P2</option><option value="P3">P3</option><option value="P4">P4</option>
        </select>
        <select v-model="filters.enabled" class="form-select form-select-sm" @change="reload">
          <option value="">全部状态</option><option :value="1">启用</option><option :value="0">停用</option>
        </select>
        <button class="btn btn-primary btn-sm" @click="reload">查询</button>
      </div>
      <table class="table table-hover">
        <thead>
          <tr><th>规则名称</th><th>对象类型</th><th>指标</th><th>类型</th><th>条件</th><th>持续</th><th>级别</th><th>状态</th><th class="text-end">操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="r in rows" :key="r.id">
            <td>{{ r.name }}</td>
            <td>{{ r.objectType }}</td>
            <td class="mono">{{ r.metricKey || '—' }}</td>
            <td>{{ typeText(r.ruleType) }}</td>
            <td class="mono">{{ conditionText(r) }}</td>
            <td>{{ r.durationSec ? r.durationSec + ' 秒' : '—' }}</td>
            <td><StatusBadge :value="r.level" kind="level" /></td>
            <td><StatusBadge :value="r.enabled === 1" kind="enabled" /></td>
            <td class="text-end">
              <button class="btn btn-outline-secondary btn-sm me-1" @click="openEdit(r)">编辑</button>
              <button class="btn btn-outline-danger btn-sm" @click="remove(r)">删除</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="9"><div class="empty-state"><i class="bi bi-sliders"></i>暂无告警规则</div></td></tr>
        </tbody>
      </table>
      <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="load" @update:size="reload" />
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '编辑规则' : '新增规则'" width="640px" @confirm="save">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">规则名称 *</label><input v-model="form.name" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">对象类型</label>
          <select v-model="form.objectType" class="form-select"><option value="HOST">主机</option><option value="COMPONENT">中间件</option></select>
        </div>
        <div class="col-6">
          <label class="form-label">指标</label>
          <select v-model="form.metricKey" class="form-select">
            <option v-for="d in definitions" :key="d.metricKey" :value="d.metricKey">{{ d.name }} ({{ d.metricKey }})</option>
          </select>
        </div>
        <div class="col-6">
          <label class="form-label">规则类型</label>
          <select v-model="form.ruleType" class="form-select">
            <option value="THRESHOLD">阈值</option><option value="BASELINE">基线</option>
            <option value="EXPRESSION">表达式</option><option value="NO_DATA">无数据</option>
          </select>
        </div>
        <div class="col-4">
          <label class="form-label">比较符</label>
          <select v-model="form.operator" class="form-select">
            <option value="GT">&gt;</option><option value="GE">&gt;=</option>
            <option value="LT">&lt;</option><option value="LE">&lt;=</option><option value="EQ">=</option>
          </select>
        </div>
        <div class="col-4"><label class="form-label">阈值</label><input v-model.number="form.threshold" type="number" step="0.01" class="form-control" /></div>
        <div class="col-4"><label class="form-label">持续秒数</label><input v-model.number="form.durationSec" type="number" class="form-control" /></div>
        <div class="col-4">
          <label class="form-label">级别</label>
          <select v-model="form.level" class="form-select"><option>P1</option><option>P2</option><option>P3</option><option>P4</option></select>
        </div>
        <div class="col-4">
          <label class="form-label">启用</label>
          <select v-model.number="form.enabled" class="form-select"><option :value="1">启用</option><option :value="0">停用</option></select>
        </div>
        <div class="col-4"><label class="form-label">生效范围</label><input v-model="form.targetScope" class="form-control" placeholder="ALL / bizSystem=XX" /></div>
        <div class="col-12">
          <label class="form-label">表达式（EXPRESSION 类型，Aviator 语法）</label>
          <input v-model="form.expr" class="form-control mono" placeholder="cpu_usage > 80 && mem_usage > 70" />
        </div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { metricApi, ruleApi } from '../api'
import AppPagination from '../components/AppPagination.vue'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { toast } from '../components/toast'

const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const definitions = ref([])
const filters = reactive({ keyword: '', ruleType: '', level: '', enabled: '' })
const showForm = ref(false)
const form = reactive({})

const OP_TEXT = { GT: '>', GE: '>=', LT: '<', LE: '<=', EQ: '=' }
const TYPE_TEXT = { THRESHOLD: '阈值', BASELINE: '基线', EXPRESSION: '表达式', NO_DATA: '无数据' }

function typeText (t) { return TYPE_TEXT[t] || t }
function conditionText (r) {
  if (r.ruleType === 'EXPRESSION') return r.expr || '—'
  if (r.ruleType === 'NO_DATA') return '持续无数据'
  return `${OP_TEXT[r.operator] || r.operator || ''} ${r.threshold ?? ''}`
}

function resetForm (source) {
  Object.assign(form, {
    id: null, name: '', objectType: 'HOST', metricKey: 'cpu.usage', ruleType: 'THRESHOLD',
    operator: 'GT', threshold: 80, durationSec: 300, level: 'P3', expr: '', targetScope: 'ALL', enabled: 1
  }, source || {})
}

async function load () {
  try {
    const data = await ruleApi.page({ page: page.value, size: size.value, ...filters })
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e) { toast(e.message, 'danger') }
}

function reload () { page.value = 1; load() }
function openCreate () { resetForm(); showForm.value = true }
function openEdit (r) { resetForm(r); showForm.value = true }

async function save () {
  if (!form.name) { toast('规则名称必填', 'warning'); return }
  try {
    if (form.id) await ruleApi.update(form.id, form)
    else await ruleApi.create(form)
    toast('保存成功', 'success')
    showForm.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function remove (r) {
  if (!confirm(`删除规则 ${r.name}？`)) return
  try {
    await ruleApi.remove(r.id)
    load()
  } catch (e) { toast(e.message, 'danger') }
}

onMounted(async () => {
  definitions.value = await metricApi.allDefinitions().catch(() => [])
  load()
})
</script>

<style scoped>
.filter-bar { display: flex; gap: 8px; padding: 10px 14px; border-bottom: 1px solid var(--mon-border); flex-wrap: wrap; }
.filter-bar .form-control, .filter-bar .form-select { width: 150px; }
</style>