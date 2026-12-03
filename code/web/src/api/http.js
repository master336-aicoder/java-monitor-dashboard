import axios from 'axios'
import { auth, clearSession } from '../stores/auth'

const http = axios.create({
  baseURL: import.meta.env.BASE_URL + 'api/v1',
  timeout: 30000
})

http.interceptors.request.use((config) => {
  if (auth.token) {
    config.headers.Authorization = `Bearer ${auth.token}`
  }
  config.headers['X-Trace-Id'] = randomTraceId()
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === '0') return body.data
      return Promise.reject(new Error(body.message || body.code))
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data
    const message = body?.message || friendlyMessage(status, error.message)
    if (status === 401) {
      clearSession()
      if (!location.pathname.endsWith('/login')) {
        location.href = import.meta.env.BASE_URL + 'login'
      }
    }
    return Promise.reject(new Error(message))
  }
)

// Network-level failures carry an English axios message, map them to copy that
// matches the rest of the console.
function friendlyMessage (status, raw) {
  if (status === 403) return '没有访问权限，请联系管理员'
  if (status === 404) return '请求的资源不存在'
  if (status === 429) return '请求过于频繁，请稍后重试'
  if (status >= 500) return '服务暂时不可用，请稍后重试'
  if (!status) return '网络连接失败，请检查后端服务是否可用'
  return raw || '请求失败'
}

function randomTraceId () {
  const hex = '0123456789abcdef'
  let out = ''
  for (let i = 0; i < 32; i += 1) out += hex[Math.floor(Math.random() * 16)]
  return out
}

export default http