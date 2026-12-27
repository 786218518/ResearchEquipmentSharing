<template>
  <div class="detail-page">
    <div class="detail-container">
      <!-- Compact breadcrumb -->
      <nav class="breadcrumb" aria-label="当前位置">
        <span class="bc-prefix">当前位置：</span>
        <RouterLink to="/" class="bc-link">首页</RouterLink>
        <span class="bc-sep">&gt;</span>
        <RouterLink to="/instruments" class="bc-link">预约服务</RouterLink>
        <span class="bc-sep">&gt;</span>
        <span class="bc-current">详情</span>
      </nav>

      <LoadingState v-if="loading" text="正在加载仪器详情..." />
      <div v-else-if="errorMsg" class="alert alert-error">
        <AlertCircle :size="18" />
        <span>{{ errorMsg }}</span>
      </div>

      <div v-else-if="instrument" class="detail-layout">
        <!-- Main 920px Column -->
        <main class="main-col">
          <!-- Top Horizontal Overview Card -->
          <section class="panel overview-card">
            <div class="overview-gallery">
              <button
                type="button"
                class="overview-thumb"
                :aria-label="`放大查看：${activeGalleryItem.label}`"
                @click="openZoom"
              >
                <img :src="activeGalleryItem.src" :alt="`${instrument.name} - ${activeGalleryItem.label}`" @error="onImageError(activeGalleryItem.src)" />
                <span class="thumb-caption">{{ activeGalleryItem.label }}</span>
                <span class="thumb-zoom-hint" aria-hidden="true">点击放大</span>
              </button>

              <div v-if="galleryItems.length > 1" class="thumb-strip" role="tablist" aria-label="仪器图片切换">
                <button
                  v-for="(item, idx) in galleryItems"
                  :key="item.src"
                  type="button"
                  role="tab"
                  class="thumb-mini"
                  :class="{ active: idx === activeImageIdx }"
                  :aria-selected="idx === activeImageIdx"
                  :title="item.label"
                  @click="activeImageIdx = idx"
                >
                  <img :src="item.src" :alt="item.label" @error="onImageError(item.src)" />
                  <span class="mini-label">{{ item.shortLabel }}</span>
                </button>
              </div>
            </div>

            <div class="overview-body">
              <h1 class="detail-title">{{ instrument.name }}</h1>

              <dl class="overview-meta">
                <div>
                  <dt>所属单位：</dt>
                  <dd>{{ instrument.unitName || '—' }}</dd>
                </div>
                <div v-if="instrument.lab">
                  <dt>所属实验室：</dt>
                  <dd>{{ instrument.lab }}</dd>
                </div>
                <div>
                  <dt>放置地点：</dt>
                  <dd>{{ instrument.campus }} · {{ instrument.location || '—' }}</dd>
                </div>
                <div v-if="instrument.model">
                  <dt>仪器型号：</dt>
                  <dd>{{ instrument.model }}</dd>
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

              <div class="overview-rating">
                <span class="stars" :aria-label="hasRating ? `${ratingText} 分` : '暂无评价'">
                  <Star
                    v-for="n in 5"
                    :key="n"
                    :size="15"
                    :class="n <= filledStars ? 'star-filled' : 'star-empty'"
                  />
                </span>
                <span class="rating-text tabular">
                  {{ hasRating ? `${ratingText} 分（${instrument.reviewCount} 条评价）` : '暂无评价' }}
                </span>
              </div>
            </div>

            <div class="overview-side">
              <div class="ov-stats tabular">
                <div class="ov-stat-line">
                  <CalendarCheck :size="14" />
                  <span>{{ instrument.bookingCount || 0 }} 次预约</span>
                </div>
                <div class="ov-stat-line">
                  <MessageSquare :size="14" />
                  <span>{{ instrument.reviewCount || 0 }} 条评价</span>
                </div>
              </div>

              <button
                type="button"
                class="btn btn-primary ov-book-btn"
                @click="jumpToBookingTab"
              >
                {{ isAvailable ? '立即预约' : '查看预约时段' }}
              </button>
            </div>
          </section>

          <!-- Four Real Tabs -->
          <section ref="tabsSectionRef" class="panel tabs-panel">
            <div class="tab-bar" role="tablist" aria-label="仪器详情分栏">
              <button
                v-for="tab in DETAIL_TABS"
                :key="tab.key"
                type="button"
                role="tab"
                :aria-selected="activeTab === tab.key"
                class="tab-btn"
                :class="{ active: activeTab === tab.key }"
                @click="activeTab = tab.key"
              >
                {{ tab.label }}
                <span v-if="tab.key === 'ratings' && ratings.length > 0" class="tab-count tabular">
                  ({{ ratings.length }})
                </span>
              </button>
            </div>

            <div class="tab-body">
              <!-- Tab 1: Basic Info -->
              <div v-show="activeTab === 'info'" class="tab-pane">
                <div class="info-group">
                  <h2 class="group-title">
                    <span class="group-dot"></span>
                    <span>仪器信息</span>
                  </h2>
                  <div class="info-grid">
                    <div class="info-item">
                      <span class="info-label">仪器名称：</span>
                      <span class="info-val">{{ instrument.name }}</span>
                    </div>
                    <div class="info-item">
                      <span class="info-label">所属分类：</span>
                      <span class="info-val">{{ categoryLabel }}</span>
                    </div>
                    <div v-if="instrument.model" class="info-item">
                      <span class="info-label">型号：</span>
                      <span class="info-val">{{ instrument.model }}</span>
                    </div>
                    <div class="info-item">
                      <span class="info-label">开放时段：</span>
                      <span class="info-val tabular">{{ instrument.openStart }}–{{ instrument.openEnd }}</span>
                    </div>
                    <div class="info-item">
                      <span class="info-label">设备状态：</span>
                      <span class="info-val">{{ statusInfo.label }}</span>
                    </div>
                    <div class="info-item">
                      <span class="info-label">累计预约：</span>
                      <span class="info-val tabular">{{ instrument.bookingCount || 0 }} 次</span>
                    </div>
                  </div>
                </div>

                <div class="info-group">
                  <h2 class="group-title">
                    <span class="group-dot"></span>
                    <span>仪器所属</span>
                  </h2>
                  <div class="info-grid">
                    <div class="info-item">
                      <span class="info-label">所属单位：</span>
                      <span class="info-val">{{ instrument.unitName || '—' }}</span>
                    </div>
                    <div v-if="instrument.lab" class="info-item">
                      <span class="info-label">所属实验室：</span>
                      <span class="info-val">{{ instrument.lab }}</span>
                    </div>
                    <div class="info-item info-full">
                      <span class="info-label">放置地点：</span>
                      <span class="info-val">{{ instrument.campus }} · {{ instrument.location || '—' }}</span>
                    </div>
                  </div>
                </div>

                <div class="info-group">
                  <h2 class="group-title">
                    <span class="group-dot"></span>
                    <span>设备简介与技术参数</span>
                  </h2>
                  <p class="detail-desc">{{ instrument.description || '暂无详细说明' }}</p>

                  <div v-if="parsedSpecs.length > 0" class="specs-table-wrap">
                    <table class="data-table specs-table">
                      <tbody>
                        <tr v-for="(spec, idx) in parsedSpecs" :key="idx">
                          <th>{{ spec.key }}</th>
                          <td>{{ spec.value }}</td>
                        </tr>
                      </tbody>
                    </table>
                  </div>
                  <p v-else-if="instrument.specs" class="detail-desc">{{ instrument.specs }}</p>
                </div>
              </div>

              <!-- Tab 2: Map & Location -->
              <div v-show="activeTab === 'location'" class="tab-pane">
                <div class="loc-summary">
                  <div class="loc-icon-wrap">
                    <MapPin :size="20" />
                  </div>
                  <div class="loc-text">
                    <div class="loc-title">河北工业大学 · {{ instrument.campus }}</div>
                    <div class="loc-address">
                      {{ instrument.unitName }}
                      <template v-if="instrument.lab"> · {{ instrument.lab }}</template>
                      · {{ instrument.location || '具体房间请咨询管理单位' }}
                    </div>
                  </div>
                  <button type="button" class="btn btn-secondary btn-sm" @click="copyLocation">
                    <Copy :size="14" />
                    <span>复制地址</span>
                  </button>
                </div>

                <div class="campus-map-box">
                  <svg viewBox="0 0 680 240" class="campus-map-svg" aria-label="校区楼室位置示意图">
                    <rect width="680" height="240" fill="#f2f6fb" rx="4" />
                    <!-- Roads -->
                    <line x1="0" y1="120" x2="680" y2="120" stroke="#dce5f2" stroke-width="18" />
                    <line x1="220" y1="0" x2="220" y2="240" stroke="#dce5f2" stroke-width="14" />
                    <line x1="470" y1="0" x2="470" y2="240" stroke="#dce5f2" stroke-width="12" />
                    <!-- Surrounding building blocks -->
                    <rect x="44" y="32" width="136" height="62" rx="4" fill="#e5edf7" stroke="#cfdbe9" />
                    <text x="112" y="68" text-anchor="middle" font-size="12" fill="#64748b">教学实验区</text>
                    <rect x="44" y="148" width="136" height="60" rx="4" fill="#e5edf7" stroke="#cfdbe9" />
                    <text x="112" y="182" text-anchor="middle" font-size="12" fill="#64748b">综合服务中心</text>
                    <rect x="506" y="148" width="136" height="60" rx="4" fill="#e5edf7" stroke="#cfdbe9" />
                    <text x="574" y="182" text-anchor="middle" font-size="12" fill="#64748b">学院科研楼群</text>
                    <!-- Highlighted target building -->
                    <rect x="266" y="32" width="168" height="66" rx="5" fill="#e2effe" stroke="#1d75e5" stroke-width="2" />
                    <circle cx="350" cy="58" r="9" fill="#1d75e5" />
                    <circle cx="350" cy="58" r="3.5" fill="#ffffff" />
                    <text x="350" y="84" text-anchor="middle" font-size="13" font-weight="600" fill="#1d4ed8">
                      {{ instrument.location || instrument.campus }}
                    </text>
                    <text x="350" y="176" text-anchor="middle" font-size="12" fill="#475569">
                      示意图仅作楼室方位参考，不代表精确经纬度坐标
                    </text>
                    <text x="574" y="68" text-anchor="middle" font-size="12" fill="#64748b">
                      {{ instrument.campus }}
                    </text>
                  </svg>
                </div>
                <p class="loc-note">
                  提示：预约审批通过后，请按约定时间前往「{{ instrument.campus }} {{ instrument.location || '' }}」联系管理单位登记上机。
                </p>
              </div>

              <!-- Tab 3: Ratings -->
              <div v-show="activeTab === 'ratings'" class="tab-pane">
                <div class="rating-overview-bar">
                  <span class="rating-big tabular">{{ hasRating ? ratingText : '—' }}</span>
                  <div class="rating-meta">
                    <span class="stars">
                      <Star
                        v-for="n in 5"
                        :key="n"
                        :size="16"
                        :class="n <= filledStars ? 'star-filled' : 'star-empty'"
                      />
                    </span>
                    <span class="rating-count-text tabular">共 {{ ratings.length }} 条真实服务评价</span>
                  </div>
                </div>

                <LoadingState v-if="ratingsLoading" text="正在加载评价..." />
                <EmptyState
                  v-else-if="ratings.length === 0"
                  title="暂无服务评价"
                  description="实验完成后，预约用户可在个人工作台留下评分与使用反馈。"
                />
                <ul v-else class="rating-list">
                  <li v-for="item in ratings" :key="item.id" class="rating-item">
                    <div class="rating-head">
                      <span class="rating-user">{{ item.userName }}</span>
                      <span class="stars" :aria-label="`${item.score} 星`">
                        <Star
                          v-for="n in 5"
                          :key="n"
                          :size="14"
                          :class="n <= item.score ? 'star-filled' : 'star-empty'"
                        />
                      </span>
                      <span class="rating-time tabular">{{ formatDateTime(item.createdAt) }}</span>
                    </div>
                    <p class="rating-comment">{{ item.comment || '用户未填写文字评价。' }}</p>
                  </li>
                </ul>
              </div>

              <!-- Tab 4: Booking Calendar -->
              <div v-show="activeTab === 'booking'" class="tab-pane booking-pane">
                <h2 class="group-title">
                  <span class="group-dot"></span>
                  <span>在线时段预约</span>
                </h2>

                <div v-if="!isAvailable" class="alert alert-warning">
                  <AlertTriangle :size="17" />
                  <span>该仪器当前处于维护状态，暂不开放新增预约。</span>
                </div>

                <EquipmentWeekCalendar
                  :selected-date="selectedDate"
                  :today="today"
                  :max-date="maxDate"
                  :slots="slots"
                  :selected-start="selectedStart"
                  :loading="slotsLoading"
                  :error-msg="slotsError"
                  :instrument-status="instrument.status"
                  @update:selected-date="onDateChange"
                  @select-start="selectedStart = $event"
                />

                <div class="booking-form-box">
                  <div class="field">
                    <label class="field-label" for="booking-purpose">
                      实验用途说明<span class="field-required">*</span>
                    </label>
                    <textarea
                      id="booking-purpose"
                      v-model="purpose"
                      class="textarea"
                      maxlength="500"
                      placeholder="请简要说明实验课题、样品类型及检测需求"
                    ></textarea>
                  </div>

                  <div v-if="bookingError" class="alert alert-error">
                    <AlertCircle :size="16" />
                    <span>{{ bookingError }}</span>
                  </div>

                  <div class="booking-submit-row">
                    <template v-if="!auth.isAuthenticated.value">
                      <RouterLink
                        :to="{ path: '/login', query: { redirect: route.fullPath } }"
                        class="btn btn-primary btn-lg submit-action-btn"
                      >
                        登录普通用户账号后预约
                      </RouterLink>
                    </template>
                    <template v-else-if="auth.role.value !== 'USER'">
                      <div class="alert alert-info full-info">
                        <Info :size="16" />
                        <span>当前为管理账号，仅普通用户账号可提交仪器预约。</span>
                      </div>
                    </template>
                    <template v-else>
                      <button
                        type="button"
                        class="btn btn-primary btn-lg submit-action-btn"
                        :disabled="submitting || !isAvailable || !selectedStart"
                        @click="submitBooking"
                      >
                        {{
                          submitting
                            ? '正在提交...'
                            : selectedStart
                              ? `预约 ${selectedDate} ${selectedStart}`
                              : '请先选择时段'
                        }}
                      </button>
                    </template>
                  </div>
                </div>
              </div>
            </div>
          </section>
        </main>

        <!-- Right 260px Sidebar -->
        <aside class="side-col">
          <!-- Card 1: News / Help -->
          <section class="panel side-card">
            <div class="side-tabs">
              <button
                type="button"
                class="side-tab"
                :class="{ active: infoSideTab === 'news' }"
                @click="infoSideTab = 'news'"
              >
                通知公告
              </button>
              <button
                type="button"
                class="side-tab"
                :class="{ active: infoSideTab === 'help' }"
                @click="infoSideTab = 'help'"
              >
                帮助说明
              </button>
            </div>

            <div v-if="infoSideTab === 'news'" class="side-card-body">
              <p v-if="newsList.length === 0" class="side-empty">暂无通知公告</p>
              <ul v-else class="side-news-list">
                <li v-for="item in newsList" :key="item.id">
                  <RouterLink to="/news" class="side-news-link">
                    <span class="side-news-title">{{ item.title }}</span>
                    <span class="side-news-date tabular">{{ formatDateOnly(item.createdAt) }}</span>
                  </RouterLink>
                </li>
              </ul>
            </div>
            <div v-else class="side-card-body">
              <ol class="side-help-list">
                <li v-for="step in USAGE_GUIDE_STEPS" :key="step.step">
                  <strong>{{ step.title }}</strong>
                  <span>{{ step.desc }}</span>
                </li>
              </ol>
            </div>
          </section>

          <!-- Card 2: Popular / High Rating -->
          <section class="panel side-card">
            <div class="side-tabs">
              <button
                type="button"
                class="side-tab"
                :class="{ active: rankSideTab === 'hot' }"
                @click="rankSideTab = 'hot'"
              >
                热门仪器
              </button>
              <button
                type="button"
                class="side-tab"
                :class="{ active: rankSideTab === 'rated' }"
                @click="rankSideTab = 'rated'"
              >
                高分推荐
              </button>
            </div>

            <div class="side-card-body">
              <p v-if="activeSideRank.length === 0" class="side-empty">暂无推荐仪器</p>
              <ol v-else class="side-rank-list">
                <li v-for="(item, idx) in activeSideRank" :key="item.id">
                  <RouterLink :to="`/instruments/${item.id}`" class="side-rank-link">
                    <span class="rank-badge" :class="{ top: idx < 3 }">{{ idx + 1 }}</span>
                    <span class="rank-name">{{ item.name }}</span>
                    <span class="rank-meta tabular">{{ item.meta }}</span>
                  </RouterLink>
                </li>
              </ol>
            </div>
          </section>
        </aside>
      </div>
    </div>

    <!-- Image Zoom Lightbox -->
    <Teleport to="body">
      <div
        v-if="zoomOpen && instrument"
        class="zoom-backdrop"
        role="dialog"
        aria-modal="true"
        :aria-label="`${instrument.name} 图片预览`"
        @click.self="closeZoom"
      >
        <div class="zoom-panel">
          <div class="zoom-head">
            <span class="zoom-title">{{ instrument.name }} · {{ activeGalleryItem.label }}</span>
            <button type="button" class="zoom-close" aria-label="关闭大图" @click="closeZoom">×</button>
          </div>
          <div class="zoom-body">
            <button
              v-if="galleryItems.length > 1"
              type="button"
              class="zoom-nav prev"
              aria-label="上一张图片"
              @click="prevZoomImage"
            >
              ‹
            </button>
            <img :src="activeGalleryItem.src" :alt="activeGalleryItem.label" class="zoom-img" />
            <button
              v-if="galleryItems.length > 1"
              type="button"
              class="zoom-nav next"
              aria-label="下一张图片"
              @click="nextZoomImage"
            >
              ›
            </button>
          </div>
          <div class="zoom-foot">
            <span>{{ activeGalleryItem.note }}</span>
            <span v-if="galleryItems.length > 1" class="tabular">{{ activeImageIdx + 1 }} / {{ galleryItems.length }}</span>
          </div>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  MapPin,
  Star,
  AlertCircle,
  AlertTriangle,
  Info,
  CalendarCheck,
  MessageSquare,
  Copy
} from 'lucide-vue-next'
import { getInstrumentImage, INSTRUMENT_IMAGES, getSafeSameOriginImageUrl } from '@/assets/imageMap'
import {
  normalizeCategoryLabel,
  resolveImageKey,
  INSTRUMENT_STATUS_MAP,
  USAGE_GUIDE_STEPS
} from '@/constants/domain'
import { instrumentApi, bookingApi, newsApi, statsApi } from '@/api/services'
import { useAuth } from '@/stores/auth'
import { useToast } from '@/stores/toast'
import {
  getBeijingToday,
  getMaxBookingDate,
  formatDateTime,
  formatDateOnly,
  formatRating,
  parseSpecs
} from '@/utils/format'
import EquipmentWeekCalendar from '@/components/EquipmentWeekCalendar.vue'
import LoadingState from '@/components/LoadingState.vue'
import EmptyState from '@/components/EmptyState.vue'

const DETAIL_TABS = [
  { key: 'info', label: '基本信息' },
  { key: 'location', label: '地图位置' },
  { key: 'ratings', label: '服务评价' },
  { key: 'booking', label: '预约时间' }
]

const route = useRoute()
const router = useRouter()
const auth = useAuth()
const toast = useToast()

const today = getBeijingToday()
const maxDate = getMaxBookingDate()

const tabsSectionRef = ref(null)
const activeTab = ref(route.query.tab === 'booking' || route.query.date ? 'booking' : 'info')
const infoSideTab = ref('news')
const rankSideTab = ref('hot')

const instrument = ref(null)
const loading = ref(true)
const errorMsg = ref('')

const ratings = ref([])
const ratingsLoading = ref(true)

const newsList = ref([])
const hotList = ref([])
const ratedList = ref([])

function sanitizeBookingDate(value) {
  const str = String(value || '').trim()
  if (/^\d{4}-\d{2}-\d{2}$/.test(str) && str >= today && str <= maxDate) {
    return str
  }
  return today
}

const selectedDate = ref(sanitizeBookingDate(route.query.date))
const slots = ref([])
const slotsLoading = ref(false)
const slotsError = ref('')
const selectedStart = ref('')
const purpose = ref('')
const submitting = ref(false)
const bookingError = ref('')
let slotsReqSeq = 0

const isAvailable = computed(() => instrument.value?.status === 'AVAILABLE')
const categoryLabel = computed(() => normalizeCategoryLabel(instrument.value?.category))
const resolvedImageKey = computed(() => resolveImageKey(instrument.value?.imageKey, instrument.value?.category))

const activeImageIdx = ref(0)
const zoomOpen = ref(false)
const failedSrcs = ref(new Set())

const galleryItems = computed(() => {
  const inst = instrument.value
  if (!inst) return []
  const items = []
  const seen = new Set()

  const pushUnique = (src, label, shortLabel, note) => {
    if (!src || seen.has(src) || failedSrcs.value.has(src)) return
    seen.add(src)
    items.push({ src, label, shortLabel, note })
  }

  // Optional same-origin real photos from API (imageUrl + imageUrls[])
  const safePrimary = getSafeSameOriginImageUrl(inst.imageUrl)
  if (safePrimary) {
    pushUnique(safePrimary, '设备实拍图', '实拍', '同源设备实拍照片')
  }
  if (Array.isArray(inst.imageUrls)) {
    inst.imageUrls.forEach((rawUrl, i) => {
      const safe = getSafeSameOriginImageUrl(rawUrl)
      if (safe) {
        pushUnique(safe, `设备实拍图 ${i + 1}`, `图${i + 1}`, '同源设备实拍照片')
      }
    })
  }

  // Explicit illustrative local assets (clearly labeled as schematics, never claimed as real photos)
  const deviceSrc = getInstrumentImage(resolvedImageKey.value, inst)
  const categoryJpg = INSTRUMENT_IMAGES[resolvedImageKey.value] || INSTRUMENT_IMAGES.other
  const isSvg = typeof deviceSrc === 'string' && (deviceSrc.endsWith('.svg') || deviceSrc.startsWith('data:image/svg'))
  if (deviceSrc && deviceSrc !== categoryJpg) {
    pushUnique(
      deviceSrc,
      isSvg ? '设备结构示意图（非实拍）' : '类别示意图（非实拍）',
      '设备示意',
      '示意图仅用于设备类别识别，非真实设备实拍照片'
    )
  }
  pushUnique(
    categoryJpg,
    `${categoryLabel.value}环境示意（非实拍）`,
    '环境示意',
    '实验室环境示意图仅作演示参考，非真实设备实拍照片'
  )

  return items.length > 0
    ? items
    : [{ src: categoryJpg, label: '类别环境示意（非实拍）', shortLabel: '示意', note: '实验室环境示意图仅作演示参考' }]
})

const activeGalleryItem = computed(() => {
  const list = galleryItems.value
  const safeIdx = Math.min(Math.max(0, activeImageIdx.value), Math.max(0, list.length - 1))
  return list[safeIdx] || { src: INSTRUMENT_IMAGES.other, label: '类别环境示意（非实拍）', shortLabel: '示意', note: '' }
})

function onImageError(src) {
  if (!src || failedSrcs.value.has(src)) return
  const next = new Set(failedSrcs.value)
  next.add(src)
  failedSrcs.value = next
  if (activeImageIdx.value >= galleryItems.value.length) {
    activeImageIdx.value = 0
  }
}

function resetGallery() {
  activeImageIdx.value = 0
  zoomOpen.value = false
  failedSrcs.value = new Set()
}

function openZoom() {
  zoomOpen.value = true
}

function closeZoom() {
  zoomOpen.value = false
}

function prevZoomImage() {
  const len = galleryItems.value.length
  if (len <= 1) return
  activeImageIdx.value = (activeImageIdx.value - 1 + len) % len
}

function nextZoomImage() {
  const len = galleryItems.value.length
  if (len <= 1) return
  activeImageIdx.value = (activeImageIdx.value + 1) % len
}

function onZoomKeydown(e) {
  if (!zoomOpen.value) return
  if (e.key === 'Escape') {
    e.preventDefault()
    closeZoom()
  } else if (e.key === 'ArrowLeft') {
    e.preventDefault()
    prevZoomImage()
  } else if (e.key === 'ArrowRight') {
    e.preventDefault()
    nextZoomImage()
  }
}

const statusInfo = computed(
  () => INSTRUMENT_STATUS_MAP[instrument.value?.status] || { label: instrument.value?.status || '未知', tone: 'neutral' }
)
const hasRating = computed(() => Number(instrument.value?.reviewCount) > 0 && Number(instrument.value?.rating) > 0)
const ratingText = computed(() => formatRating(instrument.value?.rating, instrument.value?.reviewCount))
const filledStars = computed(() => (hasRating.value ? Math.round(Number(instrument.value.rating)) : 0))
const parsedSpecs = computed(() => parseSpecs(instrument.value?.specs))

const activeSideRank = computed(() => (rankSideTab.value === 'hot' ? hotList.value : ratedList.value))

function onDateChange(val) {
  selectedDate.value = sanitizeBookingDate(val)
}

async function jumpToBookingTab() {
  activeTab.value = 'booking'
  await nextTick()
  tabsSectionRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

async function copyLocation() {
  const text = `河北工业大学 ${instrument.value.campus} ${instrument.value.location || ''}`.trim()
  try {
    await navigator.clipboard.writeText(text)
    toast.success('已复制设备放置地址')
  } catch {
    toast.info(`放置地点：${text}`)
  }
}

async function loadDetail() {
  loading.value = true
  errorMsg.value = ''
  const id = route.params.id
  try {
    instrument.value = await instrumentApi.get(id)
    await loadSlots()
    loadRatings()
  } catch (err) {
    errorMsg.value = err.message
    instrument.value = null
  } finally {
    loading.value = false
    if (route.query.focus === 'schedule' && route.query.tab === 'booking') {
      await jumpToBookingTab()
    }
  }
}

async function loadSlots() {
  if (!route.params.id) return
  const reqSeq = ++slotsReqSeq
  const reqDate = selectedDate.value
  slotsLoading.value = true
  slotsError.value = ''
  selectedStart.value = ''
  try {
    const data = await instrumentApi.slots(route.params.id, reqDate)
    if (reqSeq !== slotsReqSeq) return
    slots.value = Array.isArray(data) ? data : []
  } catch (err) {
    if (reqSeq !== slotsReqSeq) return
    slotsError.value = err.message
    slots.value = []
  } finally {
    if (reqSeq === slotsReqSeq) {
      slotsLoading.value = false
    }
  }
}

async function loadRatings() {
  ratingsLoading.value = true
  try {
    const data = await instrumentApi.ratings(route.params.id)
    ratings.value = Array.isArray(data) ? data : []
  } catch {
    ratings.value = []
  } finally {
    ratingsLoading.value = false
  }
}

function loadSidebarData() {
  newsApi
    .list()
    .then((data) => {
      newsList.value = Array.isArray(data) ? data.slice(0, 5) : []
    })
    .catch(() => {
      newsList.value = []
    })

  statsApi
    .get()
    .then((data) => {
      const top = Array.isArray(data?.topInstruments) ? data.topInstruments.slice(0, 5) : []
      hotList.value = top.map((it) => ({ id: it.id, name: it.name, meta: `${it.count}次` }))
    })
    .catch(() => {
      hotList.value = []
    })

  instrumentApi
    .list()
    .then((data) => {
      const list = Array.isArray(data) ? data : []
      ratedList.value = [...list]
        .filter((it) => Number(it.reviewCount) > 0)
        .sort((a, b) => (b.rating || 0) - (a.rating || 0) || (b.reviewCount || 0) - (a.reviewCount || 0))
        .slice(0, 5)
        .map((it) => ({ id: it.id, name: it.name, meta: `${Number(it.rating).toFixed(1)}分` }))
    })
    .catch(() => {
      ratedList.value = []
    })
}

async function submitBooking() {
  bookingError.value = ''
  if (!selectedStart.value) {
    bookingError.value = '请先选择可预约时段'
    return
  }
  if (!purpose.value.trim()) {
    bookingError.value = '请填写实验用途说明'
    return
  }
  submitting.value = true
  try {
    await bookingApi.create({
      instrumentId: Number(instrument.value.id),
      date: selectedDate.value,
      start: selectedStart.value,
      purpose: purpose.value.trim()
    })
    toast.success('预约申请已提交，请等待管理单位审批')
    purpose.value = ''
    selectedStart.value = ''
    await loadSlots()
    router.push('/workspace/user')
  } catch (err) {
    bookingError.value = err.message
    if (err.status === 409) {
      await loadSlots()
    }
  } finally {
    submitting.value = false
  }
}

watch(selectedDate, (newDate) => {
  const safe = sanitizeBookingDate(newDate)
  if (safe !== newDate) {
    selectedDate.value = safe
    return
  }
  if (String(route.query.date || '') !== safe) {
    router.replace({ path: route.path, query: { ...route.query, date: safe } })
  }
  if (instrument.value) {
    loadSlots()
  }
})

watch(
  () => route.query.date,
  (qDate) => {
    const safe = sanitizeBookingDate(qDate)
    if (qDate && safe !== selectedDate.value) {
      selectedDate.value = safe
    }
  }
)

watch(
  () => route.params.id,
  () => {
    resetGallery()
    activeTab.value = route.query.tab === 'booking' || route.query.date ? 'booking' : 'info'
    loadDetail()
  }
)

watch(
  () => [instrument.value?.id, instrument.value?.imageUrl],
  () => {
    resetGallery()
  }
)

watch(
  () => route.query.tab,
  (qTab) => {
    if (qTab === 'booking') {
      activeTab.value = 'booking'
    }
  }
)

onMounted(() => {
  window.addEventListener('keydown', onZoomKeydown)
  loadDetail()
  loadSidebarData()
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onZoomKeydown)
})
</script>

<style scoped>
.detail-page {
  background: #f5f8fb;
  min-height: calc(100vh - 140px);
  padding-bottom: 44px;
}

.detail-container {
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

.detail-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 260px;
  gap: 20px;
  align-items: start;
}

.main-col {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* Overview card */
.overview-card {
  display: flex;
  align-items: stretch;
  gap: 22px;
  padding: 22px;
}

.overview-gallery {
  flex: 0 0 220px;
  width: 220px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.overview-thumb {
  position: relative;
  width: 100%;
  height: 165px;
  padding: 0;
  border: 1px solid #edf1f7;
  border-radius: 4px;
  overflow: hidden;
  background: #f5f8fb;
  cursor: zoom-in;
  display: block;
}

.overview-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.thumb-caption {
  position: absolute;
  left: 6px;
  bottom: 6px;
  background: rgba(15, 42, 74, 0.72);
  color: #ffffff;
  font-size: 11px;
  line-height: 1.2;
  padding: 2px 6px;
  border-radius: 2px;
  max-width: calc(100% - 12px);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.thumb-zoom-hint {
  position: absolute;
  right: 6px;
  top: 6px;
  background: rgba(29, 117, 229, 0.85);
  color: #ffffff;
  font-size: 11px;
  padding: 2px 6px;
  border-radius: 2px;
  opacity: 0;
  transition: opacity 0.16s ease;
}

.overview-thumb:hover .thumb-zoom-hint,
.overview-thumb:focus-visible .thumb-zoom-hint {
  opacity: 1;
}

.thumb-strip {
  display: flex;
  align-items: center;
  gap: 6px;
  overflow-x: auto;
  overflow-y: hidden;
  padding-bottom: 2px;
}

.thumb-mini {
  position: relative;
  flex: 0 0 68px;
  width: 68px;
  height: 46px;
  padding: 0;
  border: 1.5px solid #e2e8f0;
  border-radius: 3px;
  overflow: hidden;
  background: #f5f8fb;
  cursor: pointer;
}

.thumb-mini.active {
  border-color: #1d75e5;
}

.thumb-mini img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.mini-label {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(15, 42, 74, 0.68);
  color: #ffffff;
  font-size: 10px;
  line-height: 1.3;
  text-align: center;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* Lightbox Zoom Modal */
.zoom-backdrop {
  position: fixed;
  inset: 0;
  z-index: 1200;
  background: rgba(10, 26, 48, 0.78);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}

.zoom-panel {
  width: min(860px, 100%);
  max-height: 92vh;
  background: #ffffff;
  border-radius: 5px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  box-shadow: 0 18px 48px rgba(0, 0, 0, 0.35);
}

.zoom-head {
  padding: 12px 16px;
  border-bottom: 1px solid #e5ebf3;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.zoom-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2937;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.zoom-close {
  border: none;
  background: transparent;
  color: #64748b;
  font-size: 24px;
  line-height: 1;
  cursor: pointer;
  width: 30px;
  height: 30px;
}

.zoom-close:hover {
  color: #1f2937;
}

.zoom-body {
  position: relative;
  background: #f1f5f9;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 300px;
  max-height: 70vh;
  padding: 16px;
}

.zoom-img {
  max-width: 100%;
  max-height: 64vh;
  object-fit: contain;
  border-radius: 3px;
}

.zoom-nav {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 36px;
  height: 36px;
  border: none;
  border-radius: 50%;
  background: rgba(15, 42, 74, 0.55);
  color: #ffffff;
  font-size: 24px;
  line-height: 1;
  cursor: pointer;
}

.zoom-nav:hover {
  background: #1d75e5;
}

.zoom-nav.prev {
  left: 12px;
}

.zoom-nav.next {
  right: 12px;
}

.zoom-foot {
  padding: 10px 16px;
  border-top: 1px solid #e5ebf3;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 12px;
  color: #64748b;
}

@media (max-width: 720px) {
  .overview-gallery {
    flex: none;
    width: 100%;
  }
  .overview-thumb {
    height: 190px;
  }
}

.overview-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.detail-title {
  margin: 0 0 10px;
  font-size: 20px;
  font-weight: 700;
  color: #1f2937;
  line-height: 1.3;
}

.overview-meta {
  margin: 0;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 5px 16px;
  font-size: 13px;
  line-height: 1.6;
}

.overview-meta > div {
  display: flex;
  align-items: baseline;
  min-width: 0;
}

.overview-meta dt {
  color: #6b7280;
  flex-shrink: 0;
}

.overview-meta dd {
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

.overview-rating {
  margin-top: auto;
  padding-top: 12px;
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

.overview-side {
  flex: 0 0 132px;
  padding-left: 16px;
  border-left: 1px solid #f0f3f7;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  align-items: flex-end;
}

.ov-stats {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 13px;
  color: #6b7280;
  align-items: flex-end;
}

.ov-stat-line {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  white-space: nowrap;
}

.ov-book-btn {
  width: 112px;
  height: 36px;
  padding: 0 10px;
  font-size: 14px;
  border-radius: 3px;
  background: #1d75e5;
  border: 1px solid #1d75e5;
  color: #ffffff;
  white-space: nowrap;
}

/* 4 Tabs */
.tabs-panel {
  overflow: hidden;
}

.tab-bar {
  display: flex;
  align-items: center;
  border-bottom: 1px solid #e5ebf3;
  padding: 0 22px;
  gap: 44px;
  overflow-x: auto;
}

.tab-btn {
  position: relative;
  height: 50px;
  border: none;
  background: transparent;
  font-size: 15px;
  color: #374151;
  cursor: pointer;
  white-space: nowrap;
  padding: 0 4px;
}

.tab-btn:hover {
  color: #1d75e5;
}

.tab-btn.active {
  color: #1d75e5;
  font-weight: 600;
}

.tab-btn.active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 2px;
  background: #1d75e5;
}

.tab-count {
  font-size: 13px;
  color: #6b7280;
}

.tab-body {
  padding: 22px;
}

.info-group {
  margin-bottom: 24px;
}

.info-group:last-child {
  margin-bottom: 0;
}

.group-title {
  margin: 0 0 14px;
  padding-bottom: 10px;
  border-bottom: 1px solid #edf1f7;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 700;
  color: #1f2937;
}

.group-dot {
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: #1d75e5;
  display: inline-block;
  position: relative;
}

.group-dot::after {
  content: '';
  position: absolute;
  left: 4px;
  top: 4px;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #ffffff;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px 20px;
  font-size: 14px;
}

.info-item {
  display: flex;
  align-items: baseline;
  min-width: 0;
}

.info-full {
  grid-column: 1 / -1;
}

.info-label {
  color: #6b7280;
  flex-shrink: 0;
}

.info-val {
  color: #1f2937;
}

.detail-desc {
  margin: 0 0 14px;
  font-size: 14px;
  line-height: 1.75;
  color: #374151;
  white-space: pre-line;
}

.specs-table-wrap {
  border: 1px solid #e5ebf3;
  border-radius: 3px;
  overflow: hidden;
}

.specs-table th {
  width: 180px;
  background: #f8fafc;
}

/* Location Tab */
.loc-summary {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 16px;
  background: #f8fbff;
  border: 1px solid #d9e8fc;
  border-radius: 4px;
  margin-bottom: 16px;
}

.loc-icon-wrap {
  width: 38px;
  height: 38px;
  border-radius: 4px;
  background: #1d75e5;
  color: #ffffff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.loc-text {
  flex: 1;
  min-width: 0;
}

.loc-title {
  font-size: 15px;
  font-weight: 700;
  color: #1f2937;
}

.loc-address {
  font-size: 13px;
  color: #4b5563;
  margin-top: 2px;
}

.campus-map-box {
  border: 1px solid #e5ebf3;
  border-radius: 4px;
  overflow: hidden;
  background: #f2f6fb;
}

.campus-map-svg {
  width: 100%;
  height: auto;
  display: block;
}

.loc-note {
  margin: 12px 0 0;
  font-size: 13px;
  color: #6b7280;
}

/* Ratings Tab */
.rating-overview-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 14px 18px;
  background: #f8fafc;
  border: 1px solid #edf1f7;
  border-radius: 4px;
  margin-bottom: 16px;
}

.rating-big {
  font-size: 32px;
  font-weight: 700;
  color: #d97706;
}

.rating-meta {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.rating-count-text {
  font-size: 13px;
  color: #6b7280;
}

.rating-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.rating-item {
  padding-bottom: 14px;
  border-bottom: 1px solid #edf1f7;
}

.rating-item:last-child {
  padding-bottom: 0;
  border-bottom: none;
}

.rating-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.rating-user {
  font-weight: 600;
  color: #1f2937;
}

.rating-time {
  margin-left: auto;
  font-size: 12px;
  color: #9ca3af;
}

.rating-comment {
  margin: 6px 0 0;
  font-size: 14px;
  color: #374151;
}

/* Booking Tab */
.booking-pane {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.booking-pane .group-title {
  margin-bottom: 0;
}

.booking-form-box {
  padding-top: 12px;
  border-top: 1px solid #edf1f7;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.booking-submit-row {
  display: flex;
  justify-content: flex-end;
}

.submit-action-btn {
  min-width: 220px;
  border-radius: 3px;
}

.full-info {
  width: 100%;
}

/* Right 260px Sidebar */
.side-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.side-tabs {
  display: flex;
  border-bottom: 1px solid #edf1f7;
  padding: 0 12px;
}

.side-tab {
  flex: 1;
  height: 44px;
  border: none;
  background: transparent;
  font-size: 14px;
  color: #4b5563;
  cursor: pointer;
  position: relative;
}

.side-tab.active {
  color: #1d75e5;
  font-weight: 600;
}

.side-tab.active::after {
  content: '';
  position: absolute;
  left: 20%;
  right: 20%;
  bottom: 0;
  height: 2px;
  background: #1d75e5;
}

.side-card-body {
  padding: 14px 16px;
}

.side-empty {
  margin: 12px 0;
  text-align: center;
  font-size: 13px;
  color: #9ca3af;
}

.side-news-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.side-news-link {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.side-news-title {
  font-size: 13px;
  color: #374151;
  line-height: 1.45;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.side-news-link:hover .side-news-title {
  color: #1d75e5;
}

.side-news-date {
  font-size: 12px;
  color: #9ca3af;
}

.side-help-list {
  margin: 0;
  padding-left: 16px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 12px;
  color: #4b5563;
  line-height: 1.5;
}

.side-help-list strong {
  display: block;
  color: #1f2937;
}

.side-rank-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.side-rank-link {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: #374151;
}

.side-rank-link:hover .rank-name {
  color: #1d75e5;
}

.rank-badge {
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

.rank-badge.top {
  background: #1d75e5;
  color: #ffffff;
}

.rank-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-meta {
  flex-shrink: 0;
  font-size: 12px;
  color: #9ca3af;
}

@media (max-width: 1024px) {
  .detail-layout {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .detail-container {
    padding: 0 12px;
  }

  .breadcrumb {
    height: 36px;
    font-size: 12px;
  }

  .overview-card {
    flex-direction: column;
    padding: 14px;
    gap: 12px;
  }

  .overview-thumb {
    width: 100%;
    height: 170px;
    flex: none;
  }

  .detail-title {
    font-size: 18px;
  }

  .overview-meta {
    grid-template-columns: 1fr;
    gap: 3px;
  }

  .overview-side {
    flex: none;
    flex-direction: row;
    align-items: center;
    padding-left: 0;
    padding-top: 10px;
    border-left: none;
    border-top: 1px solid #f0f3f7;
    width: 100%;
  }

  .ov-stats {
    flex-direction: row;
    gap: 12px;
    font-size: 12px;
  }

  .tab-bar {
    padding: 0 12px;
    gap: 8px;
    justify-content: space-between;
    scrollbar-width: none;
  }

  .tab-bar::-webkit-scrollbar {
    display: none;
  }

  .tab-btn {
    height: 44px;
    font-size: 13px;
    padding: 0 2px;
  }

  .tab-body {
    padding: 14px;
  }

  .info-grid {
    grid-template-columns: 1fr;
    gap: 10px;
  }

  .loc-summary {
    flex-direction: column;
    align-items: flex-start;
  }

  .booking-submit-row {
    justify-content: stretch;
  }

  .submit-action-btn {
    width: 100%;
  }
}
</style>
