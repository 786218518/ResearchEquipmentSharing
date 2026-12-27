<template>
  <div>
    <section class="page-header">
      <div class="container page-header-inner">
        <div>
          <h1 class="page-title">平台概况</h1>
          <p class="page-subtitle">河北工业大学课程设计演示 · 大型科研仪器共享平台运行范围、管理单位与开放分类</p>
        </div>
        <RouterLink to="/instruments" class="btn btn-primary">进入预约服务</RouterLink>
      </div>
    </section>

    <section class="container overview-body">
      <div class="kpi-grid">
        <div class="kpi-card">
          <div>
            <div class="kpi-label">开放共享仪器</div>
            <div class="kpi-value">{{ statsLoaded ? stats.instrumentCount : '—' }}</div>
          </div>
          <div class="kpi-icon"><Microscope :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">入驻管理单位</div>
            <div class="kpi-value">{{ statsLoaded ? stats.unitCount : '—' }}</div>
          </div>
          <div class="kpi-icon"><Building2 :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">累计预约次数</div>
            <div class="kpi-value">{{ statsLoaded ? stats.bookingCount : '—' }}</div>
          </div>
          <div class="kpi-icon"><CalendarCheck2 :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">已完成服务</div>
            <div class="kpi-value">{{ statsLoaded ? stats.completedCount : '—' }}</div>
          </div>
          <div class="kpi-icon"><CheckCircle2 :size="20" /></div>
        </div>
      </div>

      <div class="overview-split">
        <section class="card card-pad">
          <h2 class="block-title">平台简介</h2>
          <p class="block-text">
            本系统为《软件工程/课程设计》项目 <strong>ResearchEquipmentSharing</strong> 构建，聚焦高校大型科研仪器的统一展示、透明机时查询、在线时段预约、单位审批与服务评价全流程协作。
          </p>
          <p class="block-text">
            站点仅作课程演示与教学验证使用，不代表学校正式运行系统；所有示范设备、楼室位置与统计示例均由本项目自研前后端提供。
          </p>
          <h3 class="sub-heading">覆盖校区</h3>
          <div class="campus-row">
            <span v-for="c in CAMPUSES" :key="c" class="campus-pill">{{ c }}</span>
          </div>
        </section>

        <section class="card card-pad">
          <h2 class="block-title">管理单位</h2>
          <LoadingState v-if="unitsLoading" text="正在加载单位列表..." />
          <div v-else-if="unitsError" class="alert alert-error">
            <AlertCircle :size="16" />
            <span>{{ unitsError }}</span>
          </div>
          <EmptyState v-else-if="units.length === 0" title="暂无管理单位" />
          <ul v-else class="unit-list">
            <li v-for="u in units" :key="u.id" class="unit-item">
              <Building2 :size="16" class="unit-icon" />
              <span class="unit-name">{{ u.name }}</span>
              <RouterLink
                :to="{ path: '/instruments', query: { unitId: String(u.id) } }"
                class="unit-link"
              >
                查看仪器
              </RouterLink>
            </li>
          </ul>
        </section>
      </div>

      <section class="card card-pad">
        <h2 class="block-title">学科开放分类</h2>
        <div class="cat-overview-grid">
          <RouterLink
            v-for="cat in CATEGORIES"
            :key="cat.key"
            :to="{ path: '/instruments', query: { category: cat.label } }"
            class="cat-overview-item"
          >
            <strong>{{ cat.label }}</strong>
            <span>{{ cat.desc }}</span>
          </RouterLink>
        </div>
      </section>
    </section>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Microscope, Building2, CalendarCheck2, CheckCircle2, AlertCircle } from 'lucide-vue-next'
import { statsApi, unitApi } from '@/api/services'
import { CATEGORIES, CAMPUSES } from '@/constants/domain'
import LoadingState from '@/components/LoadingState.vue'
import EmptyState from '@/components/EmptyState.vue'

const stats = ref({
  instrumentCount: 0,
  unitCount: 0,
  bookingCount: 0,
  completedCount: 0
})
const statsLoaded = ref(false)

const units = ref([])
const unitsLoading = ref(true)
const unitsError = ref('')

onMounted(() => {
  statsApi
    .get()
    .then((data) => {
      if (data) {
        stats.value = data
        statsLoaded.value = true
      }
    })
    .catch(() => {})

  unitApi
    .list()
    .then((data) => {
      units.value = Array.isArray(data) ? data : []
    })
    .catch((err) => {
      unitsError.value = err.message || '加载单位失败'
    })
    .finally(() => {
      unitsLoading.value = false
    })
})
</script>

<style scoped>
.overview-body {
  padding-top: 24px;
  padding-bottom: 48px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.overview-split {
  display: grid;
  grid-template-columns: 1.25fr 1fr;
  gap: 20px;
}

.block-title {
  margin: 0 0 12px;
  font-size: 17px;
  font-weight: 700;
  color: var(--text-main);
}

.block-text {
  margin: 0 0 12px;
  font-size: 14px;
  line-height: 1.75;
  color: var(--text-body);
}

.sub-heading {
  margin: 14px 0 8px;
  font-size: 14px;
  font-weight: 700;
  color: var(--text-main);
}

.campus-row {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.campus-pill {
  padding: 4px 12px;
  border-radius: 3px;
  background: var(--brand-sky);
  color: var(--brand-blue);
  font-size: 13px;
  font-weight: 600;
}

.unit-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.unit-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: 1px solid var(--border);
  border-radius: 4px;
  background: #fbfdff;
}

.unit-icon {
  color: var(--brand-blue);
  flex-shrink: 0;
}

.unit-name {
  flex: 1;
  font-weight: 600;
  color: var(--text-main);
}

.unit-link {
  font-size: 13px;
  color: var(--brand-blue);
}

.unit-link:hover {
  text-decoration: underline;
}

.cat-overview-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.cat-overview-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 14px;
  border: 1px solid var(--border);
  border-radius: 4px;
  background: #fbfdff;
}

.cat-overview-item:hover {
  border-color: var(--brand-blue);
  background: var(--brand-sky);
}

.cat-overview-item strong {
  color: var(--text-main);
  font-size: 14px;
}

.cat-overview-item span {
  font-size: 12px;
  color: var(--text-muted);
}

@media (max-width: 860px) {
  .overview-split,
  .cat-overview-grid {
    grid-template-columns: 1fr;
  }
}
</style>
