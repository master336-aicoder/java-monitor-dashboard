import { createRouter, createWebHistory } from 'vue-router'
import { auth } from '../stores/auth'

const routes = [
  { path: '/login', name: 'login', component: () => import('../views/LoginView.vue'), meta: { public: true, title: '登录' } },
  {
    path: '/',
    component: () => import('../layout/AppLayout.vue'),
    children: [
      { path: '', name: 'overview', component: () => import('../views/OverviewView.vue'), meta: { title: '总览' } },
      { path: 'hosts', name: 'hosts', component: () => import('../views/HostListView.vue'), meta: { title: '主机管理' } },
      { path: 'hosts/:id', name: 'host-detail', component: () => import('../views/HostDetailView.vue'), meta: { title: '主机详情' } },
      { path: 'components', name: 'components', component: () => import('../views/ComponentListView.vue'), meta: { title: '中间件' } },
      { path: 'lifecycle', name: 'lifecycle', component: () => import('../views/LifecycleView.vue'), meta: { title: '版本与生命周期' } },
      { path: 'collect-tasks', name: 'collect-tasks', component: () => import('../views/CollectTaskView.vue'), meta: { title: '采集任务' } },
      { path: 'metrics', name: 'metrics', component: () => import('../views/MetricView.vue'), meta: { title: '指标查询' } },
      { path: 'alert-rules', name: 'alert-rules', component: () => import('../views/AlertRuleView.vue'), meta: { title: '告警规则' } },
      { path: 'alerts', name: 'alerts', component: () => import('../views/AlertEventView.vue'), meta: { title: '告警事件' } },
      { path: 'silences', name: 'silences', component: () => import('../views/SilenceView.vue'), meta: { title: '静默规则' } },
    { path: 'notify', name: 'notify', component: () => import('../views/NotifyView.vue'), meta: { title: '通知配置' } },
      { path: 'dashboards', name: 'dashboards', component: () => import('../views/DashboardView.vue'), meta: { title: '自定义看板' } },
      { path: 'reports', name: 'reports', component: () => import('../views/ReportView.vue'), meta: { title: '报表' } },
      { path: 'users', name: 'users', component: () => import('../views/UserView.vue'), meta: { title: '用户管理' } },
      { path: 'roles', name: 'roles', component: () => import('../views/RoleView.vue'), meta: { title: '角色权限' } },
      { path: 'configs', name: 'configs', component: () => import('../views/ConfigView.vue'), meta: { title: '系统参数' } },
      { path: 'dicts', name: 'dicts', component: () => import('../views/DictView.vue'), meta: { title: '数据字典' } },
      { path: 'audit-logs', name: 'audit-logs', component: () => import('../views/AuditView.vue'), meta: { title: '审计日志' } },
      { path: 'profile', name: 'profile', component: () => import('../views/ProfileView.vue'), meta: { title: '个人中心' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes
})

router.beforeEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} - 统一监控平台` : '统一监控平台'
  if (!to.meta.public && !auth.token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.name === 'login' && auth.token) {
    return { name: 'overview' }
  }
  if (auth.token && auth.mustChangePassword && to.name !== 'profile') {
    return { name: 'profile', query: { tab: 'password' } }
  }
  return true
})

export default router