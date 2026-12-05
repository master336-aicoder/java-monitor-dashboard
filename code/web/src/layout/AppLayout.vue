<template>
  <div class="app-shell">
    <aside class="sidebar">
      <div class="brand">
        <i class="bi bi-activity"></i>
        <span>统一监控平台</span>
      </div>
      <nav class="nav-groups">
        <template v-for="group in visibleGroups" :key="group.title">
          <div class="nav-group-title">{{ group.title }}</div>
          <router-link
            v-for="item in group.items"
            :key="item.to"
            :to="item.to"
            class="nav-item"
            :class="{ active: isActive(item.to) }"
          >
            <i :class="['bi', item.icon]"></i>
            <span>{{ item.label }}</span>
          </router-link>
        </template>
      </nav>
      <div class="sidebar-footer">v1.0.0 · {{ envLabel }}</div>
    </aside>

    <div class="main-area">
      <header class="topbar">
        <div class="crumb">
          <span class="crumb-root">监控中心</span>
          <i class="bi bi-chevron-right"></i>
          <span>{{ route.meta.title || '总览' }}</span>
        </div>
        <div class="topbar-actions">
          <span class="health-pill" :class="apiHealth ? 'ok' : 'down'">
            <i class="bi bi-circle-fill"></i>{{ apiHealth ? '服务正常' : '连接异常' }}
          </span>
          <div class="bell-wrap">
            <button class="btn btn-link bell-btn" :title="unread ? `${unread} 条未读通知` : '暂无未读通知'" @click="toggleInbox">
              <i class="bi bi-bell"></i>
              <span v-if="unread" class="bell-badge">{{ unread > 99 ? '99+' : unread }}</span>
            </button>
            <div v-if="inboxOpen" class="inbox-panel">
              <div class="inbox-head">
                <span>通知</span>
                <button class="btn btn-link btn-sm p-0" :disabled="!unread" @click="markAll">全部已读</button>
              </div>
              <ul class="inbox-list">
                <li v-for="m in messages" :key="m.id" :class="{ unread: !m.read }" @click="openMessage(m)">
                  <div class="inbox-title">
                    <span class="lvl" :class="'lvl-' + (m.level || 'P4').toLowerCase()">{{ m.level }}</span>
                    {{ m.title }}
                  </div>
                  <div class="inbox-content">{{ m.content }}</div>
                  <div class="inbox-time">{{ formatDateTime(m.createdAt) }}</div>
                </li>
                <li v-if="!messages.length" class="inbox-empty">暂无通知</li>
              </ul>
              <div class="inbox-foot">
                <a href="#" @click.prevent="goAlerts">查看全部告警</a>
              </div>
            </div>
          </div>
          <div class="user-box dropdown">
            <button class="btn btn-link user-btn dropdown-toggle" data-bs-toggle="dropdown">
              <span class="avatar">{{ initials }}</span>
              <span class="user-name">{{ auth.user?.realName || auth.user?.username || '未登录' }}</span>
            </button>
            <ul class="dropdown-menu dropdown-menu-end">
              <li><h6 class="dropdown-header">{{ auth.user?.username }}</h6></li>
              <li><a class="dropdown-item" href="#" @click.prevent="router.push('/profile')">个人中心</a></li>
              <li><a class="dropdown-item" href="#" @click.prevent="router.push('/profile?tab=password')">修改密码</a></li>
              <li><hr class="dropdown-divider" /></li>
              <li><a class="dropdown-item" href="#" @click.prevent="logout">退出登录</a></li>
            </ul>
          </div>
        </div>
      </header>

      <main class="content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { auth, can, clearSession } from '../stores/auth'
import { authApi, inboxApi } from '../api'
import http from '../api/http'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const route = useRoute()
const router = useRouter()
const apiHealth = ref(true)
const envLabel = import.meta.env.MODE === 'production' ? '生产' : '开发'

const groups = [
  {
    title: '监控视图',
    items: [
      { to: '/', label: '总览', icon: 'bi-speedometer2', perm: 'overview:view' },
      { to: '/dashboards', label: '自定义看板', icon: 'bi-grid-1x2', perm: 'dashboard:view' }
    ]
  },
  {
    title: '资产与版本',
    items: [
      { to: '/hosts', label: '主机管理', icon: 'bi-hdd-network', perm: 'host:view' },
      { to: '/components', label: '中间件', icon: 'bi-boxes', perm: 'component:view' },
      { to: '/lifecycle', label: '版本与生命周期', icon: 'bi-calendar-event', perm: 'lifecycle:view' }
    ]
  },
  {
    title: '采集与指标',
    items: [
      { to: '/collect-tasks', label: '采集任务', icon: 'bi-arrow-repeat', perm: 'collect:view' },
      { to: '/metrics', label: '指标查询', icon: 'bi-graph-up', perm: 'metric:view' }
    ]
  },
  {
    title: '告警中心',
    items: [
      { to: '/alerts', label: '告警事件', icon: 'bi-bell', perm: 'alert:view' },
      { to: '/alert-rules', label: '告警规则', icon: 'bi-sliders', perm: 'alert:rule' },
      { to: '/silences', label: '静默规则', icon: 'bi-bell-slash', perm: 'alert:rule' },
    { to: '/notify', label: '通知配置', icon: 'bi-send', perm: 'notify:view' }
    ]
  },
  {
    title: '报表与系统',
    items: [
      { to: '/reports', label: '报表', icon: 'bi-file-earmark-text', perm: 'report:view' },
      { to: '/users', label: '用户管理', icon: 'bi-people', perm: 'system:user' },
      { to: '/roles', label: '角色权限', icon: 'bi-shield-lock', perm: 'system:role' },
      { to: '/configs', label: '系统参数', icon: 'bi-gear', perm: 'system:config' },
      { to: '/dicts', label: '数据字典', icon: 'bi-journal-text', perm: 'system:config' },
      { to: '/audit-logs', label: '审计日志', icon: 'bi-clock-history', perm: 'system:audit' }
    ]
  }
]

const visibleGroups = computed(() =>
  groups
    .map((g) => ({ ...g, items: g.items.filter((i) => can(i.perm)) }))
    .filter((g) => g.items.length > 0)
)

const initials = computed(() => {
  const name = auth.user?.realName || auth.user?.username || '?'
  return name.slice(0, 1).toUpperCase()
})

function isActive (to) {
  if (to === '/') return route.path === '/'
  return route.path === to || route.path.startsWith(to + '/')
}

async function logout () {
  try {
    await authApi.logout()
  } catch {
    /* ignore */
  }
  clearSession()
  router.push({ name: 'login' })
}


const inboxOpen = ref(false)
const messages = ref([])
const unread = ref(0)

async function loadUnread () {
  if (!auth.token) return
  try {
    const data = await inboxApi.unreadCount()
    unread.value = data.unread || 0
  } catch { /* keep last value */ }
}

async function toggleInbox () {
  inboxOpen.value = !inboxOpen.value
  if (inboxOpen.value) await loadMessages()
}

async function loadMessages () {
  try {
    const data = await inboxApi.page({ page: 1, size: 10 })
    messages.value = data.records || []
  } catch (e) { toast(e.message, 'danger') }
}

async function openMessage (m) {
  if (!m.read) {
    try {
      await inboxApi.read(m.id)
      m.read = true
      unread.value = Math.max(unread.value - 1, 0)
    } catch { /* ignore */ }
  }
  if (m.eventId) {
    inboxOpen.value = false
    router.push('/alerts')
  }
}

async function markAll () {
  try {
    await inboxApi.readAll()
    unread.value = 0
    messages.value = messages.value.map(m => ({ ...m, read: true }))
  } catch (e) { toast(e.message, 'danger') }
}

function goAlerts () {
  inboxOpen.value = false
  router.push('/alerts')
}

onMounted(async () => {
  try {
    await http.get('/ping')
    apiHealth.value = true
  } catch {
    apiHealth.value = false
  }
  loadUnread()
  setInterval(loadUnread, 60000)
})
</script>

<style scoped>
.app-shell { display: flex; min-height: 100vh; }
.sidebar {
  width: 220px;
  flex: 0 0 220px;
  background: var(--mon-primary);
  color: #dce5ef;
  display: flex;
  flex-direction: column;
  position: sticky;
  top: 0;
  height: 100vh;
}
.brand {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 16px;
  font-size: 14px;
  font-weight: 600;
  color: #fff;
  border-bottom: 1px solid rgba(255, 255, 255, 0.12);
  letter-spacing: 0.02em;
}
.brand i { font-size: 17px; color: #8fb9e0; }
.nav-groups { flex: 1; overflow-y: auto; padding: 10px 0 20px; }
.nav-group-title {
  padding: 10px 16px 6px;
  font-size: 11px;
  text-transform: uppercase;
  letter-spacing: 0.08em;
  color: #8fa3b8;
}
.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 16px;
  color: #cfdcea;
  font-size: 13px;
  border-left: 3px solid transparent;
}
.nav-item:hover { background: rgba(255, 255, 255, 0.07); color: #fff; }
.nav-item.active {
  background: rgba(255, 255, 255, 0.12);
  color: #fff;
  border-left-color: #7fb0dd;
  font-weight: 600;
}
.nav-item i { width: 16px; font-size: 14px; }
.sidebar-footer {
  padding: 10px 16px;
  font-size: 11px;
  color: #8fa3b8;
  border-top: 1px solid rgba(255, 255, 255, 0.1);
}
.main-area { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.topbar {
  height: 56px;
  background: #fff;
  border-bottom: 1px solid var(--mon-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  position: sticky;
  top: 0;
  z-index: 20;
}
.crumb { display: flex; align-items: center; gap: 8px; font-size: 13px; color: var(--mon-text-2); }
.crumb-root { color: var(--mon-text-3); }
.crumb i { font-size: 10px; color: var(--mon-text-3); }
.topbar-actions { display: flex; align-items: center; gap: 16px; }
.health-pill { font-size: 12px; color: var(--mon-text-3); display: flex; align-items: center; gap: 6px; }
.health-pill i { font-size: 7px; }
.health-pill.ok i { color: var(--mon-success); }
.health-pill.down i { color: var(--mon-danger); }
.user-btn { display: flex; align-items: center; gap: 8px; color: var(--mon-text); text-decoration: none; }
.avatar {
  width: 26px; height: 26px; border-radius: 50%;
  background: var(--mon-primary); color: #fff;
  display: inline-flex; align-items: center; justify-content: center; font-size: 12px;
}
.user-name { font-size: 13px; }
.content { padding: 16px 20px 32px; }
.bell-wrap { position: relative; }
.bell-btn { color: var(--mon-text-2); padding: 2px 4px; position: relative; text-decoration: none; }
.bell-btn:hover { color: var(--mon-accent); }
.bell-badge {
  position: absolute; top: -4px; right: -8px; min-width: 16px; height: 16px; padding: 0 4px;
  border-radius: 8px; background: var(--mon-danger); color: #fff; font-size: 10px; line-height: 16px; text-align: center;
}
.inbox-panel {
  position: absolute; right: -8px; top: 34px; width: 340px; background: #fff;
  border: 1px solid var(--mon-border); border-radius: 4px; box-shadow: 0 8px 24px rgba(15, 26, 38, .14); z-index: 1040;
}
.inbox-head { display: flex; justify-content: space-between; align-items: center; padding: 10px 12px; border-bottom: 1px solid var(--mon-border); font-size: 13px; font-weight: 600; color: var(--mon-primary); }
.inbox-list { list-style: none; margin: 0; padding: 0; max-height: 340px; overflow-y: auto; }
.inbox-list li { padding: 10px 12px; border-bottom: 1px solid #f0f3f7; cursor: pointer; }
.inbox-list li:hover { background: #f7f9fc; }
.inbox-list li.unread { background: #f2f7fd; }
.inbox-title { font-size: 13px; color: #24303c; display: flex; align-items: center; gap: 6px; }
.inbox-content { font-size: 12px; color: var(--mon-text-3); margin-top: 3px; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.inbox-time { font-size: 11px; color: var(--mon-text-3); margin-top: 4px; }
.inbox-empty { text-align: center; color: var(--mon-text-3); font-size: 12px; padding: 24px 0 !important; cursor: default; }
.inbox-foot { padding: 8px 12px; text-align: center; border-top: 1px solid var(--mon-border); }
.inbox-foot a { font-size: 12px; color: var(--mon-accent); text-decoration: none; }
.lvl { font-size: 10px; padding: 0 4px; border-radius: 2px; background: #eef2f7; color: #4a5a6a; }
.lvl-p1 { background: #fdecea; color: #b03a2e; }
.lvl-p2 { background: #fdf1e3; color: #a5651a; }
.lvl-p3 { background: #eef4fb; color: #2e6ba8; }
@media (max-width: 992px) {
  .sidebar { width: 60px; flex-basis: 60px; }
  .brand span, .nav-item span, .nav-group-title, .sidebar-footer { display: none; }
  .nav-item { justify-content: center; padding: 10px 0; }
}
</style>