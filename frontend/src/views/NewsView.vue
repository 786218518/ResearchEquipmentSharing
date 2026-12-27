<template>
  <div>
    <section class="page-header">
      <div class="container page-header-inner">
        <div>
          <h1 class="page-title">通知公告</h1>
          <p class="page-subtitle">平台开放通知、设备维护计划与科研共享动态</p>
        </div>
      </div>
    </section>

    <section class="container news-section">
      <LoadingState v-if="loading" text="正在加载通知公告..." />
      <div v-else-if="errorMsg" class="alert alert-error">
        <AlertCircle :size="18" />
        <span>{{ errorMsg }}</span>
      </div>
      <EmptyState
        v-else-if="items.length === 0"
        title="暂无通知公告"
        description="主管部门发布新通知后将在此实时展示。"
      />

      <div v-else class="news-layout">
        <article
          v-for="item in items"
          :key="item.id"
          class="card news-card"
          :class="{ expanded: activeId === item.id }"
        >
          <div class="news-card-head" @click="toggle(item.id)">
            <div class="news-head-left">
              <span class="news-badge">公告</span>
              <h2 class="news-card-title">{{ item.title }}</h2>
            </div>
            <div class="news-head-right">
              <span class="news-card-date tabular">{{ formatDateTime(item.createdAt) }}</span>
              <ChevronDown
                :size="18"
                class="chevron"
                :class="{ rotated: activeId === item.id }"
              />
            </div>
          </div>
          <div v-if="activeId === item.id" class="news-card-body">
            {{ item.content }}
          </div>
          <p v-else class="news-card-preview">{{ item.content }}</p>
        </article>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { AlertCircle, ChevronDown } from 'lucide-vue-next'
import { newsApi } from '@/api/services'
import { formatDateTime } from '@/utils/format'
import LoadingState from '@/components/LoadingState.vue'
import EmptyState from '@/components/EmptyState.vue'

const route = useRoute()
const items = ref([])
const loading = ref(true)
const errorMsg = ref('')
const activeId = ref(null)

function toggle(id) {
  activeId.value = activeId.value === id ? null : id
}

onMounted(async () => {
  try {
    const data = await newsApi.list()
    items.value = Array.isArray(data) ? data : []
    const queryId = Number(route.query.id)
    if (queryId && items.value.some((n) => n.id === queryId)) {
      activeId.value = queryId
    } else if (items.value.length > 0) {
      activeId.value = items.value[0].id
    }
  } catch (err) {
    errorMsg.value = err.message
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.news-section {
  padding-top: 28px;
  padding-bottom: 52px;
}

.news-layout {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.news-card {
  overflow: hidden;
  transition: border-color 0.15s ease;
}

.news-card.expanded {
  border-color: var(--brand-border-blue);
}

.news-card-head {
  padding: 18px 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  cursor: pointer;
}

.news-card-head:hover {
  background: #fafcff;
}

.news-head-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.news-badge {
  font-size: 12px;
  font-weight: 600;
  color: var(--brand-primary);
  background: var(--brand-sky);
  padding: 2px 8px;
  border-radius: 4px;
  flex-shrink: 0;
}

.news-card-title {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-main);
}

.news-head-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.news-card-date {
  font-size: 13px;
  color: var(--text-muted);
}

.chevron {
  color: var(--text-muted);
  transition: transform 0.2s ease;
}

.chevron.rotated {
  transform: rotate(180deg);
}

.news-card-preview {
  margin: 0;
  padding: 0 22px 16px;
  font-size: 14px;
  color: var(--text-muted);
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.news-card-body {
  padding: 16px 22px 22px;
  border-top: 1px solid var(--border);
  font-size: 15px;
  line-height: 1.8;
  color: var(--text-body);
  white-space: pre-line;
  background: #fcfdff;
}

@media (max-width: 640px) {
  .news-card-head {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
