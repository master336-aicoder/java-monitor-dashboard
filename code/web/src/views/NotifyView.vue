<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">通知配置</h1>
        <p class="page-subtitle">通知通道与分派策略</p>
      </div>
    </div>

    <div class="row g-3">
      <div class="col-lg-6">
        <div class="card h-100">
          <div class="card-header d-flex justify-content-between align-items-center">
            <span>通知通道</span>
            <button class="btn btn-primary btn-sm" @click="openChannel"><i class="bi bi-plus-lg"></i> 新增</button>
          </div>
          <table class="table table-hover">
            <thead><tr><th>名称</th><th>类型</th><th>状态</th><th class="text-end">操作</th></tr></thead>
            <tbody>
              <tr v-for="c in channels" :key="c.id">
                <td>{{ c.name }}</td>
                <td>{{ c.type }}</td>
                <td><StatusBadge :value="c.enabled === 1" kind="enabled" /></td>
                <td class="text-end">
                  <button class="btn btn-outline-secondary btn-sm me-1" @click="editChannel(c)">编辑</button>
                  <button class="btn btn-outline-danger btn-sm" @click="removeChannel(c)">删除</button>
                </td>
              </tr>
              <tr v-if="!channels.length"><td colspan="4"><div class="empty-state"><i class="bi bi-send"></i>暂无通道</div></td></tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="col-lg-6">
        <div class="card h-100">
          <div class="card-header d-flex justify-content-between align-items-center">
            <span>分派策略</span>
            <button class="btn btn-primary btn-sm" @click="openPolicy"><i class="bi bi-plus-lg"></i> 新增</button>
          </div>
          <table class="table table-hover">
            <thead><tr><th>名称</th><th>级别</th><th>业务系统</th><th>通道</th><th>状态</th><th class="text-end">操作</th></tr></thead>
            <tbody>
              <tr v-for="p in policies" :key="p.id">
                <td>{{ p.name }}</td>
                <td>{{ p.level || '全部' }}</td>
                <td>{{ p.bizSystem || '全部' }}</td>
                <td>{{ channelNames(p.channelIds) }}</td>
                <td><StatusBadge :value="p.enabled === 1" kind="enabled" /></td>
                <td class="text-end">
                  <button class="btn btn-outline-secondary btn-sm me-1" @click="editPolicy(p)">编辑</button>
                  <button class="btn btn-outline-danger btn-sm" @click="removePolicy(p)">删除</button>
                </td>
              </tr>
              <tr v-if="!policies.length"><td colspan="6"><div class="empty-state"><i class="bi bi-diagram-2"></i>暂无策略</div></td></tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>

    <ModalDialog v-model="showChannel" :title="channelForm.id ? '编辑通道' : '新增通道'" @confirm="saveChannel">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">名称 *</label><input v-model="channelForm.name" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">类型</label>
          <select v-model="channelForm.type" class="form-select">
            <option value="WEBHOOK">Webhook</option><option value="EMAIL">邮件</option><option value="LOG">日志</option>
          </select>
        </div>
        <div class="col-12">
          <label class="form-label">通道配置</label>
          <KeyValueEditor
            v-model="channelForm.config"
            :presets="channelPresets"
            hint="按通道类型填写键值对，例如 Webhook 的 url、邮件的 host/port/username。"
          />
        </div>
        <div class="col-6">
          <label class="form-label">启用</label>
          <select v-model.number="channelForm.enabled" class="form-select"><option :value="1">启用</option><option :value="0">停用</option></select>
        </div>
      </div>
    </ModalDialog>

    <ModalDialog v-model="showPolicy" :title="policyForm.id ? '编辑策略' : '新增策略'" @confirm="savePolicy">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">名称 *</label><input v-model="policyForm.name" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">告警级别</label>
          <select v-model="policyForm.level" class="form-select">
            <option value="">全部级别</option><option>P1</option><option>P2</option><option>P3</option><option>P4</option>
          </select>
        </div>
        <div class="col-6"><label class="form-label">业务系统</label><input v-model="policyForm.bizSystem" class="form-control" placeholder="留空表示全部" /></div>
        <div class="col-6"><label class="form-label">时间窗口</label><input v-model="policyForm.timeWindow" class="form-control" placeholder="00:00-23:59" /></div>
        <div class="col-12">
          <label class="form-label">通知通道</label>
          <div class="d-flex flex-wrap gap-3">
            <label v-for="c in channels" :key="c.id" class="form-check">
              <input class="form-check-input" type="checkbox" :value="String(c.id)" v-model="policyChannelIds" />
              <span class="form-check-label">{{ c.name }}</span>
            </label>
            <span v-if="!channels.length" class="text-muted-3">请先创建通知通道</span>
          </div>
        </div>
        <div class="col-6">
          <label class="form-label">启用</label>
          <select v-model.number="policyForm.enabled" class="form-select"><option :value="1">启用</option><option :value="0">停用</option></select>
        </div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { notifyApi } from '../api'
import KeyValueEditor from '../components/KeyValueEditor.vue'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { toast } from '../components/toast'

const channels = ref([])
const policies = ref([])
const showChannel = ref(false)
const showPolicy = ref(false)
const policyChannelIds = ref([])
const channelForm = reactive({})
const policyForm = reactive({})

const CHANNEL_PRESETS = {
  WEBHOOK: [
    { key: 'url', label: 'URL' },
    { key: 'secret', label: '签名密钥' },
    { key: 'method', label: '方法', value: 'POST' }
  ],
  EMAIL: [
    { key: 'host', label: 'SMTP 主机' },
    { key: 'port', label: '端口', value: '465' },
    { key: 'username', label: '账号' },
    { key: 'password', label: '密码' },
    { key: 'from', label: '发件人' },
    { key: 'to', label: '收件人' }
  ],
  LOG: [
    { key: 'path', label: '日志路径' }
  ]
}

const channelPresets = computed(() => CHANNEL_PRESETS[channelForm.type] || [])

function channelNames (ids) {
  if (!ids) return '—'
  const list = String(ids).split(',').map((s) => s.trim()).filter(Boolean)
  return list.map((id) => channels.value.find((c) => String(c.id) === id)?.name || id).join('、') || '—'
}

async function load () {
  try {
    channels.value = await notifyApi.channels()
    policies.value = await notifyApi.policies()
  } catch (e) { toast(e.message, 'danger') }
}

function openChannel () {
  Object.assign(channelForm, { id: null, name: '', type: 'WEBHOOK', config: '{}', enabled: 1 })
  showChannel.value = true
}
function editChannel (c) {
  Object.assign(channelForm, c)
  showChannel.value = true
}
async function saveChannel () {
  if (!channelForm.name) { toast('通道名称必填', 'warning'); return }
  try {
    await notifyApi.saveChannel({ ...channelForm })
    toast('已保存', 'success')
    showChannel.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}
async function removeChannel (c) {
  if (!confirm(`删除通道 ${c.name}？`)) return
  try { await notifyApi.removeChannel(c.id); load() } catch (e) { toast(e.message, 'danger') }
}

function openPolicy () {
  Object.assign(policyForm, { id: null, name: '', level: '', bizSystem: '', timeWindow: '', enabled: 1 })
  policyChannelIds.value = []
  showPolicy.value = true
}
function editPolicy (p) {
  Object.assign(policyForm, p)
  policyChannelIds.value = String(p.channelIds || '').split(',').map((s) => s.trim()).filter(Boolean)
  showPolicy.value = true
}
async function savePolicy () {
  if (!policyForm.name) { toast('策略名称必填', 'warning'); return }
  try {
    await notifyApi.savePolicy({ ...policyForm, channelIds: policyChannelIds.value.join(',') })
    toast('已保存', 'success')
    showPolicy.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}
async function removePolicy (p) {
  if (!confirm(`删除策略 ${p.name}？`)) return
  try { await notifyApi.removePolicy(p.id); load() } catch (e) { toast(e.message, 'danger') }
}

onMounted(load)
</script>