<template>
  <div>
    <section class="page-header">
      <div class="container page-header-inner">
        <div>
          <h1 class="page-title">个人工作台</h1>
          <p class="page-subtitle">
            欢迎，{{ auth.state.user?.name || auth.state.user?.username }}（普通用户）· 查看预约进度、评价已完成服务并提交建议
          </p>
        </div>
        <RouterLink to="/instruments" class="btn btn-primary">预约新仪器</RouterLink>
      </div>
    </section>

    <section class="container workspace-section">
      <!-- KPIs -->
      <div class="kpi-grid">
        <div class="kpi-card">
          <div>
            <div class="kpi-label">全部预约</div>
            <div class="kpi-value">{{ bookings.length }}</div>
          </div>
          <div class="kpi-icon"><Calendar :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">待审批</div>
            <div class="kpi-value">{{ countByStatus('PENDING') }}</div>
          </div>
          <div class="kpi-icon"><Clock :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">已通过待上机</div>
            <div class="kpi-value">{{ countByStatus('APPROVED') }}</div>
          </div>
          <div class="kpi-icon"><CheckCircle2 :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">已完成</div>
            <div class="kpi-value">{{ countByStatus('COMPLETED') }}</div>
          </div>
          <div class="kpi-icon"><Star :size="20" /></div>
        </div>
      </div>

      <!-- Tabs -->
      <div class="card workspace-card">
        <div class="tabs">
          <button
            type="button"
            class="tab-btn"
            :class="{ active: activeTab === 'bookings' }"
            @click="activeTab = 'bookings'"
          >
            <span>我的预约</span>
            <span class="tab-count">{{ bookings.length }}</span>
          </button>
          <button
            type="button"
            class="tab-btn"
            :class="{ active: activeTab === 'feedback' }"
            @click="activeTab = 'feedback'"
          >
            <span>意见建议</span>
            <span class="tab-count">{{ feedbackList.length }}</span>
          </button>
        </div>

        <!-- Bookings Tab -->
        <div v-if="activeTab === 'bookings'" class="tab-panel">
          <div class="toolbar">
            <div class="status-filters">
              <button
                v-for="opt in statusFilterOptions"
                :key="opt.value"
                type="button"
                class="filter-pill"
                :class="{ active: bookingFilter === opt.value }"
                @click="bookingFilter = opt.value"
              >
                {{ opt.label }}
              </button>
            </div>
            <button type="button" class="btn btn-secondary btn-sm" @click="loadBookings">刷新列表</button>
          </div>

          <LoadingState v-if="bookingsLoading" text="正在加载预约记录..." />
          <div v-else-if="bookingsError" class="alert alert-error">
            <AlertCircle :size="17" />
            <span>{{ bookingsError }}</span>
          </div>
          <EmptyState
            v-else-if="filteredBookings.length === 0"
            title="暂无预约记录"
            description="前往仪器预约大厅选择设备与空闲时段提交预约。"
          >
            <template #action>
              <RouterLink to="/instruments" class="btn btn-primary btn-sm">去浏览仪器</RouterLink>
            </template>
          </EmptyState>
          <div v-else class="table-wrap">
            <table class="data-table">
              <thead>
                <tr>
                  <th>仪器名称</th>
                  <th>管理单位</th>
                  <th>预约时段</th>
                  <th>实验用途</th>
                  <th>状态 / 备注</th>
                  <th>操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="b in filteredBookings" :key="b.id">
                  <td>
                    <RouterLink :to="`/instruments/${b.instrumentId}`" class="table-link">
                      {{ b.instrumentName }}
                    </RouterLink>
                  </td>
                  <td>{{ b.unitName || '—' }}</td>
                  <td class="tabular nowrap">
                    <div>{{ b.date }}</div>
                    <div class="sub-cell">{{ b.start }}–{{ b.end }}</div>
                  </td>
                  <td class="purpose-cell">{{ b.purpose }}</td>
                  <td>
                    <StatusBadge
                      :label="BOOKING_STATUS_MAP[b.status]?.label || b.status"
                      :tone="BOOKING_STATUS_MAP[b.status]?.tone || 'neutral'"
                    />
                    <div v-if="b.status === 'REJECTED' && b.reason" class="reason-text">
                      驳回原因：{{ b.reason }}
                    </div>
                  </td>
                  <td>
                    <div class="table-actions">
                      <button
                        v-if="b.status === 'PENDING'"
                        type="button"
                        class="btn btn-danger-outline btn-sm"
                        :disabled="cancellingId === b.id"
                        @click="cancelBooking(b)"
                      >
                        {{ cancellingId === b.id ? '取消中...' : '取消预约' }}
                      </button>
                      <button
                        v-if="b.status === 'COMPLETED' && !b.reviewed"
                        type="button"
                        class="btn btn-primary btn-sm"
                        @click="openRatingModal(b)"
                      >
                        评价服务
                      </button>
                      <span v-else-if="b.status === 'COMPLETED' && b.reviewed" class="done-tag">已评价</span>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>

        <!-- Feedback Tab -->
        <div v-if="activeTab === 'feedback'" class="tab-panel">
          <form class="feedback-form" @submit.prevent="submitFeedback">
            <div class="field">
              <label class="field-label" for="user-fb">提交意见或建议</label>
              <textarea
                id="user-fb"
                v-model="feedbackContent"
                class="textarea"
                maxlength="2000"
                placeholder="请描述您在使用预约平台或上机服务过程中的意见、建议或问题"
                required
              ></textarea>
            </div>
            <div v-if="feedbackSubmitError" class="alert alert-error">
              <AlertCircle :size="16" />
              <span>{{ feedbackSubmitError }}</span>
            </div>
            <div>
              <button type="submit" class="btn btn-primary" :disabled="feedbackSubmitting">
                {{ feedbackSubmitting ? '正在提交...' : '提交建议' }}
              </button>
            </div>
          </form>

          <div class="divider"></div>

          <h3 class="sub-heading">我的建议记录</h3>
          <LoadingState v-if="feedbackLoading" text="正在加载建议记录..." />
          <div v-else-if="feedbackError" class="alert alert-error">
            <AlertCircle :size="16" />
            <span>{{ feedbackError }}</span>
          </div>
          <EmptyState v-else-if="feedbackList.length === 0" title="暂未提交过意见建议" />
          <div v-else class="feedback-list">
            <div v-for="item in feedbackList" :key="item.id" class="feedback-item">
              <div class="feedback-head">
                <span class="tabular muted">{{ formatDateTime(item.createdAt) }}</span>
                <StatusBadge
                  :label="item.reply ? '已回复' : '待处理'"
                  :tone="item.reply ? 'success' : 'info'"
                />
              </div>
              <p class="feedback-body">{{ item.content }}</p>
              <div v-if="item.reply" class="feedback-reply">
                <strong>主管部门回复：</strong>{{ item.reply }}
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- Rating Modal -->
    <ModalDialog :open="ratingModalOpen" title="服务评分与评价" size="sm" @close="closeRatingModal">
      <div v-if="ratingTarget" class="rating-modal-body">
        <p class="modal-target">
          评价仪器：<strong>{{ ratingTarget.instrumentName }}</strong>（{{ ratingTarget.date }} {{ ratingTarget.start }}–{{ ratingTarget.end }}）
        </p>

        <div class="field">
          <span class="field-label">服务评分（1–5 星）</span>
          <div class="star-picker">
            <button
              v-for="n in 5"
              :key="n"
              type="button"
              class="star-btn"
              :aria-label="`${n} 星`"
              @click="ratingScore = n"
            >
              <Star :size="26" :class="n <= ratingScore ? 'star-active' : 'star-idle'" />
            </button>
            <span class="star-label">{{ ratingScore }} 分</span>
          </div>
        </div>

        <div class="field">
          <label class="field-label" for="rating-comment">评价内容</label>
          <textarea
            id="rating-comment"
            v-model="ratingComment"
            class="textarea"
            maxlength="500"
            placeholder="欢迎分享设备状态、响应速度及实验体验"
          ></textarea>
        </div>

        <div v-if="ratingError" class="alert alert-error">
          <AlertCircle :size="16" />
          <span>{{ ratingError }}</span>
        </div>
      </div>

      <template #footer>
        <button type="button" class="btn btn-secondary" @click="closeRatingModal">取消</button>
        <button type="button" class="btn btn-primary" :disabled="ratingSubmitting" @click="submitRating">
          {{ ratingSubmitting ? '提交中...' : '提交评价' }}
        </button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { Calendar, Clock, CheckCircle2, Star, AlertCircle } from 'lucide-vue-next'
import { bookingApi, feedbackApi } from '@/api/services'
import { BOOKING_STATUS_MAP } from '@/constants/domain'
import { useAuth } from '@/stores/auth'
import { useToast } from '@/stores/toast'
import { formatDateTime } from '@/utils/format'
import StatusBadge from '@/components/StatusBadge.vue'
import LoadingState from '@/components/LoadingState.vue'
import EmptyState from '@/components/EmptyState.vue'
import ModalDialog from '@/components/ModalDialog.vue'

const auth = useAuth()
const toast = useToast()

const activeTab = ref('bookings')
const bookingFilter = ref('ALL')

const bookings = ref([])
const bookingsLoading = ref(true)
const bookingsError = ref('')
const cancellingId = ref(null)

const feedbackList = ref([])
const feedbackLoading = ref(true)
const feedbackError = ref('')
const feedbackContent = ref('')
const feedbackSubmitting = ref(false)
const feedbackSubmitError = ref('')

const ratingModalOpen = ref(false)
const ratingTarget = ref(null)
const ratingScore = ref(5)
const ratingComment = ref('')
const ratingSubmitting = ref(false)
const ratingError = ref('')

const statusFilterOptions = [
  { value: 'ALL', label: '全部' },
  { value: 'PENDING', label: '待审批' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'CANCELLED', label: '已取消' }
]

const filteredBookings = computed(() => {
  if (bookingFilter.value === 'ALL') return bookings.value
  return bookings.value.filter((b) => b.status === bookingFilter.value)
})

function countByStatus(status) {
  return bookings.value.filter((b) => b.status === status).length
}

async function loadBookings() {
  bookingsLoading.value = true
  bookingsError.value = ''
  try {
    const data = await bookingApi.list()
    bookings.value = Array.isArray(data) ? data : []
  } catch (err) {
    bookingsError.value = err.message
  } finally {
    bookingsLoading.value = false
  }
}

async function loadFeedback() {
  feedbackLoading.value = true
  feedbackError.value = ''
  try {
    const data = await feedbackApi.list()
    feedbackList.value = Array.isArray(data) ? data : []
  } catch (err) {
    feedbackError.value = err.message
  } finally {
    feedbackLoading.value = false
  }
}

async function cancelBooking(booking) {
  if (!window.confirm(`确定取消 ${booking.date} ${booking.start} 的「${booking.instrumentName}」预约吗？`)) return
  cancellingId.value = booking.id
  try {
    await bookingApi.cancel(booking.id)
    toast.success('预约已取消，时段已释放')
    await loadBookings()
  } catch (err) {
    toast.error(err.message)
  } finally {
    cancellingId.value = null
  }
}

function openRatingModal(booking) {
  ratingTarget.value = booking
  ratingScore.value = 5
  ratingComment.value = ''
  ratingError.value = ''
  ratingModalOpen.value = true
}

function closeRatingModal() {
  ratingModalOpen.value = false
  ratingTarget.value = null
}

async function submitRating() {
  if (!ratingTarget.value) return
  ratingError.value = ''
  ratingSubmitting.value = true
  try {
    await bookingApi.rate(ratingTarget.value.id, {
      score: ratingScore.value,
      comment: ratingComment.value.trim()
    })
    toast.success('感谢您的评分与反馈')
    closeRatingModal()
    await loadBookings()
  } catch (err) {
    ratingError.value = err.message
  } finally {
    ratingSubmitting.value = false
  }
}

async function submitFeedback() {
  feedbackSubmitError.value = ''
  if (!feedbackContent.value.trim()) {
    feedbackSubmitError.value = '请填写意见或建议内容'
    return
  }
  feedbackSubmitting.value = true
  try {
    await feedbackApi.create({ content: feedbackContent.value.trim() })
    toast.success('意见建议已提交')
    feedbackContent.value = ''
    await loadFeedback()
  } catch (err) {
    feedbackSubmitError.value = err.message
  } finally {
    feedbackSubmitting.value = false
  }
}

onMounted(() => {
  loadBookings()
  loadFeedback()
})
</script>

<style scoped>
.workspace-section {
  padding-top: 24px;
  padding-bottom: 52px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.workspace-card {
  overflow: hidden;
}

.tab-panel {
  padding: 20px 22px;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.status-filters {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.filter-pill {
  border: 1px solid var(--border);
  background: var(--surface);
  color: var(--text-body);
  padding: 4px 12px;
  border-radius: 999px;
  font-size: 13px;
  cursor: pointer;
}

.filter-pill.active {
  background: var(--brand-sky);
  border-color: var(--brand-border-blue);
  color: var(--brand-primary);
  font-weight: 600;
}

.table-link {
  color: var(--brand-primary);
  font-weight: 600;
}

.table-link:hover {
  text-decoration: underline;
}

.nowrap {
  white-space: nowrap;
}

.sub-cell {
  font-size: 12px;
  color: var(--text-muted);
}

.purpose-cell {
  max-width: 240px;
  word-break: break-word;
}

.reason-text {
  margin-top: 4px;
  font-size: 12px;
  color: var(--danger);
  max-width: 220px;
}

.done-tag {
  font-size: 12px;
  color: var(--text-muted);
}

.feedback-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-width: 680px;
}

.divider {
  height: 1px;
  background: var(--border);
  margin: 24px 0;
}

.sub-heading {
  margin: 0 0 14px;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-main);
}

.feedback-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.feedback-item {
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  padding: 14px 16px;
  background: #fbfcfe;
}

.feedback-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.muted {
  font-size: 12px;
  color: var(--text-muted);
}

.feedback-body {
  margin: 8px 0 0;
  color: var(--text-main);
  font-size: 14px;
}

.feedback-reply {
  margin-top: 10px;
  padding: 10px 12px;
  background: var(--brand-sky);
  border-radius: var(--radius-sm);
  font-size: 13px;
  color: var(--brand-navy);
}

.rating-modal-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.modal-target {
  margin: 0;
  font-size: 14px;
  color: var(--text-body);
}

.star-picker {
  display: flex;
  align-items: center;
  gap: 6px;
}

.star-btn {
  border: none;
  background: transparent;
  padding: 2px;
  cursor: pointer;
  display: flex;
}

.star-active {
  color: #d97706;
  fill: #f59e0b;
}

.star-idle {
  color: #cbd5e1;
}

.star-label {
  margin-left: 6px;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-main);
}
</style>
