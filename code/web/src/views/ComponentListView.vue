<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">中间件监控</h1>
        <p class="page-subtitle">共 {{ total }} 个实例，运行中 {{ stats.running ?? 0 }} 个</p>
      </div>
      <div class="d-flex gap-2">
        <button class="btn btn-outline-primary btn-sm" @click="showCluster = true"><i class="bi bi-diagram-3"></i> 集群</button>
        <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增实例</button>
      </div>
    </div>

    <div class="row g-3 section-gap">
      <div v-for="(count, type) in stats.byType || {}" :key="type" class="col-6 col-lg-3">
        <div class="card stat-card">
          <div class="stat-label">{{ type }}</div>
          <div class="stat-value">{{ count }}</div>
        </div>
      </div>
    </div>

    <div class="card section-gap">
      <div class="filter-bar">
        <input v-model="filters.keyword" class="form-control form-control-sm" placeholder="实例名称" @keyup.enter="reload" />
        <select v-model="filters.compType" class="form-select form-select-sm" @change="reload">
          <option value="">全部类型</option>
          <option v-for="t in compTypes" :key="t" :value="t">{{ t }}</option>
        </select>
        <select v-model="filters.status" class="form-select form-select-sm" @change="reload">
          <option value="">全部状态</option>
          <option value="RUNNING">运行中</option>
          <option value="STOPPED">已停止</option>
          <option value="DEGRADED">降级</option>
        </select>
        <button class="btn btn-primary btn-sm" @click="reload">查询</button>
      </div>
      <table class="table table-hover">
        <thead>
          <tr><th>实例名称</th><th>类型</th><th>版本</th><th>主机</th><th>端口</th><th>业务系统</th><th>状态</th><th>最近检查</th><th class="text-end">操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="c in rows" :key="c.id">
            <td>{{ c.name }}</td>
            <td>{{ c.compType }}</td>
            <td class="mono">{{ c.version || '—' }}</td>
            <td>{{ hostName(c.hostId) }}</td>
            <td class="mono">{{ c.port || '—' }}</td>
            <td>{{ c.bizSystem || '—' }}</td>
            <td><StatusBadge :value="c.status" kind="component" /></td>
            <td class="text-muted-3">{{ formatDateTime(c.lastCheckAt) }}</td>
            <td class="text-end">
              <button class="btn btn-outline-secondary btn-sm me-1" @click="openEdit(c)">编辑</button>
              <button class="btn btn-outline-danger btn-sm" @click="remove(c)">删除</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="9"><div class="empty-state"><i class="bi bi-boxes"></i>暂无中间件实例</div></td></tr>
        </tbody>
      </table>
      <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="load" @update:size="reload" />
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '编辑实例' : '新增实例'" @confirm="save">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">实例名称 *</label><input v-model="form.name" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">类型 *</label>
          <select v-model="form.compType" class="form-select">
            <option v-for="t in compTypes" :key="t" :value="t">{{ t }}</option>
          </select>
        </div>
        <div class="col-6">
          <label class="form-label">所属主机</label>
          <select v-model.number="form.hostId" class="form-select">
            <option :value="null">未绑定</option>
            <option v-for="h in hosts" :key="h.id" :value="h.id">{{ h.hostname }} ({{ h.ip }})</option>
          </select>
        </div>
        <div class="col-6"><label class="form-label">版本</label><input v-model="form.version" class="form-control" /></div>
        <div class="col-6"><label class="form-label">端口</label><input v-model.number="form.port" type="number" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">状态</label>
          <select v-model="form.status" class="form-select">
            <option value="RUNNING">运行中</option><option value="STOPPED">已停止</option><option value="DEGRADED">降级</option>
          </select>
        </div>
        <div class="col-6"><label class="form-label">业务系统</label><input v-model="form.bizSystem" class="form-control" /></div>
        <div class="col-6"><label class="form-label">环境</label><input v-model="form.env" class="form-control" /></div>
      </div>
    </ModalDialog>

    <ModalDialog v-model="showCluster" title="集群管理" width="640px" @confirm="saveCluster">
      <table class="table">
        <thead><tr><th>名称</th><th>类型</th><th>模式</th><th>业务系统</th><th class="text-end">操作</th></tr></thead>
        <tbody>
          <tr v-for="c in clusters" :key="c.id">
            <td>{{ c.name }}</td><td>{{ c.compType }}</td><td>{{ c.mode }}</td><td>{{ c.bizSystem || '—' }}</td>
            <td class="text-end"><button class="btn btn-outline-danger btn-sm" @click="removeCluster(c)">删除</button></td>
          </tr>
          <tr v-if="!clusters.length"><td colspan="5" class="text-center text-muted-3 py-3">暂无集群</td></tr>
        </tbody>
      </table>
      <div class="row g-2 mt-1">
        <div class="col-6"><input v-model="clusterForm.name" class="form-control form-control-sm" placeholder="集群名称" /></div>
        <div class="col-6">
          <select v-model="clusterForm.compType" class="form-select form-select-sm">
            <option v-for="t in compTypes" :key="t" :value="t">{{ t }}</option>
          </select>
        </div>
        <div class="col-6"><input v-model="clusterForm.mode" class="form-control form-control-sm" placeholder="模式（主备/集群/单机）" /></div>
        <div class="col-6"><input v-model="clusterForm.bizSystem" class="form-control form-control-sm" placeholder="业务系统" /></div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { componentApi, hostApi } from '../api'
import AppPagination from '../components/AppPagination.vue'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const compTypes = ['TOMCAT', 'NGINX', 'REDIS', 'MYSQL', 'ORACLE', 'KAFKA', 'RABBITMQ', 'ELASTICSEARCH', 'ZOOKEEPER', 'ROCKETMQ', 'WEBLOGIC', 'OTHER']
const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const stats = ref({})
const hosts = ref([])
const clusters = ref([])
const filters = reactive({ keyword: '', compType: '', status: '' })
const showForm = ref(false)
const showCluster = ref(false)
const form = reactive({})
const clusterForm = reactive({ name: '', compType: 'TOMCAT', mode: '', bizSystem: '' })

function hostName (id) {
  return hosts.value.find((h) => h.id === id)?.hostname || '—'
}

function resetForm (source) {
  Object.assign(form, {
    id: null, name: '', compType: 'TOMCAT', hostId: null, version: '', port: null,
    status: 'RUNNING', bizSystem: '', env: 'PROD'
  }, source || {})
}

async function load () {
  try {
    const data = await componentApi.page({ page: page.value, size: size.value, ...filters })
    rows.value = data.records || []
    total.value = data.total || 0
    stats.value = await componentApi.stats()
    clusters.value = await componentApi.clusters()
  } catch (e) {
    toast(e.message, 'danger')
  }
}

function reload () {
  page.value = 1
  load()
}

function openCreate () { resetForm(); showForm.value = true }
function openEdit (c) { resetForm(c); showForm.value = true }

async function save () {
  if (!form.name) { toast('实例名称必填', 'warning'); return }
  try {
    if (form.id) await componentApi.update(form.id, form)
    else await componentApi.create(form)
    toast('保存成功', 'success')
    showForm.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function remove (c) {
  if (!confirm(`确认删除实例 ${c.name}？`)) return
  try {
    await componentApi.remove(c.id)
    toast('已删除', 'success')
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function saveCluster () {
  if (!clusterForm.name) { toast('集群名称必填', 'warning'); return }
  try {
    await componentApi.createCluster({ ...clusterForm })
    clusterForm.name = ''
    clusterForm.mode = ''
    clusters.value = await componentApi.clusters()
    toast('集群已保存', 'success')
  } catch (e) { toast(e.message, 'danger') }
}

async function removeCluster (c) {
  try {
    await componentApi.removeCluster(c.id)
    clusters.value = await componentApi.clusters()
  } catch (e) { toast(e.message, 'danger') }
}

onMounted(async () => {
  hosts.value = await hostApi.all().catch(() => [])
  load()
})
</script>

<style scoped>
.filter-bar { display: flex; gap: 8px; padding: 10px 14px; border-bottom: 1px solid var(--mon-border); flex-wrap: wrap; }
.filter-bar .form-control, .filter-bar .form-select { width: 160px; }
</style>