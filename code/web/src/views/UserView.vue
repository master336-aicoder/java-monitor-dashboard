<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">用户管理</h1>
        <p class="page-subtitle">共 {{ total }} 个账号</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增用户</button>
    </div>

    <div class="card">
      <div class="filter-bar">
        <input v-model="keyword" class="form-control form-control-sm" placeholder="用户名 / 姓名" @keyup.enter="reload" />
        <button class="btn btn-primary btn-sm" @click="reload">查询</button>
      </div>
      <table class="table table-hover">
        <thead><tr><th>用户名</th><th>姓名</th><th>邮箱</th><th>手机</th><th>状态</th><th>最后登录</th><th class="text-end">操作</th></tr></thead>
        <tbody>
          <tr v-for="u in rows" :key="u.id">
            <td>{{ u.username }}</td>
            <td>{{ u.realName || '—' }}</td>
            <td>{{ u.email || '—' }}</td>
            <td class="mono">{{ u.phone || '—' }}</td>
            <td><StatusBadge :value="u.status === 'ACTIVE' || u.status === '1'" kind="enabled" /></td>
            <td class="text-muted-3">{{ formatDateTime(u.lastLoginAt) }}</td>
            <td class="text-end">
              <button class="btn btn-outline-secondary btn-sm me-1" @click="openEdit(u)">编辑</button>
              <button class="btn btn-outline-primary btn-sm me-1" @click="resetPassword(u)">重置密码</button>
              <button class="btn btn-outline-danger btn-sm" @click="remove(u)">删除</button>
            </td>
          </tr>
          <tr v-if="!rows.length"><td colspan="7"><div class="empty-state"><i class="bi bi-people"></i>暂无用户</div></td></tr>
        </tbody>
      </table>
      <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="load" @update:size="reload" />
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '编辑用户' : '新增用户'" @confirm="save">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">用户名 *</label><input v-model="form.username" class="form-control" :disabled="!!form.id" /></div>
        <div class="col-6"><label class="form-label">姓名</label><input v-model="form.realName" class="form-control" /></div>
        <div class="col-6"><label class="form-label">邮箱</label><input v-model="form.email" class="form-control" /></div>
        <div class="col-6"><label class="form-label">手机</label><input v-model="form.phone" class="form-control" /></div>
        <div class="col-6">
          <label class="form-label">状态</label>
          <select v-model="form.status" class="form-select"><option value="ACTIVE">启用</option><option value="DISABLED">停用</option></select>
        </div>
        <div v-if="!form.id" class="col-6">
          <label class="form-label">初始密码</label>
          <input v-model="form.password" class="form-control" placeholder="默认 Monitor@123" />
        </div>
        <div class="col-12">
          <label class="form-label">角色</label>
          <div class="d-flex flex-wrap gap-3">
            <label v-for="r in roles" :key="r.id" class="form-check">
              <input class="form-check-input" type="checkbox" :value="r.id" v-model="roleIds" />
              <span class="form-check-label">{{ r.name }}</span>
            </label>
          </div>
        </div>
      </div>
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
const roles = ref([])
const roleIds = ref([])
const showForm = ref(false)
const form = reactive({})

function resetForm (source) {
  Object.assign(form, {
    id: null, username: '', realName: '', email: '', phone: '', status: 'ACTIVE', password: ''
  }, source || {})
}

async function load () {
  try {
    const data = await userApi.page({ page: page.value, size: size.value, keyword: keyword.value })
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e) { toast(e.message, 'danger') }
}

function reload () { page.value = 1; load() }

function openCreate () { resetForm(); roleIds.value = []; showForm.value = true }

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

async function resetPassword (u) {
  const pwd = prompt(`为 ${u.username} 设置新密码`, 'Monitor@123')
  if (!pwd) return
  try {
    await userApi.resetPassword(u.id, pwd)
    toast('密码已重置', 'success')
  } catch (e) { toast(e.message, 'danger') }
}

async function remove (u) {
  if (!confirm(`删除用户 ${u.username}？`)) return
  try { await userApi.remove(u.id); load() } catch (e) { toast(e.message, 'danger') }
}

onMounted(async () => {
  roles.value = await roleApi.list().catch(() => [])
  load()
})
</script>

<style scoped>
.filter-bar { display: flex; gap: 8px; padding: 10px 14px; border-bottom: 1px solid var(--mon-border); }
.filter-bar .form-control { width: 220px; }
</style>