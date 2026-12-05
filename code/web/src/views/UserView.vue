<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">用户管理</h1>
        <p class="page-subtitle">共 {{ total }} 个账号 · 角色决定可见菜单与可执行操作</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增用户</button>
    </div>

    <div class="card">
      <div class="filter-bar">
        <input v-model="keyword" class="form-control form-control-sm" placeholder="用户名 / 姓名" @keyup.enter="reload" />
        <select v-model="statusFilter" class="form-select form-select-sm" @change="reload">
          <option value="">全部状态</option>
          <option value="ACTIVE">启用</option>
          <option value="DISABLED">停用</option>
          <option value="LOCKED">锁定</option>
        </select>
        <select v-model="roleFilter" class="form-select form-select-sm" @change="reload">
          <option value="">全部角色</option>
          <option v-for="r in roles" :key="r.id" :value="r.code">{{ r.name }}</option>
        </select>
        <button class="btn btn-primary btn-sm" @click="reload">查询</button>
        <button class="btn btn-outline-secondary btn-sm" @click="resetFilters">重置</button>
      </div>
      <table class="table table-hover align-middle">
        <thead>
          <tr>
            <th>用户名</th><th>姓名</th><th>角色</th><th>状态</th>
            <th>最后登录</th><th>密码更新时间</th><th class="text-end">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="u in rows" :key="u.id">
            <td>
              <span class="mono">{{ u.username }}</span>
              <span v-if="u.mustChangePassword" class="tag tag-warn ms-1">待改密</span>
            </td>
            <td>
              {{ u.realName || '—' }}
              <div class="text-muted-3 small">{{ u.email || '未填邮箱' }}</div>
            </td>
            <td>
              <span v-for="name in u.roleNames" :key="name" class="tag tag-role">{{ name }}</span>
              <span v-if="!u.roleNames?.length" class="text-muted-3">未分配</span>
            </td>
            <td>
              <StatusBadge :value="statusOf(u)" kind="user" />
              <div v-if="u.locked" class="text-muted-3 small">至 {{ formatDateTime(u.lockedUntil) }}</div>
            </td>
            <td class="text-muted-3">
              <div>{{ formatDateTime(u.lastLoginAt) }}</div>
              <div class="small mono">{{ u.lastLoginIp || '' }}</div>
            </td>
            <td class="text-muted-3">{{ formatDateTime(u.pwdUpdatedAt) }}</td>
            <td class="text-end text-nowrap">
              <button class="btn btn-outline-secondary btn-sm me-1" @click="openEdit(u)">编辑</button>
              <button class="btn btn-outline-primary btn-sm me-1" @click="openReset(u)">重置密码</button>
              <div class="btn-group btn-group-sm">
                <button class="btn btn-outline-secondary dropdown-toggle" data-bs-toggle="dropdown">更多</button>
                <ul class="dropdown-menu dropdown-menu-end">
                  <li><a class="dropdown-item" href="#" @click.prevent="openSessions(u)">在线会话</a></li>
                  <li><a class="dropdown-item" href="#" @click.prevent="openHistory(u)">登录历史</a></li>
                  <li v-if="u.locked"><a class="dropdown-item" href="#" @click.prevent="unlock(u)">解除锁定</a></li>
                  <li><a class="dropdown-item" href="#" @click.prevent="forceLogout(u)">强制下线</a></li>
                  <li><hr class="dropdown-divider" /></li>
                  <li><a class="dropdown-item text-danger" href="#" @click.prevent="remove(u)">删除用户</a></li>
                </ul>
              </div>
            </td>
          </tr>
          <tr v-if="!rows.length">
            <td colspan="7"><div class="empty-state"><i class="bi bi-people"></i>没有符合条件的用户</div></td>
          </tr>
        </tbody>
      </table>
      <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="load" @update:size="reload" />
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '编辑用户' : '新增用户'" @confirm="save">
      <div class="row g-2">
        <div class="col-6">
          <label class="form-label">用户名 *</label>
          <input v-model="form.username" class="form-control" :disabled="!!form.id" />
        </div>
        <div class="col-6"><label class="form-label">姓名</label><input v-model="form.realName" class="form-control" /></div>
        <div class="col-6"><label class="form-label">邮箱</label><input v-model="form.email" class="form-control" /></div>
        <div class="col-6"><label class="form-label">手机</label><input v-model="form.phone" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">状态</label>
          <select v-model="form.status" class="form-select">
            <option value="ACTIVE">启用</option>
            <option value="DISABLED">停用</option>
          </select>
        </div>
        <div v-if="!form.id" class="col-6">
          <label class="form-label">初始密码</label>
          <input v-model="form.password" class="form-control" placeholder="留空则使用 Monitor@123" />
        </div>
        <div class="col-12"><label class="form-label">备注</label><input v-model="form.remark" class="form-control" /></div>
        <div class="col-12">
          <label class="form-label">角色</label>
          <div class="d-flex flex-wrap gap-3">
            <label v-for="r in roles" :key="r.id" class="form-check">
              <input class="form-check-input" type="checkbox" :value="r.id" v-model="roleIds" />
              <span class="form-check-label">{{ r.name }}<span class="text-muted-3 small ms-1">{{ r.code }}</span></span>
            </label>
          </div>
        </div>
        <div v-if="policy" class="col-12">
          <div class="hint-box"><i class="bi bi-info-circle"></i> 密码要求：{{ policy.hints?.join('；') }}</div>
        </div>
      </div>
    </ModalDialog>

    <ModalDialog v-model="showReset" title="重置密码" @confirm="submitReset">
      <p class="text-muted-3 small mb-2">为 <b>{{ current?.username }}</b> 设置新密码，重置后该用户全部会话将失效。</p>
      <input v-model="resetPwd" class="form-control" placeholder="新密码" />
      <div v-if="policy" class="hint-box mt-2"><i class="bi bi-info-circle"></i> {{ policy.hints?.join('；') }}</div>
    </ModalDialog>

    <ModalDialog v-model="showSessions" :title="`在线会话 · ${current?.username || ''}`" confirm-text="关闭" @confirm="showSessions = false; showHistory = false">
      <table class="table table-sm">
        <thead><tr><th>登录时间</th><th>IP</th><th>客户端</th><th>最后活跃</th><th></th></tr></thead>
        <tbody>
          <tr v-for="s in sessions" :key="s.jti">
            <td>{{ formatDateTime(s.loginAt) }}</td>
            <td class="mono">{{ s.ip || '—' }}</td>
            <td class="text-muted-3 small">{{ shortAgent(s.userAgent) }}</td>
            <td>{{ formatDateTime(s.lastActiveAt) }}</td>
            <td class="text-end">
              <span v-if="s.revoked" class="tag">已失效</span>
              <span v-else class="tag tag-ok">在线</span>
            </td>
          </tr>
          <tr v-if="!sessions.length"><td colspan="5" class="text-muted-3">暂无会话记录</td></tr>
        </tbody>
      </table>
    </ModalDialog>

    <ModalDialog v-model="showHistory" :title="`登录历史 · ${current?.username || ''}`" confirm-text="关闭" @confirm="showSessions = false; showHistory = false">
      <table class="table table-sm">
        <thead><tr><th>时间</th><th>IP</th><th>结果</th><th>说明</th></tr></thead>
        <tbody>
          <tr v-for="h in history" :key="h.id">
            <td>{{ formatDateTime(h.createdAt) }}</td>
            <td class="mono">{{ h.ip || '—' }}</td>
            <td><span class="tag" :class="h.result === 'SUCCESS' ? 'tag-ok' : 'tag-danger'">{{ h.result === 'SUCCESS' ? '成功' : '失败' }}</span></td>
            <td class="text-muted-3 small">{{ h.detail || h.action }}</td>
          </tr>
          <tr v-if="!history.length"><td colspan="4" class="text-muted-3">暂无登录记录</td></tr>
        </tbody>
      </table>
    </ModalDialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { roleApi, userApi } from '../api'
import AppPagination from '../components/AppPagination.vue'
import ModalDialog from '../components/ModalDialog.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const keyword = ref('')
const statusFilter = ref('')
const roleFilter = ref('')
const roles = ref([])
const roleIds = ref([])
const showForm = ref(false)
const showReset = ref(false)
const showSessions = ref(false)
const showHistory = ref(false)
const resetPwd = ref('')
const current = ref(null)
const sessions = ref([])
const history = ref([])
const policy = ref(null)
const form = reactive({})

function resetForm (source) {
  Object.assign(form, {
    id: null, username: '', realName: '', email: '', phone: '', remark: '',
    status: 'ACTIVE', password: ''
  }, source || {})
}

function statusOf (u) {
  if (u.locked) return 'LOCKED'
  return u.status
}

function shortAgent (ua) {
  if (!ua) return '—'
  return ua.length > 42 ? ua.slice(0, 42) + '…' : ua
}

async function load () {
  try {
    const data = await userApi.page({
      page: page.value,
      size: size.value,
      keyword: keyword.value,
      status: statusFilter.value,
      roleCode: roleFilter.value
    })
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e) { toast(e.message, 'danger') }
}

function reload () { page.value = 1; load() }

function resetFilters () {
  keyword.value = ''
  statusFilter.value = ''
  roleFilter.value = ''
  reload()
}

function openCreate () {
  resetForm()
  roleIds.value = []
  showForm.value = true
}

async function openEdit (u) {
  resetForm(u)
  try { roleIds.value = await userApi.roles(u.id) } catch { roleIds.value = [] }
  showForm.value = true
}

async function save () {
  if (!form.username) { toast('用户名必填', 'warning'); return }
  try {
    const body = { ...form, roleIds: roleIds.value }
    if (form.id) await userApi.update(form.id, body)
    else await userApi.create(body)
    toast('保存成功', 'success')
    showForm.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}

function openReset (u) {
  current.value = u
  resetPwd.value = ''
  showReset.value = true
}

async function submitReset () {
  if (!resetPwd.value) { toast('请输入新密码', 'warning'); return }
  try {
    await userApi.resetPassword(current.value.id, resetPwd.value)
    toast('密码已重置，该用户会话已失效', 'success')
    showReset.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function openSessions (u) {
  current.value = u
  sessions.value = await userApi.sessions(u.id).catch(() => [])
  showSessions.value = true
}

async function openHistory (u) {
  current.value = u
  const data = await userApi.loginHistory(u.id, { page: 1, size: 20 }).catch(() => null)
  history.value = data?.records || []
  showHistory.value = true
}

async function unlock (u) {
  try {
    await userApi.unlock(u.id)
    toast('已解除锁定', 'success')
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function forceLogout (u) {
  if (!confirm(`强制 ${u.username} 下线？该用户需重新登录。`)) return
  try {
    await userApi.forceLogout(u.id)
    toast('已强制下线', 'success')
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function remove (u) {
  if (!confirm(`删除用户 ${u.username}？`)) return
  try { await userApi.remove(u.id); load() } catch (e) { toast(e.message, 'danger') }
}

onMounted(async () => {
  roles.value = await roleApi.list().catch(() => [])
  policy.value = await userApi.passwordPolicy().catch(() => null)
  load()
})
</script>

<style scoped>
.filter-bar { display: flex; gap: 8px; padding: 10px 14px; border-bottom: 1px solid var(--mon-border); flex-wrap: wrap; }
.filter-bar .form-control { width: 200px; }
.filter-bar .form-select { width: 140px; }
.tag { display: inline-block; padding: 1px 6px; border-radius: 2px; font-size: 11px; background: #eef1f5; color: var(--mon-text-2); margin-right: 4px; }
.tag-role { background: #e8f0f9; color: var(--mon-accent); }
.tag-ok { background: #e6f4ea; color: #1e7e34; }
.tag-danger { background: #fdecec; color: #c0392b; }
.tag-warn { background: #fff4e5; color: #b26a00; }
.hint-box { background: #f5f7fa; border: 1px solid var(--mon-border); border-radius: 4px; padding: 8px 10px; font-size: 12px; color: var(--mon-text-2); }
</style>