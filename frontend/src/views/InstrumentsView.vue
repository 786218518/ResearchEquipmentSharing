<template>
  <div class="list-page">
    <div class="list-container">
      <!-- Compact breadcrumb -->
      <nav class="breadcrumb" aria-label="当前位置">
        <span class="bc-prefix">当前位置：</span>
        <RouterLink to="/" class="bc-link">首页</RouterLink>
        <span class="bc-sep">&gt;</span>
        <span class="bc-current">预约服务</span>
      </nav>

      <!-- Category row panel -->
      <section class="panel cat-panel" aria-label="仪器分类">
        <span class="cat-label">仪器分类：</span>
        <div class="cat-list">
          <button
            type="button"
            class="cat-btn"
            :class="{ active: filters.category === '' }"
            @click="selectCategory('')"
          >
            全部仪器
          </button>
          <button
            v-for="cat in CATEGORIES"
            :key="cat.key"
            type="button"
            class="cat-btn"
            :class="{ active: filters.category === cat.label }"
            @click="selectCategory(cat.label)"
          >
            {{ cat.label }}
          </button>
        </div>
      </section>

      <!-- Search, sort & compact dropdown filter bar -->
      <form class="panel toolbar-panel" @submit.prevent="applyFilters">
        <div class="toolbar-primary">
          <div class="search-box">
            <Search :size="15" class="search-icon" />
            <input
              v-model="filters.q"
              type="text"
              class="search-input"
              placeholder="搜索名称或型号"
              @keyup.enter="applyFilters"
            />
          </div>

          <button type="submit" class="search-submit-btn">搜索</button>

          <div class="sort-tabs" role="group" aria-label="排序方式">
            <button
              type="button"
              class="sort-tab"
              :class="{ active: sortBy === 'popular' }"
              @click="sortBy = 'popular'"
            >
              <span>热门</span>
              <ArrowUpDown :size="12" />
            </button>
            <button
              type="button"
              class="sort-tab"
              :class="{ active: sortBy === 'latest' }"
              @click="sortBy = 'latest'"
            >
              <span>最新</span>
              <ArrowUpDown :size="12" />
            </button>
            <button
              type="button"
              class="sort-tab"
              :class="{ active: sortBy === 'rating' }"
              @click="sortBy = 'rating'"
            >
              <span>评分</span>
              <ArrowUpDown :size="12" />
            </button>
          </div>

          <button
            type="button"
            class="mobile-filter-toggle"
            @click="mobileFiltersOpen = !mobileFiltersOpen"
          >
            <SlidersHorizontal :size="14" />
            <span>{{ mobileFiltersOpen ? '收起筛选' : '筛选' }}</span>
          </button>
        </div>

        <div class="toolbar-dropdowns" :class="{ open: mobileFiltersOpen }">
          <select
            id="f-status"
            v-model="filters.status"
            class="filter-select"
            aria-label="设备状态"
            @change="applyFilters"
          >
            <option value="">设备状态</option>
            <option value="AVAILABLE">可预约</option>
            <option value="MAINTENANCE">维护中</option>
          </select>

          <select
            id="f-campus"
            v-model="filters.campus"
            class="filter-select"
            aria-label="所在校区"
            @change="applyFilters"
          >
            <option value="">所在校区</option>
            <option v-for="c in CAMPUSES" :key="c" :value="c">{{ c }}</option>
          </select>

          <select
            id="f-unit"
            v-model="filters.unitId"
            class="filter-select"
            aria-label="仪器单位"
            @change="applyFilters"
          >
            <option value="">仪器单位</option>
            <option v-for="unit in units" :key="unit.id" :value="String(unit.id)">
              {{ unit.name }}
            </option>
          </select>

          <label class="date-filter-wrap" aria-label="可约日期">
            <span class="date-prefix">日期</span>
            <input
              id="f-date"
              v-model="filters.date"
              type="date"
              class="filter-date tabular"
              :min="today"
              :max="maxDate"
              @change="applyFilters"
            />
          </label>

          <button
            type="button"
            class="reset-icon-btn"
            title="重置筛选"
            aria-label="重置筛选"
            @click="resetFilters"
          >
            <RotateCcw :size="14" />
          </button>
        </div>
      </form>

      <!-- Main two-column layout: 920 + 20 + 260 -->
      <div class="content-layout">
        <main class="main-col">
          <div v-if="hasActiveFilters" class="active-bar">
            <span class="active-summary tabular">
              共找到 <strong>{{ sortedInstruments.length }}</strong> 台符合条件的仪器
            </span>
            <div class="active-chips">
              <span v-if="filters.q" class="chip">关键词：{{ filters.q }}</span>
              <span v-if="filters.category" class="chip">分类：{{ filters.category }}</span>
              <span v-if="filters.campus" class="chip">校区：{{ filters.campus }}</span>
              <span v-if="filters.unitId" class="chip">单位：{{ activeUnitName }}</span>
              <span v-if="filters.status" class="chip">
                状态：{{ filters.status === 'AVAILABLE' ? '可预约' : '维护中' }}
              </span>
              <span v-if="filters.date" class="chip tabular">可约：{{ filters.date }}</span>
              <button type="button" class="clear-link" @click="resetFilters">清空筛选</button>
            </div>
          </div>

          <LoadingState v-if="loading" text="正在查询共享仪器..." />
          <div v-else-if="errorMsg" class="alert alert-error">
            <AlertCircle :size="18" />
            <span>{{ errorMsg }}</span>
          </div>
          <EmptyState
            v-else-if="sortedInstruments.length === 0"
            title="未找到匹配的仪器"
            description="可以尝试放宽关键词、更换校区或清除指定可约日期后重试。"
          >
            <template #action>
              <button type="button" class="btn btn-secondary" @click="resetFilters">清除所有筛选</button>
            </template>
          </EmptyState>
          <div v-else class="instrument-rows">
            <InstrumentCard
              v-for="item in sortedInstruments"
              :key="item.id"
              :instrument="item"
              :selected-date="filters.date"
            />
          </div>
        </main>

        <!-- Right 260px Hot Instruments Sidebar -->
        <aside class="side-col">
          <section class="panel hot-panel">
            <h2 class="side-heading">热门仪器</h2>
            <p v-if="hotInstruments.length === 0" class="side-empty">暂无排行数据</p>
            <ol v-else class="hot-list">
              <li v-for="(item, idx) in hotInstruments" :key="item.id" class="hot-item">
                <RouterLink :to="`/instruments/${item.id}`" class="hot-link">
                  <span class="hot-rank" :class="{ top: idx < 3 }">{{ idx + 1 }}</span>
                  <span class="hot-name">{{ item.name }}</span>
                  <span class="hot-count tabular">{{ item.count }}次</span>
                </RouterLink>
              </li>
            </ol>
          </section>
        </aside>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search, SlidersHorizontal, AlertCircle, RotateCcw, ArrowUpDown } from 'lucide-vue-next'
import { CATEGORIES, CAMPUSES, normalizeCategoryLabel } from '@/constants/domain'
import { instrumentApi, unitApi, statsApi } from '@/api/services'
import { getBeijingToday, getMaxBookingDate } from '@/utils/format'
import InstrumentCard from '@/components/InstrumentCard.vue'
import LoadingState from '@/components/LoadingState.vue'
import EmptyState from '@/components/EmptyState.vue'

const route = useRoute()
const router = useRouter()

const today = getBeijingToday()
const maxDate = getMaxBookingDate()

const units = ref([])
const instruments = ref([])
const hotInstruments = ref([])
const loading = ref(true)
const errorMsg = ref('')
const mobileFiltersOpen = ref(false)
const sortBy = ref('popular')

const filters = reactive({
  q: '',
  category: '',
  unitId: '',
  campus: '',
  status: '',
  date: ''
})

const hasActiveFilters = computed(
  () =>
    Boolean(
      filters.q.trim() ||
        filters.category ||
        filters.unitId ||
        filters.campus ||
        filters.status ||
        filters.date
    )
)

const activeUnitName = computed(() => {
  const match = units.value.find((u) => String(u.id) === String(filters.unitId))
  return match ? match.name : filters.unitId
})

const sortedInstruments = computed(() => {
  const list = [...instruments.value]
  if (sortBy.value === 'popular') {
    list.sort((a, b) => (b.bookingCount || 0) - (a.bookingCount || 0) || (a.id || 0) - (b.id || 0))
  } else if (sortBy.value === 'latest') {
    list.sort((a, b) => (b.id || 0) - (a.id || 0))
  } else if (sortBy.value === 'rating') {
    list.sort((a, b) => (b.rating || 0) - (a.rating || 0) || (b.reviewCount || 0) - (a.reviewCount || 0))
  }
  return list
})

function syncFiltersFromRoute() {
  const rawCategory = String(route.query.category || '').trim()
  filters.q = String(route.query.q || '')
  filters.category = rawCategory ? normalizeCategoryLabel(rawCategory) : ''
  filters.unitId = String(route.query.unitId || '')
  filters.campus = String(route.query.campus || '')
  filters.status = String(route.query.status || '')
  filters.date = String(route.query.date || '')
}

function buildRouteQuery() {
  const query = {}
  if (filters.q.trim()) query.q = filters.q.trim()
  if (filters.category) query.category = filters.category
  if (filters.unitId) query.unitId = filters.unitId
  if (filters.campus) query.campus = filters.campus
  if (filters.status) query.status = filters.status
  if (filters.date) query.date = filters.date
  return query
}

function applyFilters() {
  router.replace({ path: '/instruments', query: buildRouteQuery() })
}

function selectCategory(label) {
  filters.category = label
  applyFilters()
}

function resetFilters() {
  filters.q = ''
  filters.category = ''
  filters.unitId = ''
  filters.campus = ''
  filters.status = ''
  filters.date = ''
  sortBy.value = 'popular'
  router.replace({ path: '/instruments' })
}

async function fetchInstruments() {
  loading.value = true
  errorMsg.value = ''
  try {
    const data = await instrumentApi.list({
      q: filters.q,
      category: filters.category,
      unitId: filters.unitId,
      campus: filters.campus,
      status: filters.status,
      date: filters.date
    })
    instruments.value = Array.isArray(data) ? data : []
  } catch (err) {
    errorMsg.value = err.message
    instruments.value = []
  } finally {
    loading.value = false
  }
}

watch(
  () => route.query,
  () => {
    syncFiltersFromRoute()
    fetchInstruments()
  }
)

onMounted(() => {
  syncFiltersFromRoute()
  unitApi
    .list()
    .then((data) => {
      units.value = Array.isArray(data) ? data : []
    })
    .catch(() => {
      units.value = []
    })
  statsApi
    .get()
    .then((data) => {
      hotInstruments.value = Array.isArray(data?.topInstruments) ? data.topInstruments.slice(0, 8) : []
    })
    .catch(() => {
      hotInstruments.value = []
    })
  fetchInstruments()
})
</script>

<style scoped>
.list-page {
  background: #f5f8fb;
  min-height: calc(100vh - 140px);
  padding-bottom: 40px;
}

.list-container {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 16px;
}

.breadcrumb {
  height: 44px;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: #6b7280;
}

.bc-link {
  color: #4b5563;
}

.bc-link:hover {
  color: #1d75e5;
}

.bc-sep {
  color: #9ca3af;
}

.bc-current {
  color: #1f2937;
  font-weight: 500;
}

.panel {
  background: #ffffff;
  border: 1px solid #e5ebf3;
  border-radius: 3px;
}

.cat-panel {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 20px;
  margin-bottom: 12px;
}

.cat-label {
  font-size: 14px;
  font-weight: 600;
  color: #1f2937;
  white-space: nowrap;
}

.cat-list {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
}

.cat-btn {
  border: none;
  background: transparent;
  padding: 4px 2px;
  font-size: 14px;
  color: #4b5563;
  cursor: pointer;
  position: relative;
  white-space: nowrap;
}

.cat-btn:hover {
  color: #1d75e5;
}

.cat-btn.active {
  color: #1d75e5;
  font-weight: 600;
}

.cat-btn.active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: -2px;
  height: 2px;
  background: #1d75e5;
}

.toolbar-panel {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 20px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.toolbar-primary {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 1 1 auto;
  min-width: 0;
}

.search-box {
  position: relative;
  width: 240px;
  flex-shrink: 0;
}

.search-icon {
  position: absolute;
  left: 10px;
  top: 50%;
  transform: translateY(-50%);
  color: #9ca3af;
}

.search-input {
  width: 100%;
  height: 34px;
  padding: 0 10px 0 32px;
  border: 1px solid #d7dfe9;
  border-radius: 3px;
  font-size: 13px;
  color: #1f2937;
  background: #ffffff;
}

.search-input:focus {
  outline: none;
  border-color: #1d75e5;
}

.search-submit-btn {
  height: 34px;
  padding: 0 14px;
  border: 1px solid #1d75e5;
  border-radius: 3px;
  background: #1d75e5;
  color: #ffffff;
  font-size: 13px;
  cursor: pointer;
  white-space: nowrap;
}

.search-submit-btn:hover {
  background: #1562c4;
}

.sort-tabs {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-left: 6px;
}

.sort-tab {
  border: none;
  background: transparent;
  padding: 4px 2px;
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 13px;
  color: #4b5563;
  cursor: pointer;
  white-space: nowrap;
}

.sort-tab:hover,
.sort-tab.active {
  color: #1d75e5;
  font-weight: 600;
}

.mobile-filter-toggle {
  display: none;
  height: 34px;
  padding: 0 10px;
  border: 1px solid #d7dfe9;
  border-radius: 3px;
  background: #ffffff;
  color: #374151;
  font-size: 13px;
  align-items: center;
  gap: 4px;
  cursor: pointer;
  white-space: nowrap;
}

.toolbar-dropdowns {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.filter-select {
  height: 34px;
  padding: 0 8px;
  border: 1px solid #e2e8f0;
  border-radius: 3px;
  background: #ffffff;
  font-size: 13px;
  color: #374151;
  cursor: pointer;
  max-width: 140px;
}

.filter-select:focus {
  outline: none;
  border-color: #1d75e5;
}

.date-filter-wrap {
  display: inline-flex;
  align-items: center;
  height: 34px;
  border: 1px solid #e2e8f0;
  border-radius: 3px;
  background: #ffffff;
  padding-left: 8px;
}

.date-prefix {
  font-size: 12px;
  color: #6b7280;
  margin-right: 4px;
}

.filter-date {
  height: 32px;
  border: none;
  background: transparent;
  font-size: 12px;
  color: #374151;
  padding-right: 4px;
}

.filter-date:focus {
  outline: none;
}

.reset-icon-btn {
  width: 34px;
  height: 34px;
  border: 1px solid #d7dfe9;
  border-radius: 3px;
  background: #ffffff;
  color: #4b5563;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.reset-icon-btn:hover {
  border-color: #1d75e5;
  color: #1d75e5;
}

.content-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 260px;
  gap: 20px;
  align-items: start;
}

.main-col {
  min-width: 0;
}

.active-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 12px;
  font-size: 13px;
  color: #6b7280;
}

.active-summary strong {
  color: #1d75e5;
}

.active-chips {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.chip {
  background: #eef5fe;
  color: #1d75e5;
  border-radius: 3px;
  padding: 2px 8px;
  font-size: 12px;
}

.clear-link {
  border: none;
  background: transparent;
  color: #1d75e5;
  font-size: 12px;
  cursor: pointer;
  padding: 2px 4px;
}

.instrument-rows {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

/* Sidebar */
.hot-panel {
  padding: 16px 18px;
  position: sticky;
  top: 96px;
}

.side-heading {
  margin: 0 0 12px;
  padding-left: 10px;
  border-left: 3px solid #1d75e5;
  font-size: 15px;
  font-weight: 700;
  color: #1d75e5;
  line-height: 1.2;
}

.side-empty {
  margin: 16px 0;
  text-align: center;
  font-size: 13px;
  color: #9ca3af;
}

.hot-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.hot-link {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 0;
  color: #374151;
  font-size: 13px;
}

.hot-link:hover .hot-name {
  color: #1d75e5;
}

.hot-rank {
  flex: 0 0 20px;
  height: 20px;
  border-radius: 3px;
  background: #edf2f7;
  color: #64748b;
  font-size: 12px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.hot-rank.top {
  background: #1d75e5;
  color: #ffffff;
}

.hot-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.hot-count {
  flex-shrink: 0;
  font-size: 12px;
  color: #9ca3af;
}

@media (max-width: 1024px) {
  .content-layout {
    grid-template-columns: 1fr;
  }

  .hot-panel {
    position: static;
  }
}

@media (max-width: 768px) {
  .list-container {
    padding: 0 12px;
  }

  .breadcrumb {
    height: 36px;
    font-size: 12px;
  }

  .cat-panel {
    padding: 10px 12px;
    gap: 8px;
    margin-bottom: 8px;
    overflow-x: auto;
    scrollbar-width: none;
  }

  .cat-panel::-webkit-scrollbar {
    display: none;
  }

  .cat-list {
    flex-wrap: nowrap;
    gap: 12px;
  }

  .cat-btn {
    font-size: 13px;
  }

  .toolbar-panel {
    padding: 10px 12px;
    margin-bottom: 10px;
    gap: 8px;
  }

  .toolbar-primary {
    width: 100%;
    gap: 8px;
  }

  .search-box {
    flex: 1;
    width: auto;
    min-width: 0;
  }

  .sort-tabs {
    display: none;
  }

  .mobile-filter-toggle {
    display: inline-flex;
  }

  .toolbar-dropdowns {
    display: none;
    width: 100%;
    padding-top: 8px;
    border-top: 1px solid #f0f3f7;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }

  .toolbar-dropdowns.open {
    display: grid;
  }

  .filter-select {
    max-width: none;
    width: 100%;
  }

  .date-filter-wrap {
    grid-column: 1 / -1;
    width: 100%;
    justify-content: space-between;
    padding-right: 6px;
  }

  .reset-icon-btn {
    width: 100%;
    grid-column: 1 / -1;
  }

  .instrument-rows {
    gap: 10px;
  }
}
</style>
