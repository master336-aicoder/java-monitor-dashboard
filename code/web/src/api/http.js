import axios from 'axios'
import { auth } from '../stores/auth'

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
    const message = body?.message || error.message || 'Request failed'
    if (status === 401) {
      auth.clear()
      if (!location.hash.includes('/login')) {
        location.href = import.meta.env.BASE_URL + 'login'
      }
    }
    return Promise.reject(new Error(message))
  }
)

function randomTraceId () {
  const hex = '0123456789abcdef'
  let out = ''
  for (let i = 0; i < 32; i += 1) out += hex[Math.floor(Math.random() * 16)]
  return out
}

export default http