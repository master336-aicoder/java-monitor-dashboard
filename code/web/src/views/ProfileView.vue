<template>
  <div>
    <div class="section-gap">
      <h1 class="page-title">个人中心</h1>
      <p class="page-subtitle">维护个人资料、修改密码、管理登录会话</p>
    </div>

    <div v-if="mustChange" class="alert alert-warning d-flex align-items-center gap-2 py-2">
      <i class="bi bi-exclamation-triangle"></i>
      <span>当前账号使用初始密码或被管理员重置，请先修改密码后继续使用系统。</span>
    </div>

    <div class="row g-3">
      <div class="col-lg-5">
        <div class="card p-3">
          <div class="d-flex align-items-center gap-3 mb-3">
            <span class="avatar-lg">{{ initials }}</span>
            <div>
              <div class="fw-semibold">{{ profile.realName || profile.username }}</div>
              <div class="text-muted-3 small">
                {{ profile.username }}
                <span v-for="name in profile.roleNames" :key="name" class="tag tag-role ms-1">{{ name }}</span>
              </div>
            </div>
          </div>
          <dl class="meta-grid">
            <dt>邮箱</dt><dd>{{ profile.email || '—' }}</dd>
            <dt>手机</dt><dd class="mono">{{ profile.phone || '—' }}</dd>
            <dt>状态</dt><dd>{{ profile.locked ? '已锁定' : (profile.status === 'ACTIVE' ? '启用' : '停用') }}</dd>
            <dt>最后登录</dt><dd>{{ formatDateTime(profile.lastLoginAt) }} <span class="mono text-muted-3">{{ profile.lastLoginIp || '' }}</span></dd>
            <dt>密码更新</dt><dd>{{ formatDateTime(profile.pwdUpdatedAt) }}</dd>
          </dl>
          <hr />
          <h6 class="mb-2">资料修改</h6>
          <div class="mb-2">
            <label class="form-label">姓名</label>
            <input v-model="form.realName" class="form-control form-control-sm" />
          </div>
          <div class="mb-2">
            <label class="form-label">邮箱</label>
            <input v-model="form.email" class="form-control form-control-sm" />
          </div>
          <div class="mb-3">
            <label class="form-label">手机</label>
            <input v-model="form.phone" class="form-control form-control-sm" />
          </div>
          <button class="btn btn-primary btn-sm" @click="saveProfile">保存资料</button>
        </div>
      </div>

      <div class="col-lg-7">
        <div class="card p-3 mb-3">
          <h6 class="mb-3">修改密码</h6>
          <div class="row g-2">
            <div class="col-md-4">
              <label class="form-label">当前密码</label>
              <input v-model="pwd.oldPassword" type="password" class="form-control form-control-sm" />
            </div>
            <div class="col-md-4">
              <label class="form-label">新密码</label>
              <input v-model="pwd.newPassword" type="password" class="form-control form-control-sm" />
            </div>
            <div class="col-md-4">
              <label class="form-label">确认新密码</label>
              <input v-model="pwd.confirm" type="password" class="form-control form-control-sm" />
            </div>
          </div>
          <div v-if="policyHints.length" class="hint-box mt-2">
            <i class="bi bi-info-circle"></i> 密码要求：{{ policyHints.join('；') }}
          </div>
          <button class="btn btn-primary btn-sm mt-3" @click="changePassword">更新密码</button>
        </div>

        <div class="card p-3 mb-3">
          <div class="d-flex justify-content-between align-items-center mb-2">
            <h6 class="mb-0">在线会话 <span class="text-muted-3 small">（{{ sessions.length }}）</span></h6>
            <button class="btn btn-outline-danger btn-sm" @click="revokeOthers">下线其他设备</button>
          </div>
          <table class="table table-sm align-middle">
            <thead><tr><th>登录时间</th><th>IP</th><th>客户端</th><th>最后活跃</th><th class="text-end">操作</th></tr></thead>
            <tbody>
              <tr v-for="s in sessions" :key="s.jti">
                <td>
                  {{ formatDateTime(s.loginAt) }}
                  <span v-if="s.current" class="tag tag-ok ms-1">当前</span>
                </td>
                <td class="mono">{{ s.ip || '—' }}</td>
                <td class="text-muted-3 small">{{ shortAgent(s.userAgent) }}</td>
                <td>{{ formatDateTime(s.lastActiveAt) }}</td>
                <td class="text-end">
                  <button v-if="!s.current" class="btn btn-outline-secondary btn-sm" @click="revoke(s)">下线</button>
                  <span v-else class="text-muted-3 small">—</span>
                </td>
              </tr>
              <tr v-if="!sessions.length"><td colspan="5" class="text-muted-3">暂无在线会话</td></tr>
            </tbody>
          </table>
        </div>

        <div class="card p-3">
          <h6 class="mb-2">登录历史</h6>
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
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { profileApi } from '../api'
import { auth, clearSession, setMustChangePassword } from '../stores/auth'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const route = useRoute()
const router = useRouter()
const profile = ref({})
const policy = ref(null)
const sessions = ref([])
const history = ref([])
const form = reactive({ realName: '', email: '', phone: '' })
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })

const mustChange = computed(() => !!auth.mustChangePassword)
const policyHints = computed(() => {
  const p = policy.value
  if (!p) return []
  if (Array.isArray(p.hints) && p.hints.length) return p.hints
  const hints = []
  if (p.minLength) hints.push(`长度不少于 ${p.minLength} 位`)
  if (p.complexity) hints.push(`包含大写字母、小写字母、数字、特殊符号中的至少 ${p.complexity} 类`)
  if (p.expireDays) hints.push(`每 ${p.expireDays} 天需要更换密码`)
  return hints
})
const initials = computed(() => {
  const name = profile.value.realName || profile.value.username || '?'
  return name.slice(0, 1).toUpperCase()
})

function shortAgent (ua) {
  if (!ua) return '—'
  return ua.length > 40 ? ua.slice(0, 40) + '…' : ua
}

async function loadProfile () {
  const data = await profileApi.get()
  profile.value = data
  form.realName = data.realName || ''
  form.email = data.email || ''
  form.phone = data.phone || ''
  auth.user = { ...(auth.user || {}), ...data }
}

async function loadSessions () {
  sessions.value = await profileApi.sessions().catch(() => [])
}

async function loadHistory () {
  const data = await profileApi.loginHistory({ page: 1, size: 15 }).catch(() => null)
  history.value = data?.records || []
}

async function saveProfile () {
  try {
    profile.value = await profileApi.update({ ...form })
    toast('资料已保存', 'success')
  } catch (e) { toast(e.message, 'danger') }
}

async function changePassword () {
  if (!pwd.oldPassword || !pwd.newPassword) { toast('请填写完整密码信息', 'warning'); return }
  if (pwd.newPassword !== pwd.confirm) { toast('两次输入的新密码不一致', 'warning'); return }
  try {
    await profileApi.changePassword({ oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
    toast('密码已更新，请重新登录', 'success')
    setMustChangePassword(false)
    pwd.oldPassword = ''
    pwd.newPassword = ''
    pwd.confirm = ''
    setTimeout(() => { clearSession(); router.push({ name: 'login' }) }, 1200)
  } catch (e) { toast(e.message, 'danger') }
}

async function revoke (session) {
  if (!confirm('确认将该会话强制下线？')) return
  try {
    await profileApi.revokeSession(session.jti)
    toast('会话已下线', 'success')
    loadSessions()
  } catch (e) { toast(e.message, 'danger') }
}

async function revokeOthers () {
  if (!confirm('下线除当前设备外的全部会话？')) return
  try {
    await profileApi.revokeOthers()
    toast('其他会话已下线', 'success')
    loadSessions()
  } catch (e) { toast(e.message, 'danger') }
}

onMounted(async () => {
  policy.value = await profileApi.passwordPolicy().catch(() => null)
  await loadProfile().catch((e) => toast(e.message, 'danger'))
  await loadSessions()
  await loadHistory()
  if (route.query.tab === 'password') {
    document.querySelector('input[type=password]')?.focus()
  }
})
</script>

<style scoped>
.avatar-lg {
  width: 46px; height: 46px; border-radius: 50%;
  background: var(--mon-primary); color: #fff; font-size: 18px;
  display: inline-flex; align-items: center; justify-content: center;
}
.meta-grid { display: grid; grid-template-columns: 76px 1fr; gap: 6px 10px; font-size: 13px; margin: 0; }
.meta-grid dt { color: var(--mon-text-3); font-weight: 400; }
.meta-grid dd { margin: 0; color: var(--mon-text); }
.tag { display: inline-block; padding: 1px 6px; border-radius: 2px; font-size: 11px; background: #eef1f5; color: var(--mon-text-2); }
.tag-role { background: #e8f0f9; color: var(--mon-accent); margin-right: 4px; }
.tag-ok { background: #e6f4ea; color: #1e7e34; }
.tag-danger { background: #fdecec; color: #c0392b; }
.hint-box { background: #f5f7fa; border: 1px solid var(--mon-border); border-radius: 4px; padding: 8px 10px; font-size: 12px; color: var(--mon-text-2); }
</style>