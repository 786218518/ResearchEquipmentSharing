<template>
  <div class="week-calendar">
    <div class="cal-toolbar">
      <div class="cal-nav">
        <button
          type="button"
          class="cal-nav-btn"
          :disabled="!canPrevWeek"
          @click="shiftWeek(-7)"
        >
          <ChevronLeft :size="15" />
          <span>上一周</span>
        </button>
        <button type="button" class="cal-nav-btn today-btn" @click="goToday">今天</button>
        <button
          type="button"
          class="cal-nav-btn"
          :disabled="!canNextWeek"
          @click="shiftWeek(7)"
        >
          <span>下一周</span>
          <ChevronRight :size="15" />
        </button>
      </div>

      <label class="cal-date-picker">
        <span class="picker-label">跳转日期</span>
        <input
          id="booking-date"
          :value="selectedDate"
          type="date"
          class="picker-input tabular"
          :min="today"
          :max="maxDate"
          @input="onDateInput"
          @change="onDateInput"
        />
      </label>
    </div>

    <div class="week-strip" role="tablist" aria-label="选择预约日期">
      <button
        v-for="day in weekDays"
        :key="day.date"
        type="button"
        role="tab"
        :aria-selected="day.date === selectedDate"
        class="day-cell"
        :class="{
          active: day.date === selectedDate,
          disabled: day.disabled,
          'is-today': day.isToday
        }"
        :disabled="day.disabled"
        @click="selectDay(day.date)"
      >
        <span class="day-week">{{ day.weekday }}</span>
        <span class="day-num tabular">{{ day.shortDate }}</span>
        <span class="day-tag">
          {{ day.isToday ? '今天' : day.disabled ? '不可约' : '可查看' }}
        </span>
      </button>
    </div>

    <div class="slot-header">
      <span class="slot-date-title tabular">
        {{ selectedDate }} 时段安排（每次 1 小时，含今日共 30 天内可约）
      </span>
      <span class="slot-legend">
        <span class="lg-item"><i class="lg-dot lg-ok"></i>可预约</span>
        <span class="lg-item"><i class="lg-dot lg-sel"></i>已选</span>
        <span class="lg-item"><i class="lg-dot lg-off"></i>已过 / 占用 / 不可约</span>
      </span>
    </div>

    <LoadingState v-if="loading" text="正在加载当日可约时段..." />
    <div v-else-if="errorMsg" class="alert alert-error">
      <AlertCircle :size="16" />
      <span>{{ errorMsg }}</span>
    </div>
    <div v-else-if="slots.length === 0" class="empty-slots">当日暂无开放时段</div>
    <div v-else class="slot-grid">
      <button
        v-for="slot in slots"
        :key="slot.start"
        type="button"
        class="slot-btn tabular"
        :class="{
          selected: selectedStart === slot.start && slot.available && availableStatus,
          unavailable: !slot.available || !availableStatus
        }"
        :disabled="!slot.available || !availableStatus"
        @click="$emit('select-start', slot.start)"
      >
        <span class="slot-time">{{ slot.start }}–{{ slot.end }}</span>
        <span class="slot-state">{{ slotStateLabel(slot) }}</span>
      </button>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { ChevronLeft, ChevronRight, AlertCircle } from 'lucide-vue-next'
import { addDays } from '@/utils/format'
import LoadingState from './LoadingState.vue'

const WEEKDAYS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

const props = defineProps({
  selectedDate: { type: String, required: true },
  today: { type: String, required: true },
  maxDate: { type: String, required: true },
  slots: { type: Array, default: () => [] },
  selectedStart: { type: String, default: '' },
  loading: { type: Boolean, default: false },
  errorMsg: { type: String, default: '' },
  instrumentStatus: { type: String, default: 'AVAILABLE' }
})

const emit = defineEmits(['update:selectedDate', 'select-start'])

const availableStatus = computed(() => props.instrumentStatus === 'AVAILABLE')
const weekStart = ref(props.today)

function getWeekdayLabel(dateStr) {
  const [y, m, d] = dateStr.split('-').map(Number)
  const dt = new Date(Date.UTC(y, m - 1, d))
  return WEEKDAYS[dt.getUTCDay()]
}

function getDiffDays(fromStr, toStr) {
  const [y1, m1, d1] = fromStr.split('-').map(Number)
  const [y2, m2, d2] = toStr.split('-').map(Number)
  return Math.round((Date.UTC(y2, m2 - 1, d2) - Date.UTC(y1, m1 - 1, d1)) / 86400000)
}

function alignWeekToDate(dateStr) {
  const diff = getDiffDays(props.today, dateStr)
  if (diff < 0) {
    weekStart.value = props.today
    return
  }
  const pageIdx = Math.floor(diff / 7)
  weekStart.value = addDays(props.today, pageIdx * 7)
}

const weekDays = computed(() =>
  Array.from({ length: 7 }, (_, i) => {
    const date = addDays(weekStart.value, i)
    return {
      date,
      shortDate: date.slice(5),
      weekday: getWeekdayLabel(date),
      isToday: date === props.today,
      disabled: date < props.today || date > props.maxDate
    }
  })
)

const canPrevWeek = computed(() => weekStart.value > props.today)
const canNextWeek = computed(() => addDays(weekStart.value, 7) <= props.maxDate)

function shiftWeek(days) {
  const candidate = addDays(weekStart.value, days)
  let nextStart = candidate
  if (nextStart < props.today) {
    nextStart = props.today
  } else if (nextStart > props.maxDate) {
    return
  }
  weekStart.value = nextStart
  // Sync selectedDate into the visible target week so calendar, route, slots and submission stay aligned.
  let nextSelected = nextStart
  if (nextSelected < props.today) nextSelected = props.today
  if (nextSelected > props.maxDate) nextSelected = props.maxDate
  if (nextSelected !== props.selectedDate) {
    emit('update:selectedDate', nextSelected)
  }
}

function goToday() {
  weekStart.value = props.today
  emit('update:selectedDate', props.today)
}

function selectDay(dateStr) {
  if (dateStr < props.today || dateStr > props.maxDate) return
  emit('update:selectedDate', dateStr)
}

function onDateInput(ev) {
  const val = String(ev.target.value || '').trim()
  if (/^\d{4}-\d{2}-\d{2}$/.test(val)) {
    emit('update:selectedDate', val)
  }
}

function slotStateLabel(slot) {
  if (!availableStatus.value) return '维护中'
  if (!slot.available) {
    const now = new Date()
    const parts = new Intl.DateTimeFormat('en-CA', {
      timeZone: 'Asia/Shanghai',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false
    }).formatToParts(now)
    const map = Object.fromEntries(parts.map((p) => [p.type, p.value]))
    const currentHm = `${map.hour}:${map.minute}`
    if (props.selectedDate === props.today && slot.start <= currentHm) {
      return '已过'
    }
    return '占用'
  }
  return props.selectedStart === slot.start ? '已选' : '可约'
}

watch(
  () => props.selectedDate,
  (val) => {
    if (val) alignWeekToDate(val)
  },
  { immediate: true }
)
</script>

<style scoped>
.week-calendar {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.cal-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.cal-nav {
  display: flex;
  align-items: center;
  gap: 8px;
}

.cal-nav-btn {
  height: 32px;
  padding: 0 10px;
  border: 1px solid #d7dfe9;
  border-radius: 3px;
  background: #ffffff;
  color: #374151;
  font-size: 13px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
}

.cal-nav-btn:hover:not(:disabled) {
  border-color: #1d75e5;
  color: #1d75e5;
}

.cal-nav-btn:disabled {
  color: #cbd5e1;
  cursor: not-allowed;
}

.today-btn {
  color: #1d75e5;
  border-color: #b7d3f7;
  background: #f4f9ff;
}

.cal-date-picker {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: #4b5563;
}

.picker-input {
  height: 32px;
  padding: 0 8px;
  border: 1px solid #d7dfe9;
  border-radius: 3px;
  font-size: 13px;
  color: #1f2937;
  background: #ffffff;
}

.picker-input:focus {
  outline: none;
  border-color: #1d75e5;
}

.week-strip {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 8px;
}

.day-cell {
  border: 1px solid #e2e8f0;
  border-radius: 4px;
  background: #ffffff;
  padding: 10px 6px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
  cursor: pointer;
  transition: all 0.14s ease;
}

.day-cell:hover:not(:disabled) {
  border-color: #1d75e5;
  background: #f4f9ff;
}

.day-cell.active {
  background: #1d75e5;
  border-color: #1d75e5;
  color: #ffffff;
}

.day-cell.is-today:not(.active) {
  border-color: #7ab3f6;
}

.day-cell.disabled,
.day-cell:disabled {
  background: #f8fafc;
  color: #cbd5e1;
  cursor: not-allowed;
}

.day-week {
  font-size: 12px;
  opacity: 0.9;
}

.day-num {
  font-size: 15px;
  font-weight: 700;
}

.day-tag {
  font-size: 11px;
  opacity: 0.85;
}

.slot-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding-top: 4px;
}

.slot-date-title {
  font-size: 13px;
  font-weight: 600;
  color: #1f2937;
}

.slot-legend {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  font-size: 12px;
  color: #6b7280;
}

.lg-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.lg-dot {
  width: 9px;
  height: 9px;
  border-radius: 2px;
  display: inline-block;
}

.lg-ok {
  background: #ffffff;
  border: 1px solid #1d75e5;
}

.lg-sel {
  background: #1d75e5;
}

.lg-off {
  background: #e5e7eb;
}

.slot-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.slot-btn {
  border: 1px solid #bfd7f6;
  border-radius: 4px;
  background: #f8fbff;
  color: #1d4ed8;
  padding: 10px 8px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  cursor: pointer;
  transition: all 0.14s ease;
}

.slot-btn:hover:not(:disabled) {
  background: #e8f2fe;
  border-color: #1d75e5;
}

.slot-btn.selected {
  background: #1d75e5;
  border-color: #1d75e5;
  color: #ffffff;
}

.slot-btn.unavailable,
.slot-btn:disabled {
  background: #f3f4f6;
  border-color: #e5e7eb;
  color: #9ca3af;
  cursor: not-allowed;
}

.slot-time {
  font-size: 13px;
  font-weight: 600;
}

.slot-state {
  font-size: 11px;
  opacity: 0.9;
}

.empty-slots {
  padding: 24px;
  text-align: center;
  font-size: 13px;
  color: #6b7280;
  background: #f8fafc;
  border-radius: 4px;
}

@media (max-width: 768px) {
  .week-strip {
    overflow-x: auto;
    grid-template-columns: repeat(7, minmax(66px, 1fr));
    padding-bottom: 4px;
  }

  .slot-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
