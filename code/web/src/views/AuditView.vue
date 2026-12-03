<template>
  <div>
    <div class="d-flex justify-content-between align-items-end section-gap">
      <div>
        <h1 class="page-title">审计日志</h1>
        <p class="page-subtitle">共 {{ total }} 条操作记录</p>
      </div>
      <button class="btn btn-outline-primary btn-sm" @click="load"><i class="bi bi-arrow-clockwise"></i> 刷新</button>
    </div>

    <div class="card">
      <div class="filter-bar">
        <input v-model="filters.keyword" class="form-control form-control-sm" placeholder="用户 / 动作 / 资源" @keyup.enter="reload" />
        <button class="btn btn-primary btn-sm" @click="reload">查询</button>
      </div>
      <table class="table table-hover">
        <thead><tr><th>时间</th><th>用户</th><th>动作</th><th>资源</th><th>资源 ID</th><th>IP</th><th>结果</th><th>Trace ID</th></tr></thead>
        <tbody>
          <tr v-for="l in rows" :key="l.id">
            <td class="text-muted-3">{{ formatDateTime(l.createdAt) }}</td>
            <td>{{ l.username || '—' }}</td>
            <td class="mono">{{ l.action }}</td>
            <td>{{ l.resource }}</td>
            <td class="mono">{{ l.resourceId || '—' }}</td>
            <td class="mono">{{ l.ip || '—' }}</td>
            <td>
              <span class="badge" :class="l.result === 'SUCCESS' ? 'badge-soft-success' : 'badge-soft-danger'">
                {{ l.result === 'SUCCESS' ? '成功' : '失败' }}
              </span>
            </td>
            <td class="mono text-muted-3">{{ l.traceId }}</td>
          </tr>
          <tr v-if="!rows.length"><td colspan="8"><div class="empty-state"><i class="bi bi-clock-history"></i>暂无审计日志</div></td></tr>
        </tbody>
      </table>
      <AppPagination v-model:page="page" v-model:size="size" :total="total" @update:page="load" @update:size="reload" />
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { auditApi } from '../api'
import AppPagination from '../components/AppPagination.vue'
import { toast } from '../components/toast'
import { formatDateTime } from '../utils/format'

const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const filters = reactive({ keyword: '' })

async function load () {
  try {
    const data = await auditApi.page({ page: page.value, size: size.value, keyword: filters.keyword })
    rows.value = data.records || []
    total.value = data.total || 0
  } catch (e) { toast(e.message, 'danger') }
}

function reload () { page.value = 1; load() }

onMounted(load)
</script>

<style scoped>
.filter-bar { display: flex; gap: 8px; padding: 10px 14px; border-bottom: 1px solid var(--mon-border); }
.filter-bar .form-control { width: 240px; }
</style>