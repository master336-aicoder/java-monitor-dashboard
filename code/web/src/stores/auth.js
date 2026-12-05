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
  permissions: saved.permissions || [],
  mustChangePassword: saved.mustChangePassword || false
})

function persist () {
  localStorage.setItem(STORAGE_KEY, JSON.stringify({
    token: auth.token,
    refreshToken: auth.refreshToken,
    user: auth.user,
    permissions: auth.permissions,
    mustChangePassword: auth.mustChangePassword
  }))
}

export function setSession (data) {
  auth.token = data.accessToken
  auth.refreshToken = data.refreshToken
  auth.user = data.user
  auth.permissions = data.permissions || data.user?.permissions || []
  auth.mustChangePassword = !!data.mustChangePassword
  persist()
}

export function setMustChangePassword (value) {
  auth.mustChangePassword = !!value
  persist()
}

export function clearSession () {
  auth.token = ''
  auth.refreshToken = ''
  auth.user = null
  auth.permissions = []
  auth.mustChangePassword = false
  localStorage.removeItem(STORAGE_KEY)
}

export function can (code) {
  if (!code) return true
  const list = auth.permissions || []
  return list.includes('*') || list.includes(code)
}