<template>
  <div v-if="modelValue" class="modal-backdrop-custom" @click.self="close">
    <div class="modal-dialog-custom" :style="{ maxWidth: width }">
      <div class="modal-header">
        <h6 class="modal-title">{{ title }}</h6>
        <button type="button" class="btn-close" @click="close"></button>
      </div>
      <div class="modal-body">
        <slot />
      </div>
      <div class="modal-footer">
        <slot name="footer">
          <button class="btn btn-outline-secondary btn-sm" @click="close">取消</button>
          <button class="btn btn-primary btn-sm" :disabled="loading" @click="$emit('confirm')">
            {{ loading ? '处理中…' : confirmText }}
          </button>
        </slot>
      </div>
    </div>
  </div>
</template>

<script setup>
const props = defineProps({
  modelValue: Boolean,
  title: { type: String, default: '' },
  width: { type: String, default: '560px' },
  confirmText: { type: String, default: '保存' },
  loading: Boolean
})
const emit = defineEmits(['update:modelValue', 'confirm'])

function close () {
  emit('update:modelValue', false)
}
</script>

<style scoped>
.modal-backdrop-custom {
  position: fixed; inset: 0; background: rgba(20, 32, 48, 0.42);
  display: flex; align-items: flex-start; justify-content: center;
  padding: 60px 16px; z-index: 1050; overflow-y: auto;
}
.modal-dialog-custom {
  width: 100%; background: #fff; border-radius: var(--mon-radius-lg);
  box-shadow: 0 12px 32px rgba(20, 44, 70, 0.22);
}
</style>