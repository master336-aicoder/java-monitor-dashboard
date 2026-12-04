<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">数据字典</h1>
        <p class="page-subtitle">共 {{ groups.length }} 组字典项</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增字典项</button>
    </div>

    <div class="row g-3">
      <div class="col-lg-3">
        <div class="card">
          <div class="card-header">字典分组</div>
          <div class="list-group list-group-flush">
            <button
              v-for="g in groups" :key="g.dictCode"
              class="list-group-item list-group-item-action d-flex justify-content-between align-items-center"
              :class="{ active: currentCode === g.dictCode }"
              @click="selectGroup(g.dictCode)"
            >
              <span>
                <span class="d-block">{{ dictText(g.dictCode) }}</span>
                <span class="mono text-muted-3" style="font-size: 11px">{{ g.dictCode }}</span>
              </span>
              <span class="badge badge-soft-muted">{{ (g.items || []).length }}</span>
            </button>
            <div v-if="!groups.length" class="empty-state"><i class="bi bi-journal-text"></i>暂无字典</div>
          </div>
        </div>
      </div>
      <div class="col-lg-9">
        <div class="card">
          <div class="card-header">{{ currentCode ? dictText(currentCode) + ' (' + currentCode + ')' : '请选择分组' }}</div>
          <table class="table table-hover">
            <thead><tr><th>值</th><th>标签</th><th>排序</th><th class="text-end">操作</th></tr></thead>
            <tbody>
              <tr v-for="d in items" :key="d.id">
                <td class="mono">{{ d.itemValue }}</td>
                <td>{{ d.itemLabel }}</td>
                <td>{{ d.sortNo ?? '—' }}</td>
                <td class="text-end">
                  <button class="btn btn-outline-secondary btn-sm me-1" @click="openEdit(d)">编辑</button>
                  <button class="btn btn-outline-danger btn-sm" @click="remove(d)">删除</button>
                </td>
              </tr>
              <tr v-if="!items.length"><td colspan="4"><div class="empty-state"><i class="bi bi-list-ul"></i>该分组暂无字典项</div></td></tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '编辑字典项' : '新增字典项'" @confirm="save">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">字典编码 *</label><input v-model="form.dictCode" class="form-control mono" /></div>
        <div class="col-6"><label class="form-label">值 *</label><input v-model="form.itemValue" class="form-control mono" /></div>
        <div class="col-6"><label class="form-label">标签 *</label><input v-model="form.itemLabel" class="form-control" /></div>
        <div class="col-6"><label class="form-label">排序</label><input v-model.number="form.sortNo" type="number" class="form-control" /></div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { dictApi } from '../api'
import ModalDialog from '../components/ModalDialog.vue'
import { toast } from '../components/toast'

const DICT_TEXT = {
  alert_level: '告警级别',
  alert_status: '告警状态',
  comp_type: '中间件类型',
  comp_status: '中间件状态',
  collect_mode: '采集方式',
  env: '环境',
  host_status: '主机状态',
  importance: '重要级别',
  os_type: '操作系统类型',
  rule_type: '规则类型'
}

function dictText (code) { return DICT_TEXT[code] || code }

const groups = ref([])
const currentCode = ref('')
const showForm = ref(false)
const form = reactive({ id: null, dictCode: '', itemValue: '', itemLabel: '', sortNo: 0 })

const items = computed(() => groups.value.find((g) => g.dictCode === currentCode.value)?.items || [])

async function load () {
  try {
    const data = await dictApi.grouped()
    const list = Array.isArray(data)
      ? data
      : Object.keys(data || {}).map((code) => ({ dictCode: code, items: data[code] || [] }))
    groups.value = list
    if (!currentCode.value && groups.value.length) currentCode.value = groups.value[0].dictCode
  } catch (e) { toast(e.message, 'danger') }
}

function selectGroup (code) { currentCode.value = code }

function openCreate () {
  Object.assign(form, { id: null, dictCode: currentCode.value, itemValue: '', itemLabel: '', sortNo: 0 })
  showForm.value = true
}

function openEdit (d) {
  Object.assign(form, d)
  showForm.value = true
}

async function save () {
  if (!form.dictCode || !form.itemValue || !form.itemLabel) { toast('编码、值、标签必填', 'warning'); return }
  try {
    await dictApi.save({ ...form })
    toast('已保存', 'success')
    showForm.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function remove (d) {
  if (!confirm(`删除字典项 ${d.itemValue}？`)) return
  try { await dictApi.remove(d.id); load() } catch (e) { toast(e.message, 'danger') }
}

onMounted(load)
</script>