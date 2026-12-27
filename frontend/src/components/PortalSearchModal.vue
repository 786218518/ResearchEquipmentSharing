<template>
  <Teleport to="body">
    <div
      v-if="open"
      class="search-backdrop"
      role="dialog"
      aria-modal="true"
      aria-label="全站搜索"
      @click.self="close"
    >
      <div class="search-dialog">
        <div class="search-head">
          <div class="search-tabs" role="tablist">
            <button
              type="button"
              class="search-tab"
              :class="{ active: mode === 'instrument' }"
              role="tab"
              :aria-selected="mode === 'instrument'"
              @click="mode = 'instrument'"
            >
              仪器设备
            </button>
            <button
              type="button"
              class="search-tab"
              :class="{ active: mode === 'news' }"
              role="tab"
              :aria-selected="mode === 'news'"
              @click="mode = 'news'"
            >
              通知文章
            </button>
          </div>
          <button type="button" class="search-close" aria-label="关闭搜索" @click="close">
            <X :size="20" />
          </button>
        </div>

        <form class="search-form" @submit.prevent="submit">
          <Search :size="18" class="search-icon" />
          <input
            ref="inputRef"
            v-model="keyword"
            type="text"
            class="search-input"
            :placeholder="mode === 'instrument' ? '输入仪器名称、型号，如：扫描电子显微镜' : '输入公告标题或正文关键词'"
          />
          <button type="submit" class="btn btn-primary search-submit">搜索</button>
        </form>

        <div class="search-hot">
          <span class="search-hot-label">{{ mode === 'instrument' ? '热门仪器：' : '推荐检索：' }}</span>
          <button
            v-for="term in activeHotTerms"
            :key="term"
            type="button"
            class="hot-chip"
            @click="quickSelect(term)"
          >
            {{ term }}
          </button>
        </div>

        <div v-if="mode === 'news' && searchedNews" class="news-results">
          <div v-if="newsLoading" class="result-hint">正在检索通知公告...</div>
          <div v-else-if="newsError" class="result-hint err">{{ newsError }}</div>
          <div v-else-if="matchedNews.length === 0" class="result-hint">未找到包含该关键词的通知公告</div>
          <ul v-else class="news-result-list">
            <li v-for="item in matchedNews" :key="item.id">
              <RouterLink
                :to="{ path: '/news', query: { id: item.id } }"
                class="news-result-link"
                @click="close"
              >
                <span class="news-result-title">{{ item.title }}</span>
                <span class="news-result-date tabular">{{ formatDateOnly(item.createdAt) }}</span>
              </RouterLink>
            </li>
          </ul>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<script setup>
import { ref, computed, watch, nextTick, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { Search, X } from 'lucide-vue-next'
import { HOT_SEARCHES } from '@/constants/domain'
import { newsApi } from '@/api/services'
import { formatDateOnly } from '@/utils/format'

const props = defineProps({
  open: { type: Boolean, default: false }
})

const emit = defineEmits(['close'])
const router = useRouter()

const mode = ref('instrument')
const keyword = ref('')
const inputRef = ref(null)

const newsList = ref([])
const newsLoaded = ref(false)
const newsLoading = ref(false)
const newsError = ref('')
const searchedNews = ref(false)

const newsHotTerms = ['预约', '维护', '开放', '电镜']
const activeHotTerms = computed(() => (mode.value === 'instrument' ? HOT_SEARCHES : newsHotTerms))

const matchedNews = computed(() => {
  const q = keyword.value.trim().toLowerCase()
  if (!q) return newsList.value.slice(0, 6)
  return newsList.value
    .filter(
      (n) =>
        String(n.title || '').toLowerCase().includes(q) ||
        String(n.content || '').toLowerCase().includes(q)
    )
    .slice(0, 8)
})

function close() {
  emit('close')
}

async function ensureNewsLoaded() {
  if (newsLoaded.value) return
  newsLoading.value = true
  newsError.value = ''
  try {
    const data = await newsApi.list()
    newsList.value = Array.isArray(data) ? data : []
    newsLoaded.value = true
  } catch (err) {
    newsError.value = err.message || '加载公告失败'
  } finally {
    newsLoading.value = false
  }
}

async function submit() {
  const q = keyword.value.trim()
  if (mode.value === 'instrument') {
    close()
    router.push(q ? { path: '/instruments', query: { q } } : { path: '/instruments' })
    return
  }
  searchedNews.value = true
  await ensureNewsLoaded()
}

function quickSelect(term) {
  keyword.value = term
  submit()
}

function onKeydown(e) {
  if (e.key === 'Escape' && props.open) close()
}

watch(
  () => props.open,
  async (val) => {
    if (val) {
      window.addEventListener('keydown', onKeydown)
      await nextTick()
      inputRef.value?.focus()
    } else {
      window.removeEventListener('keydown', onKeydown)
      searchedNews.value = false
    }
  }
)

watch(mode, () => {
  searchedNews.value = false
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
})
</script>

<style scoped>
.search-backdrop {
  position: fixed;
  inset: 0;
  z-index: 1100;
  background: rgba(14, 42, 82, 0.48);
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 96px 16px 24px;
}

.search-dialog {
  width: 100%;
  max-width: 680px;
  background: #ffffff;
  border-radius: 5px;
  box-shadow: var(--shadow-lg);
  padding: 20px 24px 24px;
}

.search-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--border);
  margin-bottom: 16px;
}

.search-tabs {
  display: flex;
  gap: 20px;
}

.search-tab {
  position: relative;
  border: none;
  background: transparent;
  padding: 8px 2px 12px;
  font-size: 15px;
  font-weight: 500;
  color: var(--text-muted);
  cursor: pointer;
}

.search-tab.active {
  color: var(--brand-blue);
  font-weight: 700;
}

.search-tab.active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: -1px;
  height: 2px;
  background: var(--brand-blue);
}

.search-close {
  border: none;
  background: transparent;
  color: var(--text-muted);
  cursor: pointer;
  width: 32px;
  height: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 4px;
}

.search-close:hover {
  background: var(--surface-muted);
  color: var(--text-main);
}

.search-form {
  display: flex;
  align-items: center;
  gap: 10px;
  border: 1px solid var(--brand-blue);
  border-radius: 4px;
  padding: 4px 4px 4px 12px;
  background: #fff;
}

.search-icon {
  color: var(--brand-blue);
  flex-shrink: 0;
}

.search-input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  height: 36px;
  font-size: 14px;
  color: var(--text-main);
}

.search-submit {
  height: 36px;
  padding: 0 20px;
}

.search-hot {
  margin-top: 14px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
}

.search-hot-label {
  color: var(--text-muted);
}

.hot-chip {
  border: 1px solid var(--border-strong);
  background: var(--surface-subtle);
  color: var(--text-body);
  padding: 2px 10px;
  border-radius: 3px;
  font-size: 12px;
  cursor: pointer;
}

.hot-chip:hover {
  border-color: var(--brand-blue);
  color: var(--brand-blue);
  background: var(--brand-sky);
}

.news-results {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--border);
  max-height: 280px;
  overflow-y: auto;
}

.result-hint {
  font-size: 13px;
  color: var(--text-muted);
  padding: 8px 0;
}

.result-hint.err {
  color: var(--danger);
}

.news-result-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.news-result-link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 9px 8px;
  border-bottom: 1px solid var(--surface-muted);
  color: var(--text-main);
}

.news-result-link:hover {
  background: var(--brand-sky);
  color: var(--brand-blue);
}

.news-result-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.news-result-date {
  font-size: 12px;
  color: var(--text-muted);
  flex-shrink: 0;
}
</style>
