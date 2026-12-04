<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">版本与生命周期</h1>
        <p class="page-subtitle">操作系统与中间件版本 EOL 跟踪</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增版本条目</button>
    </div>

    <div class="page-subtitle mb-2">统计口径：已纳管主机的操作系统版本 EOL 风险分布</div>
    <div class="row g-3 section-gap">
      <div v-for="item in eolCards" :key="item.key" class="col-6 col-lg">
        <div class="card stat-card">
          <div class="stat-label">{{ item.label }}</div>
          <div class="stat-value" :class="item.cls">{{ item.value }}</div>
          <div class="stat-hint">{{ item.hint }}</div>
        </div>
      </div>
    </div>

    <div class="card section-gap">
      <div class="card-header d-flex justify-content-between align-items-center">
        <span>生命周期条目</span>
        <select v-model="productType" class="form-select form-select-sm" style="width: 160px" @change="load">
          <option value="">全部类型</option>
          <option value="OS">操作系统</option>
          <option value="MIDDLEWARE">中间件</option>
          <option value="DATABASE">数据库</option>
        </select>
      </div>
      <table class="table table-hover">
        <thead><tr><th>类型</th><th>产品</th><th>版本</th><th>EOL 日期</th><th>状态</th><th>来源</th><th>备注</th><th class="text-end">操作</th></tr></thead>
        <tbody>
          <tr v-for="e in entries" :key="e.id">
            <td>{{ e.productType }}</td>
            <td>{{ e.product }}</td>
            <td class="mono">{{ e.version }}</td>
            <td>{{ fmtDate(e.eolDate) }}</td>
            <td><span class="badge" :class="eolClass(e)">{{ eolText(e) }}</span></td>
            <td class="text-truncate" style="max-width: 220px">{{ e.sourceUrl || '—' }}</td>
            <td>{{ e.remark || '—' }}</td>
            <td class="text-end"><button class="btn btn-outline-danger btn-sm" @click="remove(e)">删除</button></td>
          </tr>
          <tr v-if="!entries.length"><td colspan="8"><div class="empty-state"><i class="bi bi-calendar-event"></i>暂无生命周期数据</div></td></tr>
        </tbody>
      </table>
    </div>

    <ModalDialog v-model="showForm" title="新增版本条目" @confirm="save">
      <div class="row g-2">
        <div class="col-6">
          <label class="form-label">类型</label>
          <select v-model="form.productType" class="form-select">
            <option value="OS">操作系统</option><option value="MIDDLEWARE">中间件</option><option value="DATABASE">数据库</option>
          </select>
        </div>
        <div class="col-6"><label class="form-label">产品 *</label><input v-model="form.product" class="form-control" placeholder="CentOS / Tomcat" /></div>
        <div class="col-6"><label class="form-label">版本 *</label><input v-model="form.version" class="form-control" placeholder="7.9 / 9.0.85" /></div>
        <div class="col-6"><label class="form-label">EOL 日期</label><input v-model="form.eolDate" type="date" class="form-control" /></div>
        <div class="col-12"><label class="form-label">来源地址</label><input v-model="form.sourceUrl" class="form-control" /></div>
        <div class="col-12"><label class="form-label">备注</label><input v-model="form.remark" class="form-control" /></div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { lifecycleApi } from '../api'
import ModalDialog from '../components/ModalDialog.vue'
import { toast } from '../components/toast'

const entries = ref([])
const productType = ref('')
const summary = ref({})
const showForm = ref(false)
const form = reactive({ productType: 'OS', product: '', version: '', eolDate: '', sourceUrl: '', remark: '' })

const eolCards = computed(() => {
  const b = summary.value.buckets || {}
  return [
    { key: 'EXPIRED', label: '已过期', value: b.EXPIRED ?? 0, cls: 'text-danger', hint: '已超出厂商支持期限' },
    { key: 'WITHIN_90D', label: '90 天内到期', value: b.WITHIN_90D ?? 0, cls: 'text-warning', hint: '需尽快安排升级' },
    { key: 'WITHIN_180D', label: '180 天内到期', value: b.WITHIN_180D ?? 0, cls: '', hint: '纳入升级计划' },
    { key: 'SUPPORTED', label: '支持中', value: b.SUPPORTED ?? 0, cls: 'text-success', hint: '在支持周期内' },
    { key: 'UNKNOWN', label: '未知 EOL', value: b.UNKNOWN ?? 0, cls: 'text-muted', hint: '厂商未公布支持期限' }
  ]
})

function daysLeft (e) {
  if (!e.eolDate) return null
  return Math.ceil((new Date(e.eolDate).getTime() - Date.now()) / 86400000)
}

const STATUS_TEXT = { SUPPORTED: '支持中', EOL: '已过期', EOL_SOON: '即将到期', UNKNOWN: '未知' }

function fmtDate (v) {
  if (!v) return '—'
  return String(v).slice(0, 10)
}

function eolText (e) {
  if (e.eolStatus) return STATUS_TEXT[e.eolStatus] || e.eolStatus
  const d = daysLeft(e)
  if (d === null) return '未知'
  if (d < 0) return '已过期'
  if (d <= 90) return `${d} 天到期`
  return '支持中'
}

function eolClass (e) {
  const d = daysLeft(e)
  if (e.eolStatus === 'EOL' || (d !== null && d < 0)) return 'badge-soft-danger'
  if (e.eolStatus === 'SUPPORTED') return 'badge-soft-success'
  if (d === null) return 'badge-soft-muted'
  if (d <= 90) return 'badge-soft-warning'
  return 'badge-soft-success'
}

async function load () {
  try {
    entries.value = await lifecycleApi.entries(productType.value || undefined)
    summary.value = await lifecycleApi.eolSummary()
  } catch (e) { toast(e.message, 'danger') }
}

function openCreate () { showForm.value = true }

async function save () {
  if (!form.product || !form.version) { toast('产品与版本必填', 'warning'); return }
  try {
    await lifecycleApi.saveEntry({ ...form, eolDate: form.eolDate || null })
    toast('已保存', 'success')
    showForm.value = false
    form.product = ''
    form.version = ''
    form.eolDate = ''
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function remove (e) {
  if (!confirm(`删除 ${e.product} ${e.version}？`)) return
  try {
    await lifecycleApi.removeEntry(e.id)
    load()
  } catch (err) { toast(err.message, 'danger') }
}

onMounted(load)
</script>