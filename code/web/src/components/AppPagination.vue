<template>
  <div class="pager">
    <span class="pager-info">共 {{ total }} 条 · 第 {{ page }}/{{ totalPages }} 页</span>
    <div class="pager-actions">
      <select class="form-select form-select-sm" :value="size" @change="$emit('update:size', Number($event.target.value))">
        <option v-for="s in sizes" :key="s" :value="s">{{ s }} 条/页</option>
      </select>
      <button class="btn btn-outline-secondary btn-sm" :disabled="page <= 1" @click="$emit('update:page', page - 1)">
        <i class="bi bi-chevron-left"></i>
      </button>
      <button class="btn btn-outline-secondary btn-sm" :disabled="page >= totalPages" @click="$emit('update:page', page + 1)">
        <i class="bi bi-chevron-right"></i>
      </button>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
const props = defineProps({
  page: { type: Number, default: 1 },
  size: { type: Number, default: 20 },
  total: { type: Number, default: 0 },
  sizes: { type: Array, default: () => [10, 20, 50, 100] }
})
defineEmits(['update:page', 'update:size'])
const totalPages = computed(() => Math.max(1, Math.ceil(props.total / props.size)))
</script>

<style scoped>
.pager { display: flex; align-items: center; justify-content: space-between; padding: 10px 14px; border-top: 1px solid var(--mon-border); }
.pager-info { font-size: 12px; color: var(--mon-text-3); }
.pager-actions { display: flex; align-items: center; gap: 6px; }
.pager-actions .form-select { width: 96px; }
</style>