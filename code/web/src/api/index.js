import http from './http'

export const authApi = {
  login: (username, password) => http.post('/auth/login', { username, password }),
  me: () => http.get('/auth/me'),
  logout: () => http.post('/auth/logout')
}

export const overviewApi = {
  get: () => http.get('/overview')
}

export const hostApi = {
  page: (params) => http.get('/hosts', { params }),
  all: () => http.get('/hosts/all'),
  stats: () => http.get('/hosts/stats'),
  get: (id) => http.get(`/hosts/${id}`),
  create: (body) => http.post('/hosts', body),
  update: (id, body) => http.put(`/hosts/${id}`, body),
  remove: (id) => http.delete(`/hosts/${id}`),
  groups: () => http.get('/hosts/groups'),
  createGroup: (body) => http.post('/hosts/groups', body),
  removeGroup: (id) => http.delete(`/hosts/groups/${id}`),
  tags: (id) => http.get(`/hosts/${id}/tags`),
  replaceTags: (id, tags) => http.put(`/hosts/${id}/tags`, tags)
}

export const componentApi = {
  page: (params) => http.get('/components', { params }),
  all: () => http.get('/components/all'),
  stats: () => http.get('/components/stats'),
  create: (body) => http.post('/components', body),
  update: (id, body) => http.put(`/components/${id}`, body),
  remove: (id) => http.delete(`/components/${id}`),
  clusters: () => http.get('/components/clusters'),
  createCluster: (body) => http.post('/components/clusters', body),
  removeCluster: (id) => http.delete(`/components/clusters/${id}`)
}

export const lifecycleApi = {
  entries: (productType) => http.get('/lifecycle/entries', { params: { productType } }),
  saveEntry: (body) => http.post('/lifecycle/entries', body),
  removeEntry: (id) => http.delete(`/lifecycle/entries/${id}`),
  osVersion: (hostId) => http.get(`/lifecycle/hosts/${hostId}/os-version`),
  saveOsVersion: (hostId, body) => http.put(`/lifecycle/hosts/${hostId}/os-version`, body),
  eolSummary: () => http.get('/lifecycle/eol-summary')
}

export const collectApi = {
  page: (params) => http.get('/collect-tasks', { params }),
  create: (body) => http.post('/collect-tasks', body),
  update: (id, body) => http.put(`/collect-tasks/${id}`, body),
  remove: (id) => http.delete(`/collect-tasks/${id}`),
  run: (id) => http.post(`/collect-tasks/${id}/run`),
  runs: (id, params) => http.get(`/collect-tasks/${id}/runs`, { params }),
  runLogs: (runId) => http.get(`/collect-tasks/runs/${runId}/logs`),
  plugins: () => http.get('/collect-tasks/plugins'),
  test: (body) => http.post('/collect-tasks/test-connection', body),
  reload: () => http.post('/collect-tasks/reload')
}

export const metricApi = {
  definitions: (params) => http.get('/metrics/definitions', { params }),
  allDefinitions: () => http.get('/metrics/definitions/all'),
  getDefinition: (id) => http.get(`/metrics/definitions/${id}`),
  saveDefinition: (body) => http.post('/metrics/definitions', body),
  updateDefinition: (id, body) => http.put(`/metrics/definitions/${id}`, body),
  toggleDefinition: (id, enabled) => http.put(`/metrics/definitions/${id}/enabled`, null, { params: { enabled } }),
  removeDefinition: (id) => http.delete(`/metrics/definitions/${id}`),
  catalog: (params) => http.get('/metrics/catalog', { params }),
  categories: () => http.get('/metrics/categories'),
  coverage: (params) => http.get('/metrics/coverage', { params }),
  series: (params) => http.get('/metrics/series', { params }),
  latest: (params) => http.get('/metrics/latest', { params }),
  latestBatch: (params) => http.get('/metrics/latest-batch', { params })
}

export const alertApi = {
  page: (params) => http.get('/alerts', { params }),
  active: () => http.get('/alerts/active'),
  stats: () => http.get('/alerts/stats'),
  detail: (id) => http.get(`/alerts/${id}/detail`),
  timeline: (id) => http.get(`/alerts/${id}/timeline`),
  assignees: () => http.get('/alerts/assignees'),
  ack: (id, note) => http.post(`/alerts/${id}/ack`, { note }),
  assign: (id, body) => http.post(`/alerts/${id}/assign`, body),
  comment: (id, content) => http.post(`/alerts/${id}/comments`, { content }),
  close: (id, note) => http.post(`/alerts/${id}/close`, { note }),
  silences: () => http.get('/alerts/silences'),
  saveSilence: (body) => http.post('/alerts/silences', body),
  updateSilence: (id, body) => http.put(`/alerts/silences/${id}`, body),
  removeSilence: (id) => http.delete(`/alerts/silences/${id}`)
}

export const inboxApi = {
  page: (params) => http.get('/inbox', { params }),
  unreadCount: () => http.get('/inbox/unread-count'),
  read: (id) => http.post(`/inbox/${id}/read`),
  readAll: () => http.post('/inbox/read-all')
}

export const ruleApi = {
  page: (params) => http.get('/alert-rules', { params }),
  all: () => http.get('/alert-rules/all'),
  create: (body) => http.post('/alert-rules', body),
  update: (id, body) => http.put(`/alert-rules/${id}`, body),
  remove: (id) => http.delete(`/alert-rules/${id}`)
}

export const notifyApi = {
  channels: () => http.get('/notify/channels'),
  saveChannel: (body) => http.post('/notify/channels', body),
  removeChannel: (id) => http.delete(`/notify/channels/${id}`),
  policies: () => http.get('/notify/policies'),
  savePolicy: (body) => http.post('/notify/policies', body),
  removePolicy: (id) => http.delete(`/notify/policies/${id}`)
}

export const dashboardApi = {
  list: () => http.get('/dashboards'),
  get: (id) => http.get(`/dashboards/${id}`),
  render: (id, from, to) => http.get(`/dashboards/${id}/render`, { params: { from, to } }),
  save: (body) => http.post('/dashboards', body),
  remove: (id) => http.delete(`/dashboards/${id}`)
}

export const reportApi = {
  templates: () => http.get('/reports/templates'),
  saveTemplate: (body) => http.post('/reports/templates', body),
  removeTemplate: (id) => http.delete(`/reports/templates/${id}`),
  tasks: (params) => http.get('/reports/tasks', { params }),
  createTask: (body) => http.post('/reports/tasks', body),
  generate: (id) => http.post(`/reports/tasks/${id}/generate`),
  removeTask: (id) => http.delete(`/reports/tasks/${id}`),
  downloadUrl: (id) => `${import.meta.env.BASE_URL}api/v1/reports/tasks/${id}/download`,
  subscriptions: () => http.get('/reports/subscriptions'),
  saveSubscription: (body) => http.post('/reports/subscriptions', body),
  removeSubscription: (id) => http.delete(`/reports/subscriptions/${id}`)
}

export const userApi = {
  page: (params) => http.get('/users', { params }),
  get: (id) => http.get(`/users/${id}`),
  create: (body) => http.post('/users', body),
  update: (id, body) => http.put(`/users/${id}`, body),
  remove: (id) => http.delete(`/users/${id}`),
  roles: (id) => http.get(`/users/${id}/roles`),
  sessions: (id) => http.get(`/users/${id}/sessions`),
  loginHistory: (id, params) => http.get(`/users/${id}/login-history`, { params }),
  resetPassword: (id, password) => http.post(`/users/${id}/reset-password`, { password }),
  unlock: (id) => http.post(`/users/${id}/unlock`),
  forceLogout: (id) => http.post(`/users/${id}/force-logout`),
  passwordPolicy: () => http.get('/users/password-policy')
}

export const profileApi = {
  get: () => http.get('/profile'),
  update: (body) => http.put('/profile', body),
  changePassword: (body) => http.post('/profile/password', body),
  passwordPolicy: () => http.get('/profile/password-policy'),
  sessions: () => http.get('/profile/sessions'),
  revokeSession: (jti) => http.delete(`/profile/sessions/${jti}`),
  revokeOthers: () => http.post('/profile/sessions/revoke-others'),
  loginHistory: (params) => http.get('/profile/login-history', { params })
}

export const roleApi = {
  list: () => http.get('/roles'),
  permissions: (id) => http.get(`/roles/${id}/permissions`),
  allPermissions: () => http.get('/roles/permissions'),
  create: (body) => http.post('/roles', body),
  update: (id, body) => http.put(`/roles/${id}`, body),
  remove: (id) => http.delete(`/roles/${id}`)
}

export const configApi = {
  list: () => http.get('/configs'),
  save: (body) => http.post('/configs', body),
  remove: (id) => http.delete(`/configs/${id}`)
}

export const dictApi = {
  list: (dictCode) => http.get('/dicts', { params: { dictCode } }),
  grouped: () => http.get('/dicts/grouped'),
  save: (body) => http.post('/dicts', body),
  remove: (id) => http.delete(`/dicts/${id}`)
}

export const auditApi = {
  page: (params) => http.get('/audit-logs', { params })
}