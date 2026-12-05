<template>
  <span class="badge" :class="cls">{{ text }}</span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  value: { type: [String, Number, Boolean], default: '' },
  kind: { type: String, default: 'generic' }
})

const MAPS = {
  host: {
    ONLINE: ['badge-soft-success', '在线'],
    OFFLINE: ['badge-soft-danger', '离线'],
    UNKNOWN: ['badge-soft-muted', '未知']
  },
  component: {
    RUNNING: ['badge-soft-success', '运行中'],
    STOPPED: ['badge-soft-danger', '已停止'],
    ABNORMAL: ['badge-soft-danger', '异常'],
    DEGRADED: ['badge-soft-warning', '降级'],
    UNKNOWN: ['badge-soft-muted', '未知']
  },
  alert: {
    PENDING: ['badge-soft-warning', '待确认'],
    FIRING: ['badge-soft-danger', '告警中'],
    ACK: ['badge-soft-info', '已确认'],
    RESOLVED: ['badge-soft-success', '已恢复'],
    CLOSED: ['badge-soft-muted', '已关闭']
  },
  level: {
    P1: ['badge-soft-danger', 'P1'],
    P2: ['badge-soft-warning', 'P2'],
    P3: ['badge-soft-info', 'P3'],
    P4: ['badge-soft-muted', 'P4']
  },
  run: {
    SUCCESS: ['badge-soft-success', '成功'],
    PARTIAL: ['badge-soft-warning', '部分成功'],
    FAILED: ['badge-soft-danger', '失败'],
    RUNNING: ['badge-soft-info', '执行中']
  },
  enabled: {
    true: ['badge-soft-success', '启用'],
    false: ['badge-soft-muted', '停用']
  },
  user: {
    ACTIVE: ['badge-soft-success', '启用'],
    DISABLED: ['badge-soft-muted', '停用'],
    LOCKED: ['badge-soft-danger', '已锁定']
  }
}

const cls = computed(() => {
  const map = MAPS[props.kind] || {}
  const hit = map[String(props.value)]
  return hit ? hit[0] : 'badge-soft-muted'
})
const text = computed(() => {
  const map = MAPS[props.kind] || {}
  const hit = map[String(props.value)]
  return hit ? hit[1] : (props.value === null || props.value === undefined || props.value === '' ? '—' : String(props.value))
})
</script>