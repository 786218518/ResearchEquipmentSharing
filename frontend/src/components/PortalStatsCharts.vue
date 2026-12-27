<template>
  <div class="stats-chart-panel">
    <div class="chart-toolbar">
      <div class="chart-tabs" role="tablist" aria-label="统计维度切换">
        <button
          type="button"
          class="chart-tab"
          :class="{ active: activeTab === 'trend' }"
          role="tab"
          :aria-selected="activeTab === 'trend'"
          @click="activeTab = 'trend'"
        >
          近30日预约趋势
        </button>
        <button
          type="button"
          class="chart-tab"
          :class="{ active: activeTab === 'unitUsage' }"
          role="tab"
          :aria-selected="activeTab === 'unitUsage'"
          @click="activeTab = 'unitUsage'"
        >
          院级单位预约
        </button>
        <button
          type="button"
          class="chart-tab"
          :class="{ active: activeTab === 'categories' }"
          role="tab"
          :aria-selected="activeTab === 'categories'"
          @click="activeTab = 'categories'"
        >
          仪器分类分布
        </button>
      </div>
    </div>

    <div v-if="!hasDataForTab" class="chart-empty">
      <EmptyState
        :title="emptyTitle"
        :description="emptyDesc"
      />
    </div>
    <div v-else ref="chartEl" class="chart-canvas" aria-label="统计图表"></div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart, BarChart } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import EmptyState from './EmptyState.vue'
import { normalizeCategoryLabel } from '@/constants/domain'

echarts.use([LineChart, BarChart, GridComponent, TooltipComponent, CanvasRenderer])

const props = defineProps({
  stats: {
    type: Object,
    default: () => ({})
  }
})

const activeTab = ref('trend')
const chartEl = ref(null)
let chartInstance = null

const trendData = computed(() => (Array.isArray(props.stats?.trend) ? props.stats.trend : []))
const unitData = computed(() => (Array.isArray(props.stats?.unitUsage) ? props.stats.unitUsage : []))
const categoryData = computed(() => (Array.isArray(props.stats?.categories) ? props.stats.categories : []))

const hasDataForTab = computed(() => {
  if (activeTab.value === 'trend') return trendData.value.length > 0
  if (activeTab.value === 'unitUsage') return unitData.value.length > 0
  return categoryData.value.length > 0
})

const emptyTitle = computed(() => {
  if (activeTab.value === 'trend') return '暂无近30日预约趋势数据'
  if (activeTab.value === 'unitUsage') return '暂无院级单位预约统计'
  return '暂无仪器分类统计'
})

const emptyDesc = computed(() => {
  if (activeTab.value === 'trend') return '产生预约记录后将展示近 30 日预约趋势。'
  if (activeTab.value === 'unitUsage') return '产生预约记录后将展示各管理单位累计预约量。'
  return '平台开放已审核仪器后将展示各学科分类分布。'
})

function buildOption() {
  const isNarrow = typeof window !== 'undefined' && window.innerWidth <= 640
  if (activeTab.value === 'trend') {
    const dates = trendData.value.map((d) => String(d.date || '').slice(5))
    const counts = trendData.value.map((d) => Number(d.count || 0))
    return {
      tooltip: { trigger: 'axis' },
      grid: { left: 38, right: 16, top: 24, bottom: isNarrow ? 38 : 32 },
      xAxis: {
        type: 'category',
        data: dates,
        axisLine: { lineStyle: { color: '#d6e0ec' } },
        axisLabel: { color: '#64748b', fontSize: isNarrow ? 11 : 12, hideOverlap: true }
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        splitLine: { lineStyle: { color: '#edf2f7' } },
        axisLabel: { color: '#64748b', fontSize: isNarrow ? 11 : 12 }
      },
      series: [
        {
          name: '预约次数',
          type: 'line',
          smooth: true,
          symbol: 'circle',
          symbolSize: 6,
          data: counts,
          lineStyle: { color: '#1d75e5', width: 2.5 },
          itemStyle: { color: '#1d75e5' },
          areaStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: 'rgba(29, 117, 229, 0.24)' },
              { offset: 1, color: 'rgba(29, 117, 229, 0.02)' }
            ])
          }
        }
      ]
    }
  }

  if (activeTab.value === 'unitUsage') {
    const names = unitData.value.map((d) => d.name)
    const counts = unitData.value.map((d) => Number(d.count || 0))
    return {
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: 42, right: 16, top: 24, bottom: isNarrow ? 64 : 48 },
      xAxis: {
        type: 'category',
        data: names,
        axisLine: { lineStyle: { color: '#d6e0ec' } },
        axisLabel: {
          color: '#334155',
          fontSize: isNarrow ? 11 : 12,
          interval: 0,
          rotate: isNarrow ? 18 : 0,
          width: isNarrow ? 84 : 140,
          overflow: 'truncate'
        }
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        splitLine: { lineStyle: { color: '#edf2f7' } },
        axisLabel: { color: '#64748b', fontSize: isNarrow ? 11 : 12 }
      },
      series: [
        {
          name: '累计预约量',
          type: 'bar',
          barMaxWidth: 38,
          data: counts,
          itemStyle: { color: '#1d75e5', borderRadius: [3, 3, 0, 0] }
        }
      ]
    }
  }

  const names = categoryData.value.map((d) => normalizeCategoryLabel(d.name))
  const counts = categoryData.value.map((d) => Number(d.count || 0))
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 38, right: 16, top: 24, bottom: isNarrow ? 52 : 36 },
    xAxis: {
      type: 'category',
      data: names,
      axisLine: { lineStyle: { color: '#d6e0ec' } },
      axisLabel: {
        color: '#334155',
        fontSize: isNarrow ? 11 : 12,
        interval: 0,
        rotate: isNarrow ? 22 : 0
      }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: '#edf2f7' } },
      axisLabel: { color: '#64748b', fontSize: isNarrow ? 11 : 12 }
    },
    series: [
      {
        name: '仪器数量',
        type: 'bar',
        barMaxWidth: 40,
        data: counts,
        itemStyle: { color: '#2b82ef', borderRadius: [3, 3, 0, 0] }
      }
    ]
  }
}

async function renderChart() {
  if (!hasDataForTab.value) {
    if (chartInstance) {
      chartInstance.dispose()
      chartInstance = null
    }
    return
  }
  await nextTick()
  if (!chartEl.value) return
  if (!chartInstance) {
    chartInstance = echarts.init(chartEl.value)
  }
  chartInstance.setOption(buildOption(), true)
  chartInstance.resize()
}

function handleResize() {
  if (chartInstance && hasDataForTab.value) {
    chartInstance.setOption(buildOption(), true)
    chartInstance.resize()
  }
}

watch(
  () => [activeTab.value, props.stats],
  () => {
    renderChart()
  },
  { deep: true }
)

onMounted(() => {
  window.addEventListener('resize', handleResize)
  renderChart()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  if (chartInstance) {
    chartInstance.dispose()
    chartInstance = null
  }
})
</script>

<style scoped>
.stats-chart-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.chart-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--border);
  overflow-x: auto;
  overflow-y: hidden;
}

.chart-tabs {
  display: flex;
  align-items: center;
  gap: 8px;
}

.chart-tab {
  position: relative;
  border: none;
  background: transparent;
  padding: 10px 14px;
  font-size: 14px;
  font-weight: 500;
  color: var(--text-muted);
  cursor: pointer;
  white-space: nowrap;
}

.chart-tab.active {
  color: var(--brand-blue);
  font-weight: 600;
}

.chart-tab.active::after {
  content: '';
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: 0;
  height: 2px;
  background: var(--brand-blue);
}

.chart-canvas {
  width: 100%;
  height: 290px;
}

.chart-empty {
  min-height: 220px;
  display: flex;
  align-items: center;
  justify-content: center;
}

@media (max-width: 640px) {
  .chart-canvas {
    height: 240px;
  }
}
</style>
