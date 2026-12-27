<template>
  <article class="instrument-card">
    <div class="row-main">
      <RouterLink :to="detailRoute" class="row-thumb">
        <img :src="displayImageSrc" :alt="instrument.name" loading="lazy" @error="onImageError" />
      </RouterLink>

      <div class="row-info">
        <div class="row-title-line">
          <RouterLink :to="detailRoute" class="row-title">
            {{ instrument.name }}
          </RouterLink>
          <span class="row-cat-chip">{{ categoryLabel }}</span>
        </div>

        <p v-if="instrument.lab" class="row-lab">{{ instrument.lab }}</p>

        <dl class="row-meta">
          <div v-if="instrument.model">
            <dt>型号：</dt>
            <dd>{{ instrument.model }}</dd>
          </div>
          <div>
            <dt>所属单位：</dt>
            <dd>{{ instrument.unitName || '—' }}</dd>
          </div>
          <div>
            <dt>放置地点：</dt>
            <dd>{{ instrument.campus }} · {{ instrument.location || '—' }}</dd>
          </div>
          <div>
            <dt>开放时段：</dt>
            <dd class="tabular">{{ instrument.openStart }}–{{ instrument.openEnd }}</dd>
          </div>
          <div>
            <dt>设备状态：</dt>
            <dd>
              <span class="status-dot" :class="isAvailable ? 'dot-ok' : 'dot-warn'"></span>
              <span :class="isAvailable ? 'status-ok-text' : 'status-warn-text'">
                {{ statusInfo.label }}
              </span>
            </dd>
          </div>
        </dl>

        <div class="row-rating">
          <span class="stars" :aria-label="starAriaLabel">
            <Star
              v-for="n in 5"
              :key="n"
              :size="15"
              :class="n <= filledStars ? 'star-filled' : 'star-empty'"
            />
          </span>
          <span class="rating-text tabular">
            {{ hasRating ? `${ratingText} 分` : '暂无评价' }}
          </span>
        </div>
      </div>
    </div>

    <div class="row-side">
      <div class="row-stats tabular">
        <div class="stat-line">
          <CalendarCheck :size="14" class="stat-icon" />
          <span>{{ instrument.bookingCount || 0 }} 次预约</span>
        </div>
        <div class="stat-line">
          <MessageSquare :size="14" class="stat-icon" />
          <span>{{ instrument.reviewCount || 0 }} 条评价</span>
        </div>
      </div>

      <RouterLink
        :to="detailRoute"
        class="btn btn-primary row-action-btn"
        :class="{ 'btn-outline-secondary': !isAvailable }"
      >
        {{ isAvailable ? '立即预约' : '查看详情' }}
      </RouterLink>
    </div>
  </article>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { Star, CalendarCheck, MessageSquare } from 'lucide-vue-next'
import { getInstrumentImage, getSafeSameOriginImageUrl } from '@/assets/imageMap'
import { normalizeCategoryLabel, resolveImageKey, INSTRUMENT_STATUS_MAP } from '@/constants/domain'
import { formatRating } from '@/utils/format'

const props = defineProps({
  instrument: { type: Object, required: true },
  selectedDate: { type: String, default: '' }
})

const remoteFailed = ref(false)
watch(
  () => props.instrument.imageUrl,
  () => {
    remoteFailed.value = false
  }
)

const detailRoute = computed(() => {
  const path = `/instruments/${props.instrument.id}`
  const query = {}
  if (props.selectedDate) {
    query.date = props.selectedDate
  }
  if (props.instrument.status === 'AVAILABLE') {
    query.tab = 'booking'
  }
  return Object.keys(query).length > 0 ? { path, query } : path
})

const isAvailable = computed(() => props.instrument.status === 'AVAILABLE')
const categoryLabel = computed(() => normalizeCategoryLabel(props.instrument.category))
const resolvedImageKey = computed(() => resolveImageKey(props.instrument.imageKey, props.instrument.category))
const fallbackImageSrc = computed(() => getInstrumentImage(resolvedImageKey.value, props.instrument))
const displayImageSrc = computed(() => {
  if (!remoteFailed.value) {
    const safeUrl = getSafeSameOriginImageUrl(props.instrument.imageUrl)
    if (safeUrl) return safeUrl
  }
  return fallbackImageSrc.value
})

function onImageError() {
  if (!remoteFailed.value) {
    remoteFailed.value = true
  }
}

const statusInfo = computed(
  () => INSTRUMENT_STATUS_MAP[props.instrument.status] || { label: props.instrument.status || '未知', tone: 'neutral' }
)
const hasRating = computed(() => Number(props.instrument.reviewCount) > 0 && Number(props.instrument.rating) > 0)
const ratingText = computed(() => formatRating(props.instrument.rating, props.instrument.reviewCount))
const filledStars = computed(() => (hasRating.value ? Math.round(Number(props.instrument.rating)) : 0))
const starAriaLabel = computed(() => (hasRating.value ? `${ratingText.value} 分` : '暂无评价'))
</script>

<style scoped>
.instrument-card {
  display: flex;
  align-items: stretch;
  justify-content: space-between;
  gap: 20px;
  padding: 20px 22px;
  background: #ffffff;
  border: 1px solid #e5ebf3;
  border-radius: 4px;
  transition: border-color 0.16s ease, box-shadow 0.16s ease;
}

.instrument-card:hover {
  border-color: #b7d3f7;
  box-shadow: 0 4px 14px rgba(29, 117, 229, 0.08);
}

.row-main {
  display: flex;
  gap: 22px;
  min-width: 0;
  flex: 1;
}

.row-thumb {
  flex: 0 0 212px;
  width: 212px;
  height: 159px;
  border-radius: 4px;
  overflow: hidden;
  border: 1px solid #edf1f7;
  background: #f5f8fb;
  display: block;
}

.row-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.22s ease;
}

.instrument-card:hover .row-thumb img {
  transform: scale(1.03);
}

.row-info {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
}

.row-title-line {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.row-title {
  font-size: 17px;
  font-weight: 700;
  color: #1f2937;
  line-height: 1.35;
}

.row-title:hover {
  color: #1d75e5;
}

.row-cat-chip {
  font-size: 12px;
  color: #1d75e5;
  background: #eef5fe;
  border: 1px solid #d4e6fc;
  border-radius: 3px;
  padding: 1px 7px;
  white-space: nowrap;
}

.row-lab {
  margin: 4px 0 8px;
  font-size: 13px;
  color: #1d75e5;
}

.row-meta {
  margin: 0;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px 16px;
  font-size: 13px;
  line-height: 1.6;
}

.row-meta > div {
  display: flex;
  align-items: baseline;
  min-width: 0;
}

.row-meta dt {
  color: #6b7280;
  flex-shrink: 0;
}

.row-meta dd {
  margin: 0;
  color: #374151;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.status-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
  flex-shrink: 0;
}

.dot-ok {
  background: #16a34a;
}

.dot-warn {
  background: #ea580c;
}

.status-ok-text {
  color: #15803d;
  font-weight: 500;
}

.status-warn-text {
  color: #c2410c;
  font-weight: 500;
}

.row-rating {
  margin-top: auto;
  padding-top: 10px;
  display: flex;
  align-items: center;
  gap: 8px;
}

.stars {
  display: inline-flex;
  align-items: center;
  gap: 2px;
}

.star-filled {
  color: #f59e0b;
  fill: #f59e0b;
}

.star-empty {
  color: #d1d5db;
}

.rating-text {
  font-size: 13px;
  color: #6b7280;
}

.row-side {
  flex: 0 0 132px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  align-items: flex-end;
  padding-left: 16px;
  border-left: 1px solid #f0f3f7;
}

.row-stats {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-items: flex-end;
  font-size: 13px;
  color: #6b7280;
}

.stat-line {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  white-space: nowrap;
}

.stat-icon {
  color: #94a3b8;
}

.row-action-btn {
  width: 112px;
  height: 36px;
  padding: 0 12px;
  font-size: 14px;
  font-weight: 500;
  border-radius: 3px;
  background: #1d75e5;
  border: 1px solid #1d75e5;
  color: #ffffff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  white-space: nowrap;
}

.row-action-btn:hover {
  background: #1562c4;
  border-color: #1562c4;
}

.row-action-btn.btn-outline-secondary {
  background: #ffffff;
  color: #1d75e5;
  border-color: #1d75e5;
}

.row-action-btn.btn-outline-secondary:hover {
  background: #eef5fe;
}

@media (max-width: 820px) {
  .instrument-card {
    flex-direction: column;
    gap: 12px;
    padding: 14px;
  }

  .row-main {
    gap: 12px;
  }

  .row-thumb {
    flex: 0 0 100px;
    width: 100px;
    height: 76px;
    align-self: flex-start;
  }

  .row-thumb img {
    object-fit: contain;
    background: #f3f7fc;
  }

  .row-title {
    font-size: 15px;
  }

  .row-cat-chip {
    display: none;
  }

  .row-lab {
    margin: 2px 0 4px;
    font-size: 12px;
  }

  .row-meta {
    grid-template-columns: 1fr;
    gap: 2px;
    font-size: 12px;
    line-height: 1.45;
  }

  .row-rating {
    padding-top: 6px;
  }

  .row-side {
    flex: none;
    flex-direction: row;
    align-items: center;
    padding-left: 0;
    padding-top: 10px;
    border-left: none;
    border-top: 1px solid #f0f3f7;
    width: 100%;
  }

  .row-stats {
    flex-direction: row;
    gap: 12px;
    font-size: 12px;
    align-items: center;
  }

  .row-action-btn {
    width: auto;
    min-width: 96px;
    height: 32px;
    font-size: 13px;
    padding: 0 14px;
  }
}
</style>
