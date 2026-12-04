<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">角色权限</h1>
        <p class="page-subtitle">共 {{ roles.length }} 个角色</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="openCreate"><i class="bi bi-plus-lg"></i> 新增角色</button>
    </div>

    <div class="row g-3">
      <div class="col-lg-5">
        <div class="card">
          <div class="card-header">角色列表</div>
          <table class="table table-hover">
            <thead><tr><th>编码</th><th>名称</th><th>说明</th><th class="text-end">操作</th></tr></thead>
            <tbody>
              <tr v-for="r in roles" :key="r.id" :class="{ 'row-active': current && current.id === r.id }" style="cursor: pointer" @click="selectRole(r)">
                <td class="mono">{{ r.code }}</td>
                <td>{{ r.name }}</td>
                <td class="text-muted-3">{{ r.remark || '—' }}</td>
                <td class="text-end">
                  <button class="btn btn-outline-secondary btn-sm me-1" @click.stop="openEdit(r)">编辑</button>
                  <button class="btn btn-outline-danger btn-sm" @click.stop="remove(r)">删除</button>
                </td>
              </tr>
              <tr v-if="!roles.length"><td colspan="4"><div class="empty-state"><i class="bi bi-shield-lock"></i>暂无角色</div></td></tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="col-lg-7">
        <div class="card h-100">
          <div class="card-header d-flex justify-content-between align-items-center">
            <span>权限分配 {{ current ? '- ' + current.name : '' }}</span>
            <button class="btn btn-primary btn-sm" :disabled="!current || isAdmin" @click="savePermissions">保存权限</button>
          </div>
          <div class="p-3">
            <div v-if="isAdmin" class="alert alert-secondary py-2 px-3 mb-3 small">
              <i class="bi bi-info-circle"></i> 超级管理员角色拥有全部权限（通配 <span class="mono">*</span>），无需逐项分配。
            </div>
            <div v-if="current" class="permission-grid">
              <div v-for="group in groupedPermissions" :key="group.code" class="perm-group">
                <div class="perm-group-title">{{ group.name }}</div>
                <div v-for="item in group.items" :key="item.p.code" class="perm-item">
                  <label class="form-check">
                    <input class="form-check-input" type="checkbox" :value="item.p.code" v-model="checked" :disabled="isAdmin" />
                    <span class="form-check-label">{{ label(item.p) }}</span>
                  </label>
                  <label v-for="b in item.children" :key="b.code" class="form-check form-check-sub">
                    <input class="form-check-input" type="checkbox" :value="b.code" v-model="checked" :disabled="isAdmin" />
                    <span class="form-check-label">{{ label(b) }}</span>
                  </label>
                </div>
              </div>
            </div>
            <div v-else class="empty-state"><i class="bi bi-hand-index"></i>请选择左侧角色查看权限</div>
          </div>
        </div>
      </div>
    </div>

    <ModalDialog v-model="showForm" :title="form.id ? '编辑角色' : '新增角色'" @confirm="save">
      <div class="row g-2">
        <div class="col-6"><label class="form-label">角色编码 *</label><input v-model="form.code" class="form-control" /></div>
        <div class="col-6"><label class="form-label">角色名称 *</label><input v-model="form.name" class="form-control" /></div>
        <div class="col-12"><label class="form-label">说明</label><input v-model="form.remark" class="form-control" /></div>
      </div>
    </ModalDialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { roleApi } from '../api'
import ModalDialog from '../components/ModalDialog.vue'
import { toast } from '../components/toast'

const GROUP_OF = {
  dashboard: 'common',
  overview: 'common',
  host: 'asset',
  component: 'asset',
  lifecycle: 'asset',
  collect: 'collect',
  metric: 'collect',
  alert: 'alert',
  notify: 'alert',
  report: 'report',
  system: 'system'
}

const MODULE_ORDER = ['common', 'asset', 'collect', 'alert', 'report', 'system']

const MODULE_TEXT = {
  common: '通用视图',
  asset: '资产与版本',
  collect: '采集与指标',
  alert: '告警中心',
  report: '报表',
  system: '系统管理'
}

const PERM_TEXT = {
  'dashboard:view': '查看看板',
  'overview:view': '查看总览',
  'host:view': '查看主机',
  'host:edit': '编辑主机',
  'component:view': '查看中间件',
  'component:edit': '编辑中间件',
  'lifecycle:view': '查看版本生命周期',
  'lifecycle:edit': '编辑版本生命周期',
  'collect:view': '查看采集任务',
  'collect:edit': '编辑采集任务',
  'metric:view': '查看指标',
  'alert:view': '查看告警事件',
  'alert:edit': '告警确认与关闭',
  'alert:rule': '管理告警规则',
  'notify:view': '查看通知配置',
  'notify:edit': '编辑通知配置',
  'report:view': '查看报表',
  'report:edit': '管理报表',
  'system:user': '管理用户',
  'system:role': '管理角色',
  'system:config': '管理系统参数',
  'system:audit': '查看审计日志'
}

const roles = ref([])
const permissions = ref([])
const current = ref(null)
const checked = ref([])
const showForm = ref(false)
const form = reactive({ id: null, code: '', name: '', remark: '' })

const isAdmin = computed(() => current.value?.code === 'ADMIN')

const groupedPermissions = computed(() => {
  const groups = new Map()
  for (const p of permissions.value) {
    const prefix = (p.code || '').split(':')[0]
    const key = GROUP_OF[prefix] || 'system'
    if (!groups.has(key)) groups.set(key, { code: key, name: MODULE_TEXT[key] || key, items: [] })
    groups.get(key).items.push({ p, children: [] })
  }
  for (const g of groups.values()) {
    g.items.sort((a, b) => (a.p.sortNo || 0) - (b.p.sortNo || 0))
  }
  return MODULE_ORDER.filter((k) => groups.has(k)).map((k) => groups.get(k))
})

function label (p) {
  return PERM_TEXT[p.code] || p.name
}

async function load () {
  try {
    roles.value = await roleApi.list()
    if (!current.value && roles.value.length) await selectRole(roles.value[0])
  } catch (e) { toast(e.message, 'danger') }
}

async function selectRole (r) {
  current.value = r
  if (r.code === 'ADMIN') {
    checked.value = permissions.value.map((p) => p.code)
    return
  }
  try {
    const ids = await roleApi.permissions(r.id)
    checked.value = (ids || []).map((id) => permissions.value.find((p) => p.id === id)?.code).filter(Boolean)
  } catch { checked.value = [] }
}

function openCreate () {
  Object.assign(form, { id: null, code: '', name: '', remark: '' })
  showForm.value = true
}

function openEdit (r) {
  Object.assign(form, r)
  showForm.value = true
}

async function save () {
  if (!form.code || !form.name) { toast('编码与名称必填', 'warning'); return }
  try {
    if (form.id) await roleApi.update(form.id, { ...form })
    else await roleApi.create({ ...form })
    toast('保存成功', 'success')
    showForm.value = false
    load()
  } catch (e) { toast(e.message, 'danger') }
}

async function savePermissions () {
  try {
    const ids = checked.value.map((code) => permissions.value.find((p) => p.code === code)?.id).filter(Boolean)
    await roleApi.update(current.value.id, { ...current.value, permissionIds: ids })
    toast('权限已保存，重新登录后生效', 'success')
  } catch (e) { toast(e.message, 'danger') }
}

async function remove (r) {
  if (!confirm(`删除角色 ${r.name}？`)) return
  try { await roleApi.remove(r.id); load() } catch (e) { toast(e.message, 'danger') }
}

onMounted(async () => {
  permissions.value = await roleApi.allPermissions().catch(() => [])
  load()
})
</script>

<style scoped>
.row-active { background: #eef4fb; }
.permission-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 18px; }
.perm-group-title { font-size: 12px; font-weight: 600; color: var(--mon-text-2); margin-bottom: 6px; }
.perm-item { margin-bottom: 6px; }
.form-check { margin-bottom: 2px; }
.form-check-sub { padding-left: 2.1rem; }
.form-check-label { font-size: 12px; }
</style>