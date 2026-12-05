<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">告警事件</h1>
        <p class="page-subtitle">活动告警 {{ stats.active ?? 0 }} 条，其中未确认 {{ stats.unacknowledged ?? 0 }} 条，共 {{ total }} 条记录</p>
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
        <label class="form-check form-check-sm align-self-center mb-0">
          <input v-model="filters.unacknowledged" class="form-check-input" type="checkbox" @change="reload" />
          <span class="form-check-label">仅未确认</span>
        </label>
        <button class="btn btn-primary btn-sm" @click="reload">查询</button>
      </div>
      <table class="table table-hover">
        <thead>
          <tr><th>级别</th><th>规则</th><th>对象</th><th>指标</th><th class="text-end">当前值</th><th class="text-end">阈值</th>
            <th>状态</th><th>处理人</th><th>首次发生</th><th>最近发生</th><th class="text-end">操作</th></tr>
        </thead>
        <tbody>
          <tr v-for="a in rows" :key="a.id" :class="{ 'row-firing': a.status === 'FIRING' }">
            <td><StatusBadge :value="a.level" kind="level" /></td>
            <td>
              <a href="#" class="link-cell" @click.prevent="openDetail(a)">{{ a.ruleName }}</a>
              <i v-if="a.silenced" class="bi bi-bell-slash ms-1 text-muted-3" title="静默期内，未发送通知"></i>
            </td>
            <td>{{ a.objectName || a.objectId }}</td>
            <td class="mono">{{ a.metricKey }}</td>
            <td class="text-end">{{ a.value ?? '—' }}</td>
            <td class="text-end">{{ a.threshold ?? '—' }}</td>
            <td><StatusBadge :value="a.status" kind="alert" /></td>
            <td class="text-muted-3">{{ a.assigneeName || a.ackBy || '—' }}</td>
            <td class="text-muted-3">{{ formatDateTime(a.firstAt) }}</td>
            <td class="text-muted-3">{{ formatDateTime(a.lastAt) }}</td>
            <td class="text-end text-nowrap">
              <button class="btn btn-outline-primary btn-sm me-1" @click="openDetail(a)">详情</button>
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

    <div v-if="drawer" class="drawer-mask" @click.self="closeDrawer">
      <aside class="drawer">
        <header class="drawer-head">
          <div>
            <div class="d-flex align-items-center gap-2">
              <StatusBadge :value="detail.event?.level" kind="level" />
              <StatusBadge :value="detail.event?.status" kind="alert" />
              <span v-if="detail.event?.silenced" class="badge-soft">静默期</span>
            </div>
            <h2 class="drawer-title">{{ detail.event?.ruleName }}</h2>
            <div class="text-muted-3 small">
              {{ detail.event?.objectName || detail.event?.objectId }} · <span class="mono">{{ detail.event?.metricKey }}</span>
              · 当前值 {{ detail.event?.value ?? '—' }} / 阈值 {{ detail.event?.threshold ?? '—' }}
            </div>
          </div>
          <button class="btn-close" @click="closeDrawer"></button>
        </header>

        <div class="drawer-metrics">
          <div><span class="k">首次发生</span><span class="v">{{ formatDateTime(detail.event?.firstAt) }}</span></div>
          <div><span class="k">最近发生</span><span class="v">{{ formatDateTime(detail.event?.lastAt) }}</span></div>
          <div><span class="k">MTTA</span><span class="v">{{ mtta }}</span></div>
          <div><span class="k">MTTR</span><span class="v">{{ mttr }}</span></div>
          <div><span class="k">处理人</span><span class="v">{{ detail.event?.assigneeName || detail.event?.ackBy || '未指派' }}</span></div>
          <div><span class="k">升级</span><span class="v">{{ detail.event?.escalateLevel || '—' }}</span></div>
        </div>

        <div class="drawer-actions">
          <button v-if="canAck" class="btn btn-primary btn-sm" @click="ack(detail.event)">确认告警</button>
          <select v-model="assignee" class="form-select form-select-sm" style="width:160px">
            <option value="">选择处理人</option>
            <option v-for="u in assignees" :key="u.id" :value="u.id">{{ u.realName || u.username }}</option>
          </select>
          <button class="btn btn-outline-primary btn-sm" :disabled="!assignee" @click="submitAssign">指派</button>
          <button v-if="detail.event?.status !== 'CLOSED'" class="btn btn-outline-secondary btn-sm" @click="openClose(detail.event)">关闭</button>
        </div>

        <section class="drawer-section">
          <h3 class="drawer-h3">处理记录</h3>
          <div class="comment-box">
            <textarea v-model="comment" class="form-control form-control-sm" rows="2" placeholder="补充处理说明…"></textarea>
            <button class="btn btn-primary btn-sm" :disabled="!comment.trim()" @click="submitComment">添加</button>
          </div>
          <ol class="timeline">
            <li v-for="t in detail.timeline || []" :key="t.id">
              <span class="dot" :class="'dot-' + (t.action || '').toLowerCase()"></span>
              <div class="tl-body">
                <div class="tl-head">
                  <span class="tl-action">{{ actionLabel(t.action) }}</span>
                  <span class="text-muted-3 small">{{ formatDateTime(t.createdAt) }} · {{ t.operator || 'SYSTEM' }}</span>
                </div>
                <div v-if="t.content" class="tl-content">{{ t.content }}</div>
              </div>
            </li>
            <li v-if="!(detail.timeline || []).length" class="text-muted-3">暂无处理记录</li>
          </ol>
        </section>

        <section class="drawer-section">
          <h3 class="drawer-h3">通知投递</h3>
          <table class="table table-sm mb-0">
            <thead><tr><th>渠道</th><th>目标</th><th>结果</th><th>时间</th></tr></thead>
            <tbody>
              <tr v-for="n in detail.notifyLogs || []" :key="n.id">
                <td>{{ n.channelType }}</td>
                <td class="mono small">{{ n.target || '—' }}</td>
                <td>
                  <span :class="n.status === 'SUCCESS' ? 'text-success' : 'text-danger'">{{ n.status === 'SUCCESS' ? '成功' : '失败' }}</span>
                  <div v-if="n.error" class="text-muted-3 small">{{ n.error }}</div>
                </td>
                <td class="text-muted-3 small">{{ formatDateTime(n.createdAt) }}</td>
              </tr>
              <tr v-if="!(detail.notifyLogs || []).length"><td colspan="4" class="text-muted-3">尚未投递，或仅投递站内通知</td></tr>
            </tbody>
          </table>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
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
const filters = reactive({ keyword: '', status: '', level: '', unacknowledged: false })
let timer = null

const drawer = ref(false)
const detail = ref({})
const assignees = ref([])
const assignee = ref('')
const comment = ref('')

const canAck = computed(() => ['FIRING', 'PENDING'].includes(detail.value.event?.status))
const mtta = computed(() => fmtDuration(detail.value.event?.mttaSec))
const mttr = computed(() => fmtDuration(detail.value.event?.mttrSec))

function fmtDuration (sec) {
  if (sec === null || sec === undefined) return '—'
  if (sec < 60) return `${sec} 秒`
  if (sec < 3600) return `${Math.round(sec / 60)} 分钟`
  return `${(sec / 3600).toFixed(1)} 小时`
}

const ACTION_LABELS = {
  FIRE: '告警触发', RESOLVE: '自动恢复', ACK: '确认告警', ASSIGN: '指派处理人',
  COMMENT: '处理说明', CLOSE: '关闭告警', ESCALATE: '级别升级', NOTIFY: '通知投递'
}

function actionLabel (action) {
  return ACTION_LABELS[action] || action
}

async function load () {
  try {
    const params = { page: page.value, size: size.value, keyword: filters.keyword, status: filters.status, level: filters.level }
    if (filters.unacknowledged) params.unacknowledged = true
    const data = await alertApi.page(params)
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
    if (drawer.value) openDetail(a)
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
    if (drawer.value) openDetail(current.value)
  } catch (e) { toast(e.message, 'danger') }
}

async function openDetail (a) {
  try {
    detail.value = await alertApi.detail(a.id)
    assignee.value = ''
    comment.value = ''
    drawer.value = true
  } catch (e) { toast(e.message, 'danger') }
}

function closeDrawer () { drawer.value = false }

async function submitAssign () {
  const user = assignees.value.find(u => String(u.id) === String(assignee.value))
  if (!user) return
  try {
    await alertApi.assign(detail.value.event.id, { assigneeId: user.id, assigneeName: user.realName || user.username })
    toast('已指派', 'success')
    openDetail(detail.value.event)
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function submitComment () {
  try {
    await alertApi.comment(detail.value.event.id, comment.value.trim())
    comment.value = ''
    openDetail(detail.value.event)
  } catch (e) { toast(e.message, 'danger') }
}

onMounted(async () => {
  load()
  setupTimer()
  try { assignees.value = await alertApi.assignees() } catch { /* picker stays empty */ }
})
onBeforeUnmount(() => clearInterval(timer))
</script>

<style scoped>
.filter-bar { display: flex; gap: 8px; padding: 10px 14px; border-bottom: 1px solid var(--mon-border); flex-wrap: wrap; }
.filter-bar .form-control, .filter-bar .form-select { width: 150px; }
.row-firing { background: #fdf5f5; }
.link-cell { color: var(--mon-accent); text-decoration: none; }
.link-cell:hover { text-decoration: underline; }
.badge-soft { background: #eef2f7; color: #4a5a6a; border-radius: 2px; padding: 1px 6px; font-size: 12px; }

.drawer-mask { position: fixed; inset: 0; background: rgba(15, 26, 38, .32); z-index: 1050; display: flex; justify-content: flex-end; }
.drawer { width: min(720px, 92vw); height: 100%; background: #fff; overflow-y: auto; box-shadow: -8px 0 24px rgba(15, 26, 38, .12); padding: 18px 20px 32px; }
.drawer-head { display: flex; justify-content: space-between; gap: 12px; border-bottom: 1px solid var(--mon-border); padding-bottom: 12px; }
.drawer-title { font-size: 18px; font-weight: 600; margin: 6px 0 4px; color: var(--mon-primary); }
.drawer-metrics { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px 16px; padding: 14px 0; border-bottom: 1px solid var(--mon-border); }
.drawer-metrics .k { display: block; font-size: 12px; color: #8794a3; }
.drawer-metrics .v { font-size: 13px; color: #24303c; }
.drawer-actions { display: flex; gap: 8px; align-items: center; padding: 12px 0; border-bottom: 1px solid var(--mon-border); flex-wrap: wrap; }
.drawer-section { padding-top: 14px; }
.drawer-h3 { font-size: 13px; font-weight: 600; color: var(--mon-primary); margin-bottom: 10px; }
.comment-box { display: flex; gap: 8px; align-items: flex-start; margin-bottom: 12px; }
.timeline { list-style: none; padding: 0; margin: 0; }
.timeline li { position: relative; padding: 0 0 14px 20px; }
.timeline li::before { content: ''; position: absolute; left: 4px; top: 12px; bottom: 0; width: 1px; background: var(--mon-border); }
.timeline li:last-child::before { display: none; }
.dot { position: absolute; left: 0; top: 4px; width: 9px; height: 9px; border-radius: 50%; background: #b9c4d0; }
.dot-fire { background: #c0392b; }
.dot-resolve { background: #2e8b57; }
.dot-ack { background: #2e6ba8; }
.dot-escalate { background: #d68910; }
.dot-close { background: #6b7a89; }
.tl-head { display: flex; justify-content: space-between; gap: 10px; }
.tl-action { font-size: 13px; font-weight: 600; color: #24303c; }
.tl-content { font-size: 13px; color: #4a5a6a; margin-top: 2px; white-space: pre-wrap; }
</style>