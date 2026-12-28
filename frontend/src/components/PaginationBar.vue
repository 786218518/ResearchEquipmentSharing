<template>
  <nav
    class="pagination-bar"
    aria-label="分页导航"
  >
    <div class="pg-summary tabular">
      <span>共 <strong>{{ safeTotal }}</strong> 条</span>
      <span v-if="safeTotalPages > 0" class="pg-pos">第 {{ safePage }} / {{ safeTotalPages }} 页</span>
    </div>

    <div class="pg-controls">
      <label class="pg-size-wrap">
        <span class="pg-size-label">每页</span>
        <select
          class="pg-size-select tabular"
          aria-label="每页显示条数"
          :value="size"
          :disabled="loading"
          @change="onSizeChange"
        >
          <option v-for="opt in pageSizes" :key="opt" :value="opt">{{ opt }} 条</option>
        </select>
      </label>

      <div v-if="safeTotalPages > 0" class="pg-pages" role="group" aria-label="页码选择">
        <button
          type="button"
          class="pg-btn pg-nav-btn"
          aria-label="上一页"
          :disabled="loading || safePage <= 1"
          @click="goPage(safePage - 1)"
        >
          上一页
        </button>

        <template v-for="(item, idx) in pageItems" :key="item === '...' ? `gap-${idx}` : `p-${item}`">
          <span v-if="item === '...'" class="pg-ellipsis" aria-hidden="true">…</span>
          <button
            v-else
            type="button"
            class="pg-btn pg-num-btn tabular"
            :class="{ active: item === safePage }"
            :aria-label="`第 ${item} 页`"
            :aria-current="item === safePage ? 'page' : undefined"
            :disabled="loading"
            @click="goPage(item)"
          >
            {{ item }}
          </button>
        </template>

        <button
          type="button"
          class="pg-btn pg-nav-btn"
          aria-label="下一页"
          :disabled="loading || safePage >= safeTotalPages"
          @click="goPage(safePage + 1)"
        >
          下一页
        </button>
      </div>
    </div>
  </nav>
</template>

<script setup>
import { computed } from 'vue'
import { buildPageItems, PAGE_SIZE_OPTIONS } from '@/utils/pagination'

const props = defineProps({
  page: { type: Number, required: true },
  size: { type: Number, required: true },
  total: { type: Number, required: true },
  totalPages: { type: Number, required: true },
  pageSizes: { type: Array, default: () => PAGE_SIZE_OPTIONS },
  loading: { type: Boolean, default: false }
})

const emit = defineEmits(['update:page', 'update:size'])

const safeTotal = computed(() => Math.max(0, Number(props.total) || 0))
const safeTotalPages = computed(() => Math.max(0, Number(props.totalPages) || 0))
const safePage = computed(() => Math.max(1, Number(props.page) || 1))
const pageItems = computed(() => buildPageItems(safePage.value, safeTotalPages.value))

function goPage(next) {
  if (props.loading) return
  if (next < 1 || (safeTotalPages.value > 0 && next > safeTotalPages.value)) return
  if (next === safePage.value) return
  emit('update:page', next)
}

function onSizeChange(ev) {
  const next = Number.parseInt(ev.target.value, 10)
  if (!Number.isFinite(next) || next === props.size) return
  emit('update:size', next)
}
</script>

<style scoped>
.pagination-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 16px;
  background: #ffffff;
  border: 1px solid #e5ebf3;
  border-radius: 3px;
  margin-top: 14px;
  font-size: 13px;
  color: #4b5563;
}

.pg-summary {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  white-space: nowrap;
}

.pg-summary strong {
  color: #1f2937;
}

.pg-pos {
  color: #6b7280;
}

.pg-controls {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  min-width: 0;
}

.pg-size-wrap {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  white-space: nowrap;
}

.pg-size-label {
  color: #6b7280;
}

.pg-size-select {
  height: 30px;
  padding: 0 8px;
  border: 1px solid #d7dfe9;
  border-radius: 3px;
  background: #ffffff;
  color: #374151;
  font-size: 13px;
  cursor: pointer;
}

.pg-size-select:focus-visible {
  outline: 2px solid #1d75e5;
  outline-offset: 1px;
}

.pg-pages {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}

.pg-btn {
  height: 30px;
  min-width: 30px;
  padding: 0 8px;
  border: 1px solid #d7dfe9;
  border-radius: 3px;
  background: #ffffff;
  color: #374151;
  font-size: 13px;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: border-color 0.14s ease, color 0.14s ease, background 0.14s ease;
}

.pg-btn:hover:not(:disabled) {
  border-color: #1d75e5;
  color: #1d75e5;
}

.pg-btn:focus-visible {
  outline: 2px solid #1d75e5;
  outline-offset: 1px;
}

.pg-btn.active {
  background: #1d75e5;
  border-color: #1d75e5;
  color: #ffffff;
  font-weight: 600;
}

.pg-btn:disabled {
  color: #cbd5e1;
  border-color: #e5e7eb;
  cursor: not-allowed;
}

.pg-nav-btn {
  padding: 0 10px;
  white-space: nowrap;
}

.pg-ellipsis {
  padding: 0 4px;
  color: #9ca3af;
  user-select: none;
}

@media (max-width: 640px) {
  .pagination-bar {
    padding: 10px 12px;
    gap: 8px;
  }

  .pg-controls {
    width: 100%;
    justify-content: space-between;
    gap: 8px;
  }

  .pg-pages {
    width: 100%;
    gap: 4px;
  }

  .pg-btn {
    height: 32px;
    min-width: 32px;
    padding: 0 7px;
    font-size: 12px;
  }

  .pg-nav-btn {
    padding: 0 8px;
  }
}
</style>
