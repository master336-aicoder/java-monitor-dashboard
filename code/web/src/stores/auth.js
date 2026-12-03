import { reactive } from 'vue'

const STORAGE_KEY = 'monitor.auth'

function load () {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? JSON.parse(raw) : {}
  } catch {
    return {}
  }
}

const saved = load()

export const auth = reactive({
  token: saved.token || '',
  refreshToken: saved.refreshToken || '',
  user: saved.user || null,
  permissions: saved.permissions || []
})

export function setSession (data) {
  auth.token = data.accessToken
  auth.refreshToken = data.refreshToken
  auth.user = data.user
  auth.permissions = data.permissions || data.user?.permissions || []
  localStorage.setItem(STORAGE_KEY, JSON.stringify({
    token: auth.token,
    refreshToken: auth.refreshToken,
    user: auth.user,
    permissions: auth.permissions
  }))
}

export function clearSession () {
  auth.token = ''
  auth.refreshToken = ''
  auth.user = null
  auth.permissions = []
  localStorage.removeItem(STORAGE_KEY)
}

export function can (code) {
  if (!code) return true
  const list = auth.permissions || []
  return list.includes('*') || list.includes(code)
}