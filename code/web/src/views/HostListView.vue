<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">主机管理</h1>
        <p class="page-subtitle">共 {{ total }} 台主机，在线 {{ stats.online ?? 0 }} 台</p>
      </div>
      <div class="d-flex gap-2">
        <button class="btn btn-outline-primary btn-sm" @click="load"><i class="bi bi-arrow-clockwise"></i> 刷新</button>
        <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增主机</button>
      </div>
    </div>

    <div class="card section-gap">
      <div class="filter-bar">
        <input v-model="filters.keyword" class="form-control form-control-sm" placeholder="主机名 / IP" @keyup.enter="reload" />
        <select v-model="filters.osType" class="form-select form-select-sm" @change="reload">
          <option value="">全部系统</option>
          <option value="LINUX">Linux</option>
          <option value="WINDOWS">Windows</option>
          <option value="AIX">AIX</option>
          <option value="SOLARIS">Solaris</option>
        </select>
        <select v-model="filters.status" class="form-select form-select-sm" @change="reload">
          <option value="">全部状态</option>
          <option value="ONLINE">在线</option>
          <option value="OFFLINE">离线</option>
          <option value="UNKNOWN">未知</option>
        </select>
        <input v-model="filters.bizSystem" class="form-control form-control-sm" placeholder="业务系统" @keyup.enter="reload" />
        <button class="btn btn-primary btn-sm" @click="reload">查询</button>
      </div>
      <table class="table table-hover">
        <thead>
          <tr>
            <th>主机名</th><th>IP</th><th>操作系统</th><th>业务系统</th><th>环境</th>
            <th>重要级别</th><th>采集方式</th><th>状态</th><th>最后心跳</th><th class="text-end">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="h in rows" :key="h.id">
            <td><router-link :to="`/hosts/${h.id}`">{{ h.hostname }}</router-link></td>
            <td class="mono">{{ h.ip }}</td>
            <td>{{ h.osName || h.osType }} {{ h.osVersion }}</td>
            <td>{{ h.bizSystem || '—' }}</td>
            <td>{{ h.env || '—' }}</td>
            <td>{{ h.importance || '—' }}</td>
            <td class="text-nowrap">{{ h.collectMode === 'AGENT' ? 'Agent' : '主动检查' }}</td>
            <td><StatusBadge :value="h.status" kind="host" /></td>
            <td class="text-muted-3 text-nowrap">{{ formatDateTime(h.lastHeartbeatAt) }}</td>
            <td class="text-end text-nowrap">
              <button class="btn btn-outline-secondary btn-sm me-1" @click="openEdit(h)">编辑</button>
              <button class="btn btn-outline-danger btn-sm" @click="remove(h)">删除</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="10"><div class="empty-state"><i class="bi bi-hdd-network"></i>暂无主机，请新增或等待 Agent 注册</div></td></tr>
        </tbody>
      </table>
      <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="load" @update:size="reload" />
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '编辑主机' : '新增主机'" @confirm="save">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">主机名 *</label><input v-model="form.hostname" class="form-control" /></div>
        <div class="col-6"><label class="form-label">IP 地址 *</label><input v-model="form.ip" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">操作系统类型</label>
          <select v-model="form.osType" class="form-select">
            <option value="LINUX">Linux</option><option value="WINDOWS">Windows</option>
            <option value="AIX">AIX</option><option value="SOLARIS">Solaris</option>
          </select>
        </div>
        <div class="col-6"><label class="form-label">系统名称</label><input v-model="form.osName" class="form-control" /></div>
        <div class="col-6"><label class="form-label">系统版本</label><input v-model="form.osVersion" class="form-control" /></div>
        <div class="col-6"><label class="form-label">内核版本</label><input v-model="form.kernelVersion" class="form-control" /></div>
        <div class="col-6"><label class="form-label">业务系统</label><input v-model="form.bizSystem" class="form-control" /></div>
        <div class="col-6"><label class="form-label">环境</label><input v-model="form.env" class="form-control" placeholder="PROD / UAT / DEV" /></div>
        <div class="col-6"><label class="form-label">重要级别</label><input v-model="form.importance" class="form-control" placeholder="CORE / NORMAL" /></div>
        <div class="col-6"><label class="form-label">责任人</label><input v-model="form.owner" class="form-control" /></div>
        <div class="col-6"><label class="form-label">机房</label><input v-model="form.idc" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">采集方式</label>
          <select v-model="form.collectMode" class="form-select">
            <option value="AGENT">Agent</option><option value="AGENTLESS">主动检查</option>
          </select>
        </div>
        <div class="col-4"><label class="form-label">CPU 核数</label><input v-model.number="form.cpuCores" type="number" class="form-control" /></div>
        <div class="col-4"><label class="form-label">内存 (MB)</label><input v-model.number="form.memTotalMb" type="number" class="form-control" /></div>
        <div class="col-4"><label class="form-label">磁盘 (GB)</label><input v-model.number="form.diskTotalGb" type="number" class="form-control" /></div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { hostApi } from '../api'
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
const filters = reactive({ keyword: '', osType: '', status: '', bizSystem: '' })
const showForm = ref(false)
const form = reactive({})

function resetForm (source) {
  Object.assign(form, {
    id: null, hostname: '', ip: '', osType: 'LINUX', osName: '', osVersion: '', kernelVersion: '',
    bizSystem: '', env: 'PROD', importance: 'NORMAL', owner: '', idc: '',
    collectMode: 'AGENTLESS', cpuCores: null, memTotalMb: null, diskTotalGb: null
  }, source || {})
}

async function load () {
  try {
    const data = await hostApi.page({ page: page.value, size: size.value, ...filters })
    rows.value = data.records || []
    total.value = data.total || 0
    stats.value = await hostApi.stats()
  } catch (e) {
    toast(e.message, 'danger')
  }
}

function reload () {
  page.value = 1
  load()
}

function openCreate () {
  resetForm()
  showForm.value = true
}

function openEdit (h) {
  resetForm(h)
  showForm.value = true
}

async function save () {
  if (!form.hostname || !form.ip) {
    toast('主机名与 IP 必填', 'warning')
    return
  }
  try {
    if (form.id) await hostApi.update(form.id, form)
    else await hostApi.create(form)
    toast('保存成功', 'success')
    showForm.value = false
    load()
  } catch (e) {
    toast(e.message, 'danger')
  }
}

async function remove (h) {
  if (!confirm(`确认删除主机 ${h.hostname}？`)) return
  try {
    await hostApi.remove(h.id)
    toast('已删除', 'success')
    load()
  } catch (e) {
    toast(e.message, 'danger')
  }
}

onMounted(load)
</script>

<style scoped>
.filter-bar { display: flex; gap: 8px; padding: 10px 14px; border-bottom: 1px solid var(--mon-border); flex-wrap: wrap; }
.filter-bar .form-control, .filter-bar .form-select { width: 150px; }
</style>