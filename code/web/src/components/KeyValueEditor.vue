<template>
  <div class="kv-editor">
    <div v-for="(row, idx) in rows" :key="idx" class="d-flex gap-2 mb-2 align-items-center">
      <input
        v-model="row.key"
        class="form-control form-control-sm mono"
        style="max-width: 200px"
        placeholder="键，如 username"
        @input="emit"
      />
      <input
        v-model="row.value"
        :type="isSecret(row.key) ? 'password' : 'text'"
        class="form-control form-control-sm mono"
        placeholder="值"
        @input="emit"
      />
      <button type="button" class="btn btn-outline-danger btn-sm" title="删除该行" @click="removeRow(idx)">
        <i class="bi bi-x-lg"></i>
      </button>
    </div>

    <div v-if="!rows.length" class="text-muted-3 small mb-2">暂无参数，点击下方按钮添加。</div>

    <div class="d-flex flex-wrap align-items-center gap-2">
      <button type="button" class="btn btn-outline-secondary btn-sm" @click="addRow()">
        <i class="bi bi-plus-lg"></i> 添加一行
      </button>
      <template v-if="presets.length">
        <span class="text-muted-3 small">常用：</span>
        <button
          v-for="preset in presets"
          :key="preset.key"
          type="button"
          class="btn btn-light btn-sm border"
          :disabled="hasKey(preset.key)"
          @click="addRow(preset.key, preset.value || '')"
        >{{ preset.label || preset.key }}</button>
      </template>
    </div>
    <div v-if="hint" class="form-text">{{ hint }}</div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'

const props = defineProps({
  modelValue: { type: String, default: '{}' },
  presets: { type: Array, default: () => [] },
  secretKeys: { type: Array, default: () => ['password', 'secret', 'token', 'apiKey'] },
  hint: { type: String, default: '' }
})
const emitModel = defineEmits(['update:modelValue'])

const rows = ref([])
let syncing = false

function parse (raw) {
  try {
    const parsed = JSON.parse(raw || '{}')
    if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return []
    return Object.keys(parsed).map((key) => ({ key, value: parsed[key] == null ? '' : String(parsed[key]) }))
  } catch {
    return []
  }
}

function isSecret (key) {
  const k = String(key || '').toLowerCase()
  return props.secretKeys.some((s) => k.includes(String(s).toLowerCase()))
}

function hasKey (key) {
  return rows.value.some((r) => r.key === key)
}

function addRow (key = '', value = '') {
  rows.value.push({ key, value })
  emit()
}

function removeRow (idx) {
  rows.value.splice(idx, 1)
  emit()
}

function emit () {
  if (syncing) return
  const out = {}
  for (const row of rows.value) {
    const key = String(row.key || '').trim()
    if (!key) continue
    out[key] = row.value
  }
  emitModel('update:modelValue', JSON.stringify(out))
}

watch(
  () => props.modelValue,
  (value) => {
    const next = parse(value)
    const current = JSON.stringify(rows.value)
    if (JSON.stringify(next) === current) return
    syncing = true
    rows.value = next
    syncing = false
  },
  { immediate: true }
)
</script>