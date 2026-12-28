<template>
  <div>
    <section class="page-header">
      <div class="container page-header-inner">
        <div>
          <h1 class="page-title">主管工作台</h1>
          <p class="page-subtitle">全平台运行统计、仪器审核、账号启停、通知公告发布与意见处理</p>
        </div>
        <button type="button" class="btn btn-secondary" @click="refreshAll">
          <RefreshCw :size="15" />
          <span>刷新全平台数据</span>
        </button>
      </div>
    </section>

    <section class="container workspace-section">
      <!-- KPIs -->
      <div class="kpi-grid">
        <div class="kpi-card">
          <div>
            <div class="kpi-label">开放共享仪器</div>
            <div class="kpi-value">{{ stats.instrumentCount }}</div>
          </div>
          <div class="kpi-icon"><Microscope :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">入驻管理单位</div>
            <div class="kpi-value">{{ stats.unitCount }}</div>
          </div>
          <div class="kpi-icon"><Building2 :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">累计预约申请</div>
            <div class="kpi-value">{{ stats.bookingCount }}</div>
          </div>
          <div class="kpi-icon"><CalendarCheck2 :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">已完成测试</div>
            <div class="kpi-value">{{ stats.completedCount }}</div>
          </div>
          <div class="kpi-icon"><CheckCircle2 :size="20" /></div>
        </div>
      </div>

      <div class="card workspace-card">
        <div class="tabs">
          <button
            type="button"
            class="tab-btn"
            :class="{ active: activeTab === 'overview' }"
            @click="activeTab = 'overview'"
          >
            <span>数据统计</span>
          </button>
          <button
            type="button"
            class="tab-btn"
            :class="{ active: activeTab === 'review' }"
            @click="activeTab = 'review'"
          >
            <span>仪器审核</span>
            <span class="tab-count">{{ pendingInstrumentCount }}</span>
          </button>
          <button
            type="button"
            class="tab-btn"
            :class="{ active: activeTab === 'users' }"
            @click="activeTab = 'users'"
          >
            <span>账号管理</span>
            <span class="tab-count">{{ users.length }}</span>
          </button>
          <button
            type="button"
            class="tab-btn"
            :class="{ active: activeTab === 'news' }"
            @click="activeTab = 'news'"
          >
            <span>通知公告</span>
            <span class="tab-count">{{ newsList.length }}</span>
          </button>
          <button
            type="button"
            class="tab-btn"
            :class="{ active: activeTab === 'feedback' }"
            @click="activeTab = 'feedback'"
          >
            <span>意见处理</span>
            <span class="tab-count">{{ unrepliedFeedbackCount }}</span>
          </button>
        </div>

        <!-- Overview Tab -->
        <div v-if="activeTab === 'overview'" class="tab-panel">
          <div class="stats-grid">
            <div class="sub-panel">
              <h3 class="sub-title">分类仪器分布</h3>
              <EmptyState v-if="!stats.categories?.length" title="暂无分类统计" />
              <div v-else class="bar-list">
                <div v-for="c in stats.categories" :key="c.name">
                  <div class="bar-item-head">
                    <span>{{ CATEGORY_MAP[c.name] || c.name }}</span>
                    <strong class="tabular">{{ c.count }} 台</strong>
                  </div>
                  <div class="bar-track">
                    <div class="bar-fill" :style="{ width: pct(c.count, maxCategoryCount) }"></div>
                  </div>
                </div>
              </div>
            </div>

            <div class="sub-panel">
              <h3 class="sub-title">热门预约仪器</h3>
              <EmptyState v-if="!stats.topInstruments?.length" title="暂无热度统计" />
              <div v-else class="bar-list">
                <div v-for="inst in stats.topInstruments" :key="inst.id">
                  <div class="bar-item-head">
                    <span>{{ inst.name }}</span>
                    <strong class="tabular">{{ inst.count }} 次</strong>
                  </div>
                  <div class="bar-track">
                    <div class="bar-fill" :style="{ width: pct(inst.count, maxTopCount) }"></div>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <div class="sub-panel" style="margin-top: 18px">
            <h3 class="sub-title">预约状态实时汇总（共 {{ bookings.length }} 条）</h3>
            <div class="mini-kpi-row">
              <div class="mini-kpi">
                <span>待审批</span>
                <strong class="tabular">{{ bookingCountBy('PENDING') }}</strong>
              </div>
              <div class="mini-kpi">
                <span>已通过</span>
                <strong class="tabular">{{ bookingCountBy('APPROVED') }}</strong>
              </div>
              <div class="mini-kpi">
                <span>已完成</span>
                <strong class="tabular">{{ bookingCountBy('COMPLETED') }}</strong>
              </div>
              <div class="mini-kpi">
                <span>已驳回</span>
                <strong class="tabular">{{ bookingCountBy('REJECTED') }}</strong>
              </div>
              <div class="mini-kpi">
                <span>已取消</span>
                <strong class="tabular">{{ bookingCountBy('CANCELLED') }}</strong>
              </div>
            </div>
          </div>
        </div>

        <!-- Instrument Review Tab -->
        <div v-if="activeTab === 'review'" ref="reviewSectionRef" class="tab-panel">
          <div class="toolbar">
            <div class="status-filters">
              <button
                v-for="opt in reviewFilters"
                :key="opt.value"
                type="button"
                class="filter-pill"
                :class="{ active: reviewFilter === opt.value }"
                @click="selectReviewFilter(opt.value)"
              >
                {{ opt.label }}
              </button>
            </div>
          </div>

          <LoadingState v-if="instrumentsLoading" text="正在加载仪器列表..." />
          <div v-else-if="instrumentsError" class="alert alert-error">
            <AlertCircle :size="17" />
            <span>{{ instrumentsError }}</span>
          </div>
          <EmptyState v-else-if="instruments.length === 0" title="当前筛选下无仪器记录" />
          <template v-else>
            <div class="table-wrap">
              <table class="data-table">
                <thead>
                  <tr>
                    <th>仪器名称 / 型号</th>
                    <th>所属单位</th>
                    <th>分类 / 校区</th>
                    <th>运行状态</th>
                    <th>审核状态</th>
                    <th>操作</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="inst in instruments" :key="inst.id">
                  <td>
                    <div class="strong-cell">{{ inst.name }}</div>
                    <div class="sub-cell">{{ inst.model }}</div>
                  </td>
                  <td>{{ inst.unitName }}</td>
                  <td>
                    <div>{{ CATEGORY_MAP[inst.category] || inst.category }}</div>
                    <div class="sub-cell">{{ inst.campus }} · {{ inst.location }}</div>
                  </td>
                  <td>
                    <StatusBadge
                      :label="INSTRUMENT_STATUS_MAP[inst.status]?.label || inst.status"
                      :tone="INSTRUMENT_STATUS_MAP[inst.status]?.tone || 'neutral'"
                    />
                  </td>
                  <td>
                    <StatusBadge
                      :label="REVIEW_STATUS_MAP[inst.reviewStatus]?.label || inst.reviewStatus"
                      :tone="REVIEW_STATUS_MAP[inst.reviewStatus]?.tone || 'neutral'"
                    />
                    <div v-if="inst.reviewStatus === 'REJECTED' && inst.reason" class="reason-text">
                      {{ inst.reason }}
                    </div>
                  </td>
                  <td>
                    <div class="table-actions">
                      <template v-if="inst.reviewStatus === 'PENDING'">
                        <button
                          type="button"
                          class="btn btn-success btn-sm"
                          @click="approveInstrument(inst)"
                        >
                          通过
                        </button>
                        <button
                          type="button"
                          class="btn btn-danger-outline btn-sm"
                          @click="openRejectInstrument(inst)"
                        >
                          驳回
                        </button>
                      </template>
                      <span v-else class="sub-cell">已审核</span>
                    </div>
                  </td>
                </tr>
                </tbody>
              </table>
            </div>
            <PaginationBar
              :page="instPage"
              :size="instSize"
              :total="instTotal"
              :total-pages="instTotalPages"
              :loading="instrumentsLoading"
              @update:page="onInstPageChange"
              @update:size="onInstSizeChange"
            />
          </template>
        </div>

        <!-- Users Tab -->
        <div v-if="activeTab === 'users'" class="tab-panel">
          <LoadingState v-if="usersLoading" text="正在加载账号列表..." />
          <div v-else-if="usersError" class="alert alert-error">
            <AlertCircle :size="17" />
            <span>{{ usersError }}</span>
          </div>
          <EmptyState v-else-if="users.length === 0" title="暂无用户数据" />
          <div v-else class="table-wrap">
            <table class="data-table">
              <thead>
                <tr>
                  <th>用户名</th>
                  <th>姓名</th>
                  <th>角色</th>
                  <th>所属单位</th>
                  <th>账号状态</th>
                  <th>操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="u in users" :key="u.id">
                  <td class="strong-cell">{{ u.username }}</td>
                  <td>{{ u.name }}</td>
                  <td>{{ ROLE_MAP[u.role]?.label || u.role }}</td>
                  <td>{{ u.unitName || '—' }}</td>
                  <td>
                    <StatusBadge
                      :label="u.enabled ? '已启用' : '已停用'"
                      :tone="u.enabled ? 'success' : 'danger'"
                    />
                  </td>
                  <td>
                    <button
                      v-if="u.role !== 'ADMIN'"
                      type="button"
                      class="btn btn-sm"
                      :class="u.enabled ? 'btn-danger-outline' : 'btn-success'"
                      @click="toggleUser(u)"
                    >
                      {{ u.enabled ? '停用账号' : '启用账号' }}
                    </button>
                    <span v-else class="sub-cell">管理员账号</span>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>

        <!-- News Tab -->
        <div v-if="activeTab === 'news'" class="tab-panel">
          <form class="news-form" @submit.prevent="publishNews">
            <div class="field">
              <label class="field-label" for="news-title">公告标题<span class="field-required">*</span></label>
              <input id="news-title" v-model="newsForm.title" type="text" class="input" maxlength="200" placeholder="例如：关于下周设备常规校准安排的通知" required />
            </div>
            <div class="field">
              <label class="field-label" for="news-content">公告正文<span class="field-required">*</span></label>
              <textarea id="news-content" v-model="newsForm.content" class="textarea" maxlength="4000" placeholder="请输入详细通知内容" required></textarea>
            </div>
            <div v-if="newsError" class="alert alert-error">
              <AlertCircle :size="16" />
              <span>{{ newsError }}</span>
            </div>
            <div>
              <button type="submit" class="btn btn-primary" :disabled="newsSubmitting">
                {{ newsSubmitting ? '发布中...' : '发布公告' }}
              </button>
            </div>
          </form>

          <div class="divider"></div>
          <h3 class="sub-title">已发布公告（{{ newsList.length }}）</h3>
          <EmptyState v-if="newsList.length === 0" title="暂未发布公告" />
          <div v-else class="news-manage-list">
            <div v-for="n in newsList" :key="n.id" class="news-manage-item">
              <div class="news-manage-head">
                <strong>{{ n.title }}</strong>
                <span class="tabular sub-cell">{{ formatDateTime(n.createdAt) }}</span>
              </div>
              <p>{{ n.content }}</p>
            </div>
          </div>
        </div>

        <!-- Feedback Tab -->
        <div v-if="activeTab === 'feedback'" class="tab-panel">
          <LoadingState v-if="feedbackLoading" text="正在加载意见反馈..." />
          <EmptyState v-else-if="feedbackList.length === 0" title="暂无待处理的意见建议" />
          <div v-else class="feedback-list">
            <div v-for="item in feedbackList" :key="item.id" class="feedback-item">
              <div class="feedback-head">
                <div>
                  <strong>{{ item.userName }}</strong>
                  <span class="tabular sub-cell" style="margin-left: 10px">{{ formatDateTime(item.createdAt) }}</span>
                </div>
                <StatusBadge
                  :label="item.reply ? '已回复' : '待回复'"
                  :tone="item.reply ? 'success' : 'info'"
                />
              </div>
              <p class="feedback-body">{{ item.content }}</p>
              <div v-if="item.reply" class="feedback-reply">
                <strong>已回复：</strong>{{ item.reply }}
              </div>
              <div v-else style="margin-top: 10px">
                <button type="button" class="btn btn-primary btn-sm" @click="openReplyModal(item)">
                  回复建议
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- Reject Instrument Modal -->
    <ModalDialog :open="rejectOpen" title="驳回仪器审核" size="sm" @close="rejectOpen = false">
      <div class="field">
        <label class="field-label" for="inst-reject-reason">
          驳回原因<span class="field-required">*</span>
        </label>
        <textarea
          id="inst-reject-reason"
          v-model="rejectReason"
          class="textarea"
          maxlength="500"
          placeholder="请说明需补充的技术参数或资料"
        ></textarea>
      </div>
      <div v-if="rejectError" class="alert alert-error" style="margin-top: 12px">
        <AlertCircle :size="16" />
        <span>{{ rejectError }}</span>
      </div>
      <template #footer>
        <button type="button" class="btn btn-secondary" @click="rejectOpen = false">取消</button>
        <button type="button" class="btn btn-danger" :disabled="rejectSaving" @click="confirmRejectInstrument">
          {{ rejectSaving ? '处理中...' : '确认驳回' }}
        </button>
      </template>
    </ModalDialog>

    <!-- Reply Feedback Modal -->
    <ModalDialog :open="replyOpen" title="回复意见建议" size="sm" @close="replyOpen = false">
      <div v-if="replyTarget" class="field">
        <p class="sub-cell" style="margin: 0 0 6px">来自 {{ replyTarget.userName }}：{{ replyTarget.content }}</p>
        <label class="field-label" for="reply-text">
          回复内容<span class="field-required">*</span>
        </label>
        <textarea id="reply-text" v-model="replyText" class="textarea" maxlength="2000" placeholder="请输入处理意见或答复"></textarea>
      </div>
      <div v-if="replyError" class="alert alert-error" style="margin-top: 12px">
        <AlertCircle :size="16" />
        <span>{{ replyError }}</span>
      </div>
      <template #footer>
        <button type="button" class="btn btn-secondary" @click="replyOpen = false">取消</button>
        <button type="button" class="btn btn-primary" :disabled="replySaving" @click="confirmReply">
          {{ replySaving ? '提交中...' : '发送回复' }}
        </button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, nextTick } from 'vue'
import {
  RefreshCw,
  Microscope,
  Building2,
  CalendarCheck2,
  CheckCircle2,
  AlertCircle
} from 'lucide-vue-next'
import { statsApi, instrumentApi, bookingApi, userApi, newsApi, feedbackApi } from '@/api/services'
import { DEFAULT_PAGE_SIZE, normalizePage, normalizePageSize } from '@/utils/pagination'
import PaginationBar from '@/components/PaginationBar.vue'
import {
  CATEGORY_MAP,
  INSTRUMENT_STATUS_MAP,
  REVIEW_STATUS_MAP,
  ROLE_MAP
} from '@/constants/domain'
import { useToast } from '@/stores/toast'
import { formatDateTime } from '@/utils/format'
import StatusBadge from '@/components/StatusBadge.vue'
import LoadingState from '@/components/LoadingState.vue'
import EmptyState from '@/components/EmptyState.vue'
import ModalDialog from '@/components/ModalDialog.vue'

const toast = useToast()

const activeTab = ref('overview')
const reviewFilter = ref('PENDING')

const stats = ref({
  instrumentCount: 0,
  unitCount: 0,
  bookingCount: 0,
  completedCount: 0,
  categories: [],
  topInstruments: []
})

const reviewSectionRef = ref(null)
const instruments = ref([])
const instrumentsLoading = ref(true)
const instrumentsError = ref('')
const instPage = ref(1)
const instSize = ref(DEFAULT_PAGE_SIZE)
const instTotal = ref(0)
const instTotalPages = ref(0)
const pendingInstrumentCount = ref(0)
let instReqSeq = 0

const bookings = ref([])

const users = ref([])
const usersLoading = ref(true)
const usersError = ref('')

const newsList = ref([])
const newsForm = reactive({ title: '', content: '' })
const newsSubmitting = ref(false)
const newsError = ref('')

const feedbackList = ref([])
const feedbackLoading = ref(true)

const rejectOpen = ref(false)
const rejectTarget = ref(null)
const rejectReason = ref('')
const rejectError = ref('')
const rejectSaving = ref(false)

const replyOpen = ref(false)
const replyTarget = ref(null)
const replyText = ref('')
const replyError = ref('')
const replySaving = ref(false)

const reviewFilters = [
  { value: 'PENDING', label: '待审核' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'ALL', label: '全部' }
]

const unrepliedFeedbackCount = computed(() => feedbackList.value.filter((f) => !f.reply).length)

const maxCategoryCount = computed(() =>
  Math.max(1, ...(stats.value.categories || []).map((c) => c.count || 0))
)
const maxTopCount = computed(() =>
  Math.max(1, ...(stats.value.topInstruments || []).map((c) => c.count || 0))
)

function pct(val, max) {
  return `${Math.max(4, Math.round(((val || 0) / max) * 100))}%`
}

function bookingCountBy(status) {
  return bookings.value.filter((b) => b.status === status).length
}

async function approveInstrument(inst) {
  try {
    await instrumentApi.review(inst.id, { approved: true, reason: '' })
    toast.success(`已通过「${inst.name}」的审核`)
    await Promise.all([loadInstruments(), loadStats()])
  } catch (err) {
    toast.error(err.message)
  }
}

function openRejectInstrument(inst) {
  rejectTarget.value = inst
  rejectReason.value = ''
  rejectError.value = ''
  rejectOpen.value = true
}

async function confirmRejectInstrument() {
  if (!rejectTarget.value) return
  if (!rejectReason.value.trim()) {
    rejectError.value = '驳回审核必须填写理由'
    return
  }
  rejectSaving.value = true
  rejectError.value = ''
  try {
    await instrumentApi.review(rejectTarget.value.id, {
      approved: false,
      reason: rejectReason.value.trim()
    })
    toast.success('已驳回该仪器审核')
    rejectOpen.value = false
    await Promise.all([loadInstruments(), loadStats()])
  } catch (err) {
    rejectError.value = err.message
  } finally {
    rejectSaving.value = false
  }
}

async function toggleUser(user) {
  const next = !user.enabled
  try {
    await userApi.setEnabled(user.id, next)
    toast.success(next ? `已启用账号 ${user.username}` : `已停用账号 ${user.username}`)
    await loadUsers()
  } catch (err) {
    toast.error(err.message)
  }
}

async function publishNews() {
  newsError.value = ''
  if (!newsForm.title.trim() || !newsForm.content.trim()) {
    newsError.value = '请填写公告标题和正文'
    return
  }
  newsSubmitting.value = true
  try {
    await newsApi.create({ title: newsForm.title.trim(), content: newsForm.content.trim() })
    toast.success('公告已发布')
    newsForm.title = ''
    newsForm.content = ''
    await loadNews()
  } catch (err) {
    newsError.value = err.message
  } finally {
    newsSubmitting.value = false
  }
}

function openReplyModal(item) {
  replyTarget.value = item
  replyText.value = ''
  replyError.value = ''
  replyOpen.value = true
}

async function confirmReply() {
  if (!replyTarget.value) return
  if (!replyText.value.trim()) {
    replyError.value = '请填写回复内容'
    return
  }
  replySaving.value = true
  replyError.value = ''
  try {
    await feedbackApi.reply(replyTarget.value.id, { reply: replyText.value.trim() })
    toast.success('回复已发送')
    replyOpen.value = false
    await loadFeedback()
  } catch (err) {
    replyError.value = err.message
  } finally {
    replySaving.value = false
  }
}

async function loadStats() {
  try {
    const data = await statsApi.get()
    if (data) stats.value = data
  } catch {
    // keep defaults
  }
}

function selectReviewFilter(value) {
  if (reviewFilter.value === value) return
  reviewFilter.value = value
  loadInstruments(1)
}

function onInstPageChange(nextPage) {
  const normalized = normalizePage(nextPage)
  if (normalized === instPage.value) return
  loadInstruments(normalized)
  nextTick(() => {
    reviewSectionRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  })
}

function onInstSizeChange(nextSize) {
  const normalized = normalizePageSize(nextSize)
  if (normalized === instSize.value) return
  instSize.value = normalized
  loadInstruments(1)
}

async function loadInstruments(targetPage = instPage.value) {
  const reqSeq = ++instReqSeq
  const reqPage = normalizePage(targetPage)
  instPage.value = reqPage
  instrumentsLoading.value = true
  instrumentsError.value = ''
  try {
    const params = { page: reqPage, size: instSize.value }
    if (reviewFilter.value !== 'ALL') {
      params.reviewStatus = reviewFilter.value
    }
    const data = await instrumentApi.managePage(params)
    if (reqSeq !== instReqSeq) return
    const items = Array.isArray(data?.items) ? data.items : []
    const resTotal = Math.max(0, Number(data?.total ?? items.length) || 0)
    const resTotalPages = Math.max(0, Number(data?.totalPages ?? 0) || 0)
    pendingInstrumentCount.value = Math.max(0, Number(data?.pendingCount ?? 0) || 0)
    if (resTotalPages > 0 && reqPage > resTotalPages) {
      await loadInstruments(resTotalPages)
      return
    }
    if (resTotalPages === 0 && reqPage > 1) {
      await loadInstruments(1)
      return
    }
    instruments.value = items
    instTotal.value = resTotal
    instTotalPages.value = resTotalPages
  } catch (err) {
    if (reqSeq !== instReqSeq) return
    instrumentsError.value = err.message
  } finally {
    if (reqSeq === instReqSeq) {
      instrumentsLoading.value = false
    }
  }
}

async function loadBookings() {
  try {
    const data = await bookingApi.list()
    bookings.value = Array.isArray(data) ? data : []
  } catch {
    bookings.value = []
  }
}

async function loadUsers() {
  usersLoading.value = true
  usersError.value = ''
  try {
    const data = await userApi.list()
    users.value = Array.isArray(data) ? data : []
  } catch (err) {
    usersError.value = err.message
  } finally {
    usersLoading.value = false
  }
}

async function loadNews() {
  try {
    const data = await newsApi.list()
    newsList.value = Array.isArray(data) ? data : []
  } catch {
    newsList.value = []
  }
}

async function loadFeedback() {
  feedbackLoading.value = true
  try {
    const data = await feedbackApi.list()
    feedbackList.value = Array.isArray(data) ? data : []
  } catch {
    feedbackList.value = []
  } finally {
    feedbackLoading.value = false
  }
}

function refreshAll() {
  loadStats()
  loadInstruments()
  loadBookings()
  loadUsers()
  loadNews()
  loadFeedback()
}

onMounted(refreshAll)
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

.stats-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.sub-panel {
  border: 1px solid var(--border);
  border-radius: var(--radius-md);
  padding: 18px 20px;
  background: #fbfcfe;
}

.sub-title {
  margin: 0 0 14px;
  font-size: 15px;
  font-weight: 700;
  color: var(--text-main);
}

.mini-kpi-row {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
}

.mini-kpi {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.mini-kpi span {
  font-size: 12px;
  color: var(--text-muted);
}

.mini-kpi strong {
  font-size: 20px;
  color: var(--brand-navy);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.status-filters {
  display: flex;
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

.strong-cell {
  font-weight: 600;
  color: var(--text-main);
}

.sub-cell {
  font-size: 12px;
  color: var(--text-muted);
}

.reason-text {
  margin-top: 4px;
  font-size: 12px;
  color: var(--danger);
  max-width: 200px;
}

.news-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-width: 720px;
}

.divider {
  height: 1px;
  background: var(--border);
  margin: 24px 0;
}

.news-manage-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.news-manage-item {
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  padding: 14px 16px;
  background: #fbfcfe;
}

.news-manage-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.news-manage-item p {
  margin: 6px 0 0;
  font-size: 14px;
  color: var(--text-body);
  white-space: pre-line;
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
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.feedback-body {
  margin: 8px 0 0;
  font-size: 14px;
  color: var(--text-main);
}

.feedback-reply {
  margin-top: 10px;
  padding: 10px 12px;
  background: var(--brand-sky);
  border-radius: var(--radius-sm);
  font-size: 13px;
  color: var(--brand-navy);
}

@media (max-width: 900px) {
  .stats-grid {
    grid-template-columns: 1fr;
  }
  .mini-kpi-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
