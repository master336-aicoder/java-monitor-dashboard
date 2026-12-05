<template>
  <div class="login-page">
    <div class="login-brand">
      <div class="brand-inner">
        <i class="bi bi-activity"></i>
        <h1>统一监控平台</h1>
        <p>主机 · 操作系统 · 中间件 · 指标 · 告警 一体化运维监控</p>
        <ul>
          <li><i class="bi bi-check2"></i>主动检查与 Agent 双模式采集</li>
          <li><i class="bi bi-check2"></i>四级存储分层，长周期指标回溯</li>
          <li><i class="bi bi-check2"></i>阈值 / 基线 / 表达式 / 无数据 四类告警</li>
        </ul>
      </div>
    </div>
    <div class="login-form-wrap">
      <form class="login-card" @submit.prevent="submit">
        <h2>登录</h2>
        <p class="login-tip">请使用平台账号登录监控控制台</p>
        <div class="mb-3">
          <label class="form-label">用户名</label>
          <input v-model="form.username" class="form-control" autocomplete="username" placeholder="admin" />
        </div>
        <div class="mb-3">
          <label class="form-label">密码</label>
          <input v-model="form.password" type="password" class="form-control" autocomplete="current-password" placeholder="••••••••" />
        </div>
        <div v-if="error" class="alert alert-danger py-2 px-3">{{ error }}</div>
        <button class="btn btn-primary w-100" :disabled="loading">
          {{ loading ? '登录中…' : '登录' }}
        </button>
        <p class="login-hint">初始账号 admin / Monitor@123，首次登录后请修改密码。</p>
      </form>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { authApi } from '../api'
import { setSession } from '../stores/auth'

const router = useRouter()
const route = useRoute()
const form = reactive({ username: 'admin', password: '' })
const loading = ref(false)
const error = ref('')

async function submit () {
  error.value = ''
  if (!form.username || !form.password) {
    error.value = '请输入用户名和密码'
    return
  }
  loading.value = true
  try {
    const data = await authApi.login(form.username, form.password)
    setSession(data)
    // A freshly created or admin-reset account must change its password before using the platform.
    if (data.mustChangePassword) {
      router.replace('/profile?tab=password&force=1')
      return
    }
    router.replace(route.query.redirect || '/')
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page { display: flex; min-height: 100vh; background: var(--mon-bg); }
.login-brand {
  flex: 1.15;
  background: linear-gradient(150deg, #142c46 0%, #1b3a5c 45%, #2e6ba8 100%);
  color: #e6eef7;
  display: flex;
  align-items: center;
  padding: 0 8%;
}
.brand-inner i { font-size: 34px; color: #8fb9e0; }
.brand-inner h1 { font-size: 28px; font-weight: 600; margin: 14px 0 10px; letter-spacing: 0.02em; }
.brand-inner p { color: #b9cde2; font-size: 14px; margin-bottom: 26px; }
.brand-inner ul { list-style: none; padding: 0; margin: 0; }
.brand-inner li { font-size: 13px; color: #cfdcea; margin-bottom: 10px; display: flex; gap: 8px; align-items: center; }
.brand-inner li i { color: #7fb0dd; }
.login-form-wrap { flex: 1; display: flex; align-items: center; justify-content: center; padding: 24px; }
.login-card {
  width: 100%;
  max-width: 360px;
  background: #fff;
  border: 1px solid var(--mon-border);
  border-radius: var(--mon-radius-lg);
  box-shadow: var(--mon-shadow);
  padding: 28px 26px;
}
.login-card h2 { font-size: 18px; font-weight: 600; margin-bottom: 4px; }
.login-tip { font-size: 12px; color: var(--mon-text-3); margin-bottom: 20px; }
.login-hint { font-size: 11px; color: var(--mon-text-3); margin: 14px 0 0; text-align: center; }
@media (max-width: 860px) { .login-brand { display: none; } }
</style>