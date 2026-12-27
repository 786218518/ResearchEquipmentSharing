<template>
  <Teleport to="body">
    <div class="toast-stack" aria-live="polite">
      <div v-for="item in state.items" :key="item.id" class="toast-item" :class="`toast-${item.type}`">
        <CheckCircle2 v-if="item.type === 'success'" :size="17" />
        <AlertCircle v-else-if="item.type === 'error'" :size="17" />
        <Info v-else :size="17" />
        <span class="toast-msg">{{ item.message }}</span>
        <button type="button" class="toast-close" aria-label="关闭提示" @click="remove(item.id)">
          <X :size="14" />
        </button>
      </div>
    </div>
  </Teleport>
</template>

<script setup>
import { CheckCircle2, AlertCircle, Info, X } from 'lucide-vue-next'
import { useToast } from '@/stores/toast'

const { state, remove } = useToast()
</script>

<style scoped>
.toast-stack {
  position: fixed;
  top: 20px;
  right: 20px;
  z-index: 1200;
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-width: min(380px, calc(100vw - 32px));
}

.toast-item {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 11px 14px;
  border-radius: var(--radius-sm);
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-md);
  font-size: 14px;
  color: var(--text-main);
}

.toast-success {
  border-left: 3px solid var(--success);
  color: var(--success);
}

.toast-error {
  border-left: 3px solid var(--danger);
  color: var(--danger);
}

.toast-info {
  border-left: 3px solid var(--brand-primary);
  color: var(--brand-blue);
}

.toast-msg {
  flex: 1;
  color: var(--text-main);
}

.toast-close {
  border: none;
  background: transparent;
  color: var(--text-muted);
  cursor: pointer;
  padding: 2px;
  display: flex;
}
</style>
