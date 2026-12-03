<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">系统参数</h1>
        <p class="page-subtitle">平台运行参数配置</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增参数</button>
    </div>

    <div class="card">
      <table class="table table-hover">
        <thead><tr><th>参数键</th><th>参数值</th><th>说明</th><th>更新时间</th><th class="text-end">操作</th></tr></thead>
        <tbody>
          <tr v-for="c in rows" :key="c.id">
            <td class="mono">{{ c.cfgKey }}</td>
            <td class="mono text-truncate" style="max-width: 280px">{{ c.cfgValue }}</td>
            <td>{{ c.remark || '—' }}</td>
            <td class="text-muted-3">{{ formatDateTime(c.updatedAt) }}</td>
            <td class="text-end">
              <button class="btn btn-outline-secondary btn-sm me-1" @click="openEdit(c)">编辑</button>
              <button class="btn btn-outline-danger btn-sm" @click="remove(c)">删除</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="5"><div class="empty-state"><i class="bi bi-gear"></i>暂无系统参数</div></td></tr>
        </tbody>
      </table>
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '编辑参数' : '新增参数'" @confirm="save">
      <div class="row g-2">
        <div class="col-12"><label class="form-label">参数键 *</label><input v-model="form.cfgKey" class="form-control mono" /></div>
        <div class="col-12"><label class="form-label">参数值</label><textarea v-model="form.cfgValue" class="form-control mono" rows="3"></textarea></div>
        <div class="col-12"><label class="form-label">说明</label><input v-model="form.remark" class="form-control" /></div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { configApi } from '../api'
import ModalDialog from '../components/ModalDialog.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const rows = ref([])
const showForm = ref(false)
const form = reactive({ id: null, cfgKey: '', cfgValue: '', remark: '' })

async function load () {
  try { rows.value = await configApi.list() } catch (e) { toast(e.message, 'danger') }
}

function openCreate () {
  Object.assign(form, { id: null, cfgKey: '', cfgValue: '', remark: '' })
  showForm.value = true
}

function openEdit (c) {
  Object.assign(form, c)
  showForm.value = true
}

async function save () {
  if (!form.cfgKey) { toast('参数键必填', 'warning'); return }
  try {
    await configApi.save({ ...form })
    toast('已保存', 'success')
    showForm.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function remove (c) {
  if (!confirm(`删除参数 ${c.cfgKey}？`)) return
  try { await configApi.remove(c.id); load() } catch (e) { toast(e.message, 'danger') }
}

onMounted(load)
</script>