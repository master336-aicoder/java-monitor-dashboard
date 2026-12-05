<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">采集任务</h1>
        <p class="page-subtitle">主动检查模式下的采集任务与执行记录</p>
      </div>
      <div class="d-flex gap-2">
        <button class="btn btn-outline-primary btn-sm" @click="reloadScheduler"><i class="bi bi-arrow-repeat"></i> 重载调度</button>
        <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增任务</button>
      </div>
    </div>

    <div class="card section-gap">
      <table class="table table-hover">
        <thead>
          <tr><th>任务名称</th><th>插件</th><th>目标</th><th>Cron</th><th>超时</th><th>状态</th><th>最近执行</th><th class="text-end">操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="t in rows" :key="t.id">
            <td>{{ t.name }}</td>
            <td class="mono">{{ t.pluginCode }}</td>
            <td class="text-truncate" style="max-width: 220px">{{ t.targetExpr || t.targetType }}</td>
            <td class="mono text-nowrap">{{ t.cron || '—' }}</td>
            <td class="text-nowrap">{{ t.timeoutMs || 5000 }} ms</td>
            <td><StatusBadge :value="t.enabled === 1" kind="enabled" /></td>
            <td class="text-muted-3">{{ formatDateTime(t.lastRunAt) }}</td>
            <td class="text-end">
              <button class="btn btn-outline-primary btn-sm me-1" @click="runNow(t)">立即执行</button>
              <button class="btn btn-outline-secondary btn-sm me-1" @click="openRuns(t)">执行记录</button>
              <button class="btn btn-outline-secondary btn-sm me-1" @click="openEdit(t)">编辑</button>
              <button class="btn btn-outline-danger btn-sm" @click="remove(t)">删除</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="8"><div class="empty-state"><i class="bi bi-arrow-repeat"></i>暂无采集任务</div></td></tr>
        </tbody>
      </table>
      <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="load" @update:size="reload" />
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '编辑采集任务' : '新增采集任务'" width="640px" @confirm="save">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">任务名称 *</label><input v-model="form.name" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">采集插件 *</label>
          <select v-model="form.pluginCode" class="form-select">
            <option v-for="p in plugins" :key="p.code" :value="p.code">{{ p.name }} ({{ p.code }})</option>
          </select>
        </div>
        <div class="col-6">
          <label class="form-label">目标类型</label>
          <select v-model="form.targetType" class="form-select">
            <option value="HOST">主机</option><option value="COMPONENT">中间件</option><option value="DOCKER">Docker 容器</option><option value="STATIC">静态地址</option>
          </select>
        </div>
        <div class="col-6"><label class="form-label">Cron 表达式</label><input v-model="form.cron" class="form-control" placeholder="0 */1 * * * ?" /></div>
        <div class="col-12"><label class="form-label">目标表达式</label><input v-model="form.targetExpr" class="form-control" placeholder="hostId=1,2 或 192.168.1.10:22" /></div>
        <div class="col-4"><label class="form-label">超时 (ms)</label><input v-model.number="form.timeoutMs" type="number" class="form-control" /></div>
        <div class="col-4">
          <label class="form-label">启用</label>
          <select v-model.number="form.enabled" class="form-select"><option :value="1">启用</option><option :value="0">停用</option></select>
        </div>
        <div class="col-12">
          <label class="form-label">采集参数</label>
          <KeyValueEditor
            v-model="form.params"
            :presets="paramPresets"
            hint="参数以键值对配置，密码等敏感值保存后加密存储。"
          />
        </div>
      </div>
    </ModalDialog>

    <ModalDialog v-model="showRuns" :title="`执行记录 - ${currentTask?.name || ''}`" width="760px">
      <table class="table">
        <thead><tr><th>Run ID</th><th>状态</th><th>开始</th><th>结束</th><th>成功/失败</th><th class="text-end">日志</th></tr></thead>
        <tbody>
          <tr v-for="r in runs" :key="r.id">
            <td class="mono">{{ r.runId }}</td>
            <td><StatusBadge :value="r.status" kind="run" /></td>
            <td class="text-muted-3">{{ formatDateTime(r.startedAt) }}</td>
            <td class="text-muted-3">{{ formatDateTime(r.finishedAt) }}</td>
            <td>{{ r.successCount ?? 0 }} / {{ r.failCount ?? 0 }}</td>
            <td class="text-end"><button class="btn btn-outline-secondary btn-sm" @click="loadLogs(r)">查看</button></td>
          </tr>
          <tr v-if="!runs.length"><td colspan="6" class="text-center text-muted-3 py-3">暂无执行记录</td></tr>
        </tbody>
      </table>
      <pre v-if="logs.length" class="log-box">{{ logs.map(l => `[${l.level}] ${l.message}`).join('\n') }}</pre>
      <template #footer>
        <button class="btn btn-outline-secondary btn-sm" @click="showRuns = false">关闭</button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { collectApi } from '../api'
import AppPagination from '../components/AppPagination.vue'
import KeyValueEditor from '../components/KeyValueEditor.vue'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const plugins = ref([])
const showForm = ref(false)
const showRuns = ref(false)
const runs = ref([])
const logs = ref([])
const currentTask = ref(null)
const form = reactive({})

const PARAM_PRESETS = {
  'ssh-linux': [
    { key: 'port', label: '端口', value: '22' },
    { key: 'username', label: '用户名', value: 'root' },
    { key: 'password', label: '密码' }
  ],
  'ssh-docker': [
    { key: 'port', label: '端口', value: '22' },
    { key: 'username', label: '用户名', value: 'root' },
    { key: 'password', label: '密码' }
  ],
  'jdbc-mysql': [
    { key: 'url', label: 'JDBC URL' },
    { key: 'username', label: '用户名' },
    { key: 'password', label: '密码' }
  ],
  redis: [
    { key: 'host', label: '主机' },
    { key: 'port', label: '端口', value: '6379' },
    { key: 'password', label: '密码' }
  ],
  'http-status': [
    { key: 'url', label: 'URL' },
    { key: 'expectStatus', label: '期望状态码', value: '200' }
  ],
  jmx: [
    { key: 'port', label: 'JMX 端口' },
    { key: 'username', label: '用户名' },
    { key: 'password', label: '密码' }
  ],
  snmp: [
    { key: 'community', label: '团体名', value: 'public' },
    { key: 'version', label: '版本', value: '2c' },
    { key: 'port', label: '端口', value: '161' }
  ],
  winrm: [
    { key: 'port', label: '端口', value: '5985' },
    { key: 'username', label: '用户名' },
    { key: 'password', label: '密码' }
  ]
}

const paramPresets = computed(() => PARAM_PRESETS[form.pluginCode] || [])

function resetForm (source) {
  Object.assign(form, {
    id: null, name: '', pluginCode: 'ssh-linux', targetType: 'HOST', targetExpr: '',
    cron: '', timeoutMs: 5000, enabled: 1, params: '{}'
  }, source || {})
}

async function load () {
  try {
    const data = await collectApi.page({ page: page.value, size: size.value })
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e) { toast(e.message, 'danger') }
}

function reload () { page.value = 1; load() }
function openCreate () { resetForm(); showForm.value = true }
function openEdit (t) { resetForm(t); showForm.value = true }

async function save () {
  if (!form.name || !form.pluginCode) { toast('任务名称与插件必填', 'warning'); return }
  try {
    if (form.id) await collectApi.update(form.id, form)
    else await collectApi.create(form)
    toast('保存成功', 'success')
    showForm.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function runNow (t) {
  try {
    const result = await collectApi.run(t.id)
    toast(`执行完成：成功 ${result.success ?? 0} 条`, 'success')
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function remove (t) {
  if (!confirm(`删除任务 ${t.name}？`)) return
  try {
    await collectApi.remove(t.id)
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function openRuns (t) {
  currentTask.value = t
  logs.value = []
  showRuns.value = true
  try {
    const data = await collectApi.runs(t.id, { page: 1, size: 20 })
    runs.value = data.records || []
  } catch (e) { toast(e.message, 'danger') }
}

async function loadLogs (r) {
  try {
    logs.value = await collectApi.runLogs(r.runId)
  } catch (e) { toast(e.message, 'danger') }
}

async function reloadScheduler () {
  try {
    await collectApi.reload()
    toast('调度已重载', 'success')
  } catch (e) { toast(e.message, 'danger') }
}

onMounted(async () => {
  plugins.value = await collectApi.plugins().catch(() => [])
  if (!plugins.value.length) plugins.value = [{ code: 'ssh-linux', name: 'Linux SSH' }]
  load()
})
</script>

<style scoped>
.log-box {
  background: #14202e; color: #cfdcea; padding: 10px 12px; border-radius: var(--mon-radius);
  font-size: 11px; max-height: 220px; overflow: auto; margin: 0;
}
</style>