<template>
  <div class="portal-home">
    <!-- Full-width Campus & Lab Carousel -->
    <PortalHeroCarousel />

    <!-- White Notification Strip (~100px) -->
    <section class="notice-bar">
      <div class="container notice-bar-inner">
        <RouterLink to="/news" class="notice-badge" aria-label="通知公告">
          <span>通知</span>
          <span>公告</span>
        </RouterLink>

        <div class="notice-content">
          <div v-if="newsLoading" class="notice-hint">正在加载最新公告...</div>
          <div v-else-if="newsError" class="notice-hint err">{{ newsError }}</div>
          <div v-else-if="recentNews.length === 0" class="notice-hint">暂无通知公告</div>
          <ul v-else class="notice-list">
            <li v-for="item in recentNews" :key="item.id" class="notice-item">
              <RouterLink :to="{ path: '/news', query: { id: item.id } }" class="notice-link">
                <span class="notice-dot" aria-hidden="true"></span>
                <span class="notice-title">{{ item.title }}</span>
                <span class="notice-date tabular">{{ formatDateOnly(item.createdAt) }}</span>
              </RouterLink>
            </li>
          </ul>
        </div>

        <RouterLink to="/news" class="notice-more">
          <span>更多</span>
          <ChevronRight :size="15" />
        </RouterLink>
      </div>
    </section>

    <div class="container home-sections">
      <!-- 1. Instrument Booking Ranking -->
      <section class="portal-section">
        <div class="portal-section-title-wrap">
          <h2 class="portal-section-title">仪器预约排行榜</h2>
          <p class="portal-section-sub">依据平台有效预约记录实时排序，点击可直达仪器详情与时段预约</p>
        </div>

        <div class="panel-box">
          <LoadingState v-if="statsLoading" text="正在加载排行榜..." />
          <div v-else-if="statsError" class="alert alert-error">
            <AlertCircle :size="17" />
            <span>{{ statsError }}</span>
          </div>
          <EmptyState
            v-else-if="rankingList.length === 0"
            title="暂无预约排行数据"
            description="产生预约记录后将自动展示热门共享设备排行。"
          />
          <div v-else class="ranking-grid">
            <RouterLink
              v-for="(item, idx) in rankingList"
              :key="item.id"
              :to="`/instruments/${item.id}`"
              class="ranking-item"
            >
              <span class="rank-num tabular" :class="`rank-${idx + 1}`">{{ idx + 1 }}</span>
              <div class="rank-body">
                <div class="rank-name">{{ item.name }}</div>
                <div class="rank-bar-track">
                  <div class="rank-bar-fill" :style="{ width: rankPct(item.count) }"></div>
                </div>
              </div>
              <div class="rank-count tabular">
                <strong>{{ item.count }}</strong>
                <span>次预约</span>
              </div>
            </RouterLink>
          </div>
        </div>
      </section>

      <!-- 2. Equipment Status + KPI Strip -->
      <section class="portal-section">
        <div class="portal-section-title-wrap">
          <h2 class="portal-section-title">设备状态与运行概览</h2>
          <p class="portal-section-sub">展示平台已审核开放设备的实时汇总与可用状态分布</p>
        </div>

        <div class="status-split">
          <div class="panel-box status-kpi-grid">
            <div class="kpi-cell">
              <div class="kpi-cell-icon"><Microscope :size="20" /></div>
              <div>
                <div class="kpi-cell-val tabular">{{ statsLoaded ? stats.instrumentCount : '—' }}</div>
                <div class="kpi-cell-lbl">开放仪器（台套）</div>
              </div>
            </div>
            <div class="kpi-cell">
              <div class="kpi-cell-icon"><Building2 :size="20" /></div>
              <div>
                <div class="kpi-cell-val tabular">{{ statsLoaded ? stats.unitCount : '—' }}</div>
                <div class="kpi-cell-lbl">管理单位（个）</div>
              </div>
            </div>
            <div class="kpi-cell">
              <div class="kpi-cell-icon"><CalendarCheck2 :size="20" /></div>
              <div>
                <div class="kpi-cell-val tabular">{{ statsLoaded ? stats.bookingCount : '—' }}</div>
                <div class="kpi-cell-lbl">累计预约（次）</div>
              </div>
            </div>
            <div class="kpi-cell">
              <div class="kpi-cell-icon"><CheckCircle2 :size="20" /></div>
              <div>
                <div class="kpi-cell-val tabular">{{ statsLoaded ? stats.completedCount : '—' }}</div>
                <div class="kpi-cell-lbl">完成服务（次）</div>
              </div>
            </div>
          </div>

          <div class="panel-box status-card">
            <div class="panel-sub-head">
              <h3>运行状态分布</h3>
              <RouterLink to="/instruments" class="mini-link">筛选设备</RouterLink>
            </div>
            <EmptyState
              v-if="statusCounts.length === 0"
              title="暂无设备状态明细"
              description="暂无设备运行状态统计数据。"
            />
            <div v-else class="status-bars">
              <div v-for="st in statusCounts" :key="st.name" class="status-row">
                <div class="status-row-head">
                  <span class="status-label-wrap">
                    <span
                      class="status-dot"
                      :class="st.name === 'AVAILABLE' ? 'ok' : 'warn'"
                    ></span>
                    <span>{{ st.name === 'AVAILABLE' ? '可预约' : st.name === 'MAINTENANCE' ? '维护中' : st.name }}</span>
                  </span>
                  <strong class="tabular">{{ st.count }} 台</strong>
                </div>
                <div class="bar-track">
                  <div
                    class="status-fill"
                    :class="st.name === 'AVAILABLE' ? 'ok' : 'warn'"
                    :style="{ width: statusPct(st.count) }"
                  ></div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      <!-- 3. ECharts Data Statistics -->
      <section class="portal-section">
        <div class="portal-section-title-wrap">
          <h2 class="portal-section-title">仪器预约数据统计</h2>
          <p class="portal-section-sub">支持按近 30 日预约趋势、院级单位预约与仪器分类分布切换查看</p>
        </div>

        <div class="panel-box">
          <PortalStatsCharts :stats="stats" />
        </div>
      </section>

      <!-- 4. Booking Workflow -->
      <section class="portal-section">
        <div class="portal-section-title-wrap">
          <h2 class="portal-section-title">预约流程</h2>
          <p class="portal-section-sub">四步完成大型仪器在线预约、审批确认与服务反馈</p>
        </div>

        <div class="flow-grid">
          <div v-for="item in USAGE_GUIDE_STEPS" :key="item.step" class="panel-box flow-card">
            <div class="flow-step tabular">{{ item.step }}</div>
            <h3 class="flow-title">{{ item.title }}</h3>
            <p class="flow-desc">{{ item.desc }}</p>
          </div>
        </div>
      </section>

      <!-- 5. Booking Entry / Categories -->
      <section class="portal-section">
        <div class="portal-section-title-wrap">
          <h2 class="portal-section-title">预约入口</h2>
          <p class="portal-section-sub">按学科分类快速进入预约服务大厅，或直达个人工作台</p>
        </div>

        <div class="entry-grid">
          <RouterLink
            v-for="cat in CATEGORIES"
            :key="cat.key"
            :to="{ path: '/instruments', query: { category: cat.label } }"
            class="panel-box entry-card"
          >
            <div class="entry-icon">
              <component :is="categoryIconMap[cat.key]" :size="20" />
            </div>
            <div class="entry-body">
              <div class="entry-head">
                <span class="entry-name">{{ cat.label }}</span>
                <span v-if="getCategoryCount(cat.label) !== null" class="entry-count tabular">
                  {{ getCategoryCount(cat.label) }} 台
                </span>
              </div>
              <p class="entry-desc">{{ cat.desc }}</p>
            </div>
          </RouterLink>
        </div>

        <div class="entry-cta-bar panel-box">
          <div>
            <strong>准备开始实验预约？</strong>
            <span class="cta-sub">进入预约服务大厅按日期筛选可用机时，或前往文档下载获取使用说明。</span>
          </div>
          <div class="cta-actions">
            <RouterLink to="/instruments" class="btn btn-primary">进入预约大厅</RouterLink>
            <RouterLink to="/downloads" class="btn btn-secondary">下载使用说明</RouterLink>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  ChevronRight,
  AlertCircle,
  Microscope,
  Waves,
  FlaskConical,
  Layers,
  Dna,
  Wrench,
  Building2,
  CalendarCheck2,
  CheckCircle2
} from 'lucide-vue-next'
import PortalHeroCarousel from '@/components/PortalHeroCarousel.vue'
import PortalStatsCharts from '@/components/PortalStatsCharts.vue'
import LoadingState from '@/components/LoadingState.vue'
import EmptyState from '@/components/EmptyState.vue'
import { CATEGORIES, USAGE_GUIDE_STEPS, normalizeCategoryLabel } from '@/constants/domain'
import { statsApi, newsApi } from '@/api/services'
import { formatDateOnly } from '@/utils/format'

const categoryIconMap = {
  microscope: Microscope,
  spectroscopy: Waves,
  chromatography: FlaskConical,
  materials: Layers,
  biology: Dna,
  other: Wrench
}

const stats = ref({
  instrumentCount: 0,
  unitCount: 0,
  bookingCount: 0,
  completedCount: 0,
  categories: [],
  topInstruments: [],
  trend: [],
  unitUsage: [],
  statusCounts: []
})
const statsLoading = ref(true)
const statsLoaded = ref(false)
const statsError = ref('')

const news = ref([])
const newsLoading = ref(true)
const newsError = ref('')

const recentNews = computed(() => news.value.slice(0, 4))
const rankingList = computed(() => (Array.isArray(stats.value.topInstruments) ? stats.value.topInstruments.slice(0, 8) : []))
const statusCounts = computed(() => (Array.isArray(stats.value.statusCounts) ? stats.value.statusCounts : []))

const maxRankCount = computed(() => Math.max(1, ...rankingList.value.map((i) => Number(i.count || 0))))
const totalStatusCount = computed(() => Math.max(1, statusCounts.value.reduce((acc, s) => acc + Number(s.count || 0), 0)))

function rankPct(val) {
  return `${Math.max(8, Math.round((Number(val || 0) / maxRankCount.value) * 100))}%`
}

function statusPct(val) {
  return `${Math.max(4, Math.round((Number(val || 0) / totalStatusCount.value) * 100))}%`
}

function getCategoryCount(label) {
  if (!statsLoaded.value || !Array.isArray(stats.value.categories)) return null
  const hit = stats.value.categories.find((c) => normalizeCategoryLabel(c.name) === label)
  return hit ? hit.count : null
}

onMounted(() => {
  statsApi
    .get()
    .then((data) => {
      if (data) {
        stats.value = data
        statsLoaded.value = true
      }
    })
    .catch((err) => {
      statsError.value = err.message || '加载统计数据失败'
    })
    .finally(() => {
      statsLoading.value = false
    })

  newsApi
    .list()
    .then((data) => {
      news.value = Array.isArray(data) ? data : []
    })
    .catch((err) => {
      newsError.value = err.message || '加载公告失败'
    })
    .finally(() => {
      newsLoading.value = false
    })
})
</script>

<style scoped>
.portal-home {
  background: var(--surface-subtle);
}

/* White notification strip (~100px) */
.notice-bar {
  background: #ffffff;
  border-bottom: 1px solid var(--border);
}

.notice-bar-inner {
  min-height: 96px;
  padding-top: 16px;
  padding-bottom: 16px;
  display: flex;
  align-items: center;
  gap: 20px;
}

.notice-badge {
  width: 58px;
  height: 58px;
  border-radius: 5px;
  background: var(--brand-blue);
  color: #ffffff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  font-weight: 700;
  line-height: 1.25;
  flex-shrink: 0;
  letter-spacing: 0.06em;
}

.notice-content {
  flex: 1;
  min-width: 0;
}

.notice-hint {
  font-size: 13px;
  color: var(--text-muted);
}

.notice-hint.err {
  color: var(--danger);
}

.notice-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 28px;
}

.notice-item {
  min-width: 0;
  overflow: hidden;
}

.notice-link {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  color: var(--text-main);
  min-width: 0;
  overflow: hidden;
}

.notice-link:hover {
  color: var(--brand-blue);
}

.notice-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--brand-blue);
  flex-shrink: 0;
}

.notice-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notice-date {
  font-size: 12px;
  color: var(--text-muted);
  flex-shrink: 0;
}

.notice-more {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 13px;
  color: var(--brand-blue);
  font-weight: 500;
  white-space: nowrap;
  flex-shrink: 0;
}

.notice-more:hover {
  text-decoration: underline;
}

/* Home Sections */
.home-sections {
  padding-top: 28px;
  padding-bottom: 16px;
  display: flex;
  flex-direction: column;
  gap: 32px;
}

.portal-section-title-wrap {
  text-align: center;
  margin-bottom: 16px;
}

.portal-section-title {
  margin: 0;
  font-size: 21px;
  font-weight: 700;
  color: var(--brand-blue);
  letter-spacing: 0.02em;
}

.portal-section-sub {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--text-muted);
}

.panel-box {
  background: #ffffff;
  border: 1px solid var(--border);
  border-radius: 4px;
  padding: 20px 22px;
  box-shadow: var(--shadow-sm);
}

/* Ranking */
.ranking-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 24px;
}

.ranking-item {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  padding: 10px 12px;
  border: 1px solid var(--surface-muted);
  border-radius: 4px;
  background: #fbfdff;
  transition: border-color 0.15s ease, background-color 0.15s ease;
}

.ranking-item:hover {
  border-color: var(--brand-border-blue);
  background: var(--brand-sky);
}

.rank-num {
  width: 26px;
  height: 26px;
  border-radius: 4px;
  background: var(--surface-muted);
  color: var(--text-body);
  font-size: 13px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.rank-num.rank-1 {
  background: #1d75e5;
  color: #ffffff;
}

.rank-num.rank-2 {
  background: #4d94ee;
  color: #ffffff;
}

.rank-num.rank-3 {
  background: #84b7f5;
  color: #ffffff;
}

.rank-body {
  flex: 1;
  min-width: 0;
}

.rank-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-main);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-bottom: 5px;
}

.rank-bar-track {
  height: 5px;
  background: #eaf0f7;
  border-radius: 3px;
  overflow: hidden;
}

.rank-bar-fill {
  height: 100%;
  background: var(--brand-blue);
}

.rank-count {
  text-align: right;
  flex-shrink: 0;
  line-height: 1.2;
}

.rank-count strong {
  display: block;
  font-size: 16px;
  color: var(--brand-blue);
}

.rank-count span {
  font-size: 11px;
  color: var(--text-muted);
}

/* Status Split */
.status-split {
  display: grid;
  grid-template-columns: 1.55fr 1fr;
  gap: 20px;
}

.status-kpi-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  align-content: center;
}

.kpi-cell {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid var(--surface-muted);
  border-radius: 4px;
  background: #fafcff;
}

.kpi-cell-icon {
  width: 40px;
  height: 40px;
  border-radius: 4px;
  background: var(--brand-sky);
  color: var(--brand-blue);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.kpi-cell-val {
  font-size: 24px;
  font-weight: 700;
  color: var(--text-main);
  line-height: 1.15;
}

.kpi-cell-lbl {
  font-size: 12px;
  color: var(--text-muted);
  margin-top: 2px;
}

.panel-sub-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.panel-sub-head h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--text-main);
}

.mini-link {
  font-size: 13px;
  color: var(--brand-blue);
}

.mini-link:hover {
  text-decoration: underline;
}

.status-bars {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.status-row-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 6px;
  font-size: 13px;
}

.status-label-wrap {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: var(--text-body);
}

.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}

.status-dot.ok {
  background: #0f766e;
}

.status-dot.warn {
  background: #d97706;
}

.status-fill {
  height: 100%;
  border-radius: 999px;
}

.status-fill.ok {
  background: #0f766e;
}

.status-fill.warn {
  background: #d97706;
}

/* Flow */
.flow-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.flow-card {
  border-top: 3px solid var(--brand-blue);
}

.flow-step {
  font-size: 20px;
  font-weight: 800;
  color: var(--brand-blue);
  line-height: 1;
}

.flow-title {
  margin: 8px 0 6px;
  font-size: 15px;
  font-weight: 700;
  color: var(--text-main);
}

.flow-desc {
  margin: 0;
  font-size: 13px;
  color: var(--text-muted);
  line-height: 1.6;
}

/* Entry / Categories */
.entry-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.entry-card {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 16px 18px;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.entry-card:hover {
  border-color: var(--brand-blue);
  box-shadow: var(--shadow-md);
}

.entry-icon {
  width: 38px;
  height: 38px;
  border-radius: 4px;
  background: var(--brand-sky);
  color: var(--brand-blue);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.entry-body {
  flex: 1;
  min-width: 0;
}

.entry-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.entry-name {
  font-size: 15px;
  font-weight: 700;
  color: var(--text-main);
}

.entry-count {
  font-size: 12px;
  color: var(--brand-blue);
  background: var(--brand-sky);
  padding: 1px 7px;
  border-radius: 3px;
}

.entry-desc {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--text-muted);
  line-height: 1.5;
}

.entry-cta-bar {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.cta-sub {
  margin-left: 10px;
  font-size: 13px;
  color: var(--text-muted);
}

.cta-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

@media (max-width: 960px) {
  .notice-list {
    grid-template-columns: 1fr;
  }
  .ranking-grid,
  .status-split,
  .entry-grid {
    grid-template-columns: 1fr;
  }
  .flow-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .notice-bar-inner {
    align-items: flex-start;
    gap: 12px;
  }
  .notice-badge {
    width: 48px;
    height: 48px;
    font-size: 13px;
  }
  .notice-more {
    display: none;
  }
  .status-kpi-grid,
  .flow-grid {
    grid-template-columns: 1fr;
  }
  .cta-sub {
    display: block;
    margin-left: 0;
    margin-top: 4px;
  }
  .panel-box {
    padding: 16px;
  }
}
</style>
