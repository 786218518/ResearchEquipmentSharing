<template>
  <div>
    <section class="page-header">
      <div class="container page-header-inner">
        <div>
          <h1 class="page-title">单位工作台</h1>
          <p class="page-subtitle">
            {{ auth.state.user?.unitName || '所属管理单位' }} · 负责人：{{ auth.state.user?.name || auth.state.user?.username }}
          </p>
        </div>
        <button type="button" class="btn btn-primary" @click="openCreateModal">
          <Plus :size="16" />
          <span>填报新仪器</span>
        </button>
      </div>
    </section>

    <section class="container workspace-section">
      <!-- KPIs -->
      <div class="kpi-grid">
        <div class="kpi-card">
          <div>
            <div class="kpi-label">本单位仪器</div>
            <div class="kpi-value">{{ instTotal }}</div>
          </div>
          <div class="kpi-icon"><Microscope :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">已通过审核</div>
            <div class="kpi-value">{{ approvedInstrumentCount }}</div>
          </div>
          <div class="kpi-icon"><CheckCircle2 :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">待审批预约</div>
            <div class="kpi-value">{{ pendingBookingCount }}</div>
          </div>
          <div class="kpi-icon"><Clock :size="20" /></div>
        </div>
        <div class="kpi-card">
          <div>
            <div class="kpi-label">已完成服务</div>
            <div class="kpi-value">{{ completedBookingCount }}</div>
          </div>
          <div class="kpi-icon"><ClipboardCheck :size="20" /></div>
        </div>
      </div>

      <div class="card workspace-card">
        <div class="tabs">
          <button
            type="button"
            class="tab-btn"
            :class="{ active: activeTab === 'instruments' }"
            @click="activeTab = 'instruments'"
          >
            <span>设备管理</span>
            <span class="tab-count">{{ instTotal }}</span>
          </button>
          <button
            type="button"
            class="tab-btn"
            :class="{ active: activeTab === 'bookings' }"
            @click="activeTab = 'bookings'"
          >
            <span>预约审批</span>
            <span class="tab-count">{{ pendingBookingCount }}</span>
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

        <!-- Instruments Tab -->
        <div v-if="activeTab === 'instruments'" ref="instSectionRef" class="tab-panel">
          <div class="toolbar">
            <span class="toolbar-note">编辑已录入仪器资料后将重新进入待审核状态。</span>
            <button type="button" class="btn btn-secondary btn-sm" @click="loadInstruments(instPage)">刷新列表</button>
          </div>

          <LoadingState v-if="instrumentsLoading" text="正在加载本单位仪器..." />
          <div v-else-if="instrumentsError" class="alert alert-error">
            <AlertCircle :size="17" />
            <span>{{ instrumentsError }}</span>
          </div>
          <EmptyState
            v-else-if="instruments.length === 0"
            title="暂未填报任何仪器"
            description="点击右上角「填报新仪器」录入设备并提交主管部门审核。"
          />
          <div v-else class="table-wrap">
            <table class="data-table">
              <thead>
                <tr>
                  <th>仪器名称 / 型号</th>
                  <th>分类</th>
                  <th>校区 / 位置</th>
                  <th>开放时段</th>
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
                  <td>{{ CATEGORY_MAP[inst.category] || inst.category }}</td>
                  <td>
                    <div>{{ inst.campus }}</div>
                    <div class="sub-cell">{{ inst.location }}</div>
                  </td>
                  <td class="tabular nowrap">{{ inst.openStart }}–{{ inst.openEnd }}</td>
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
                      <button type="button" class="btn btn-secondary btn-sm" @click="openEditModal(inst)">
                        编辑
                      </button>
                      <button
                        type="button"
                        class="btn btn-sm"
                        :class="inst.status === 'AVAILABLE' ? 'btn-danger-outline' : 'btn-success'"
                        @click="toggleStatus(inst)"
                      >
                        {{ inst.status === 'AVAILABLE' ? '设为维护' : '恢复开放' }}
                      </button>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <PaginationBar
            v-if="!instrumentsLoading && !instrumentsError && instTotal > 0"
            :page="instPage"
            :size="instSize"
            :total="instTotal"
            :total-pages="instTotalPages"
            :loading="instrumentsLoading"
            @update:page="onInstPageChange"
            @update:size="onInstSizeChange"
          />
        </div>

        <!-- Bookings Tab -->
        <div v-if="activeTab === 'bookings'" class="tab-panel">
          <div class="toolbar">
            <div class="status-filters">
              <button
                v-for="opt in bookingFilters"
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

          <LoadingState v-if="bookingsLoading" text="正在加载预约申请..." />
          <div v-else-if="bookingsError" class="alert alert-error">
            <AlertCircle :size="17" />
            <span>{{ bookingsError }}</span>
          </div>
          <EmptyState v-else-if="filteredBookings.length === 0" title="当前筛选下暂无预约单" />
          <div v-else class="table-wrap">
            <table class="data-table">
              <thead>
                <tr>
                  <th>仪器名称</th>
                  <th>申请人</th>
                  <th>预约时段</th>
                  <th>实验用途</th>
                  <th>状态</th>
                  <th>操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="b in filteredBookings" :key="b.id">
                  <td class="strong-cell">{{ b.instrumentName }}</td>
                  <td>{{ b.userName }}</td>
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
                      {{ b.reason }}
                    </div>
                  </td>
                  <td>
                    <div class="table-actions">
                      <template v-if="b.status === 'PENDING'">
                        <button type="button" class="btn btn-success btn-sm" @click="approveBooking(b)">
                          通过
                        </button>
                        <button type="button" class="btn btn-danger-outline btn-sm" @click="openRejectBooking(b)">
                          驳回
                        </button>
                      </template>
                      <button
                        v-else-if="b.status === 'APPROVED'"
                        type="button"
                        class="btn btn-primary btn-sm"
                        @click="completeBooking(b)"
                      >
                        确认完成
                      </button>
                      <span v-else class="sub-cell">—</span>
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
              <label class="field-label" for="unit-fb">向主管部门提交建议或报修反馈</label>
              <textarea
                id="unit-fb"
                v-model="feedbackContent"
                class="textarea"
                maxlength="2000"
                placeholder="请填写设备运维协同、平台功能或规则建议"
                required
              ></textarea>
            </div>
            <div v-if="feedbackSubmitError" class="alert alert-error">
              <AlertCircle :size="16" />
              <span>{{ feedbackSubmitError }}</span>
            </div>
            <div>
              <button type="submit" class="btn btn-primary" :disabled="feedbackSubmitting">
                {{ feedbackSubmitting ? '提交中...' : '提交建议' }}
              </button>
            </div>
          </form>

          <div class="divider"></div>
          <LoadingState v-if="feedbackLoading" text="正在加载反馈记录..." />
          <EmptyState v-else-if="feedbackList.length === 0" title="暂未提交反馈" />
          <div v-else class="feedback-list">
            <div v-for="item in feedbackList" :key="item.id" class="feedback-item">
              <div class="feedback-head">
                <span class="tabular sub-cell">{{ formatDateTime(item.createdAt) }}</span>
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

    <!-- Instrument Create/Edit Modal -->
    <ModalDialog
      :open="formOpen"
      :title="editingId ? '编辑仪器信息（保存后将重新审核）' : '填报新仪器'"
      size="lg"
      @close="formOpen = false"
    >
      <form class="form-grid-2" @submit.prevent="saveInstrument">
        <div class="field">
          <label class="field-label">仪器名称<span class="field-required">*</span></label>
          <input v-model="instForm.name" type="text" class="input" maxlength="120" placeholder="如：场发射扫描电子显微镜" required />
        </div>
        <div class="field">
          <label class="field-label">型号规格<span class="field-required">*</span></label>
          <input v-model="instForm.model" type="text" class="input" maxlength="100" placeholder="如：GeminiSEM 500" required />
        </div>
        <div class="field">
          <label class="field-label">仪器分类<span class="field-required">*</span></label>
          <select v-model="instForm.category" class="select" @change="syncImageKey">
            <option v-for="c in CATEGORIES" :key="c.key" :value="c.label">{{ c.label }}</option>
          </select>
        </div>
        <div class="field">
          <label class="field-label">配图类别键</label>
          <select v-model="instForm.imageKey" class="select">
            <option v-for="c in CATEGORIES" :key="c.key" :value="c.key">{{ c.label }}（{{ c.key }}）</option>
          </select>
        </div>
        <div class="field">
          <label class="field-label">所在校区<span class="field-required">*</span></label>
          <select v-model="instForm.campus" class="select">
            <option v-for="c in CAMPUSES" :key="c" :value="c">{{ c }}</option>
          </select>
        </div>
        <div class="field">
          <label class="field-label">实验室名称<span class="field-required">*</span></label>
          <input v-model="instForm.lab" type="text" class="input" maxlength="120" placeholder="如：先进表征实验中心" required />
        </div>
        <div class="field">
          <label class="field-label">具体楼室位置<span class="field-required">*</span></label>
          <input v-model="instForm.location" type="text" class="input" maxlength="120" placeholder="如：实验楼 B302" required />
        </div>
        <div class="field">
          <label class="field-label">运行状态</label>
          <select v-model="instForm.status" class="select">
            <option value="AVAILABLE">可预约</option>
            <option value="MAINTENANCE">维护中</option>
          </select>
        </div>
        <div class="field">
          <label class="field-label">每日开放开始时间</label>
          <select v-model="instForm.openStart" class="select tabular">
            <option v-for="h in OPEN_HOURS" :key="h" :value="h">{{ h }}</option>
          </select>
        </div>
        <div class="field">
          <label class="field-label">每日开放结束时间</label>
          <select v-model="instForm.openEnd" class="select tabular">
            <option v-for="h in OPEN_HOURS" :key="h" :value="h">{{ h }}</option>
          </select>
        </div>
        <div class="field form-span-full">
          <label class="field-label">设备简介<span class="field-required">*</span></label>
          <textarea v-model="instForm.description" class="textarea" maxlength="2000" placeholder="介绍适用样品类型与主要测试功能" required></textarea>
        </div>
        <div class="field form-span-full">
          <label class="field-label">主要技术参数<span class="field-required">*</span></label>
          <textarea
            v-model="instForm.specs"
            class="textarea"
            maxlength="2000"
            placeholder="建议每行一条“参数名：参数值”，例如：分辨率：1.0 nm"
            required
          ></textarea>
        </div>
        <div v-if="formError" class="alert alert-error form-span-full">
          <AlertCircle :size="16" />
          <span>{{ formError }}</span>
        </div>
      </form>

      <template #footer>
        <button type="button" class="btn btn-secondary" @click="formOpen = false">取消</button>
        <button type="button" class="btn btn-primary" :disabled="formSaving" @click="saveInstrument">
          {{ formSaving ? '保存中...' : editingId ? '保存并重新提审' : '提交审核' }}
        </button>
      </template>
    </ModalDialog>

    <!-- Reject Booking Modal -->
    <ModalDialog :open="rejectOpen" title="驳回预约申请" size="sm" @close="rejectOpen = false">
      <div class="field">
        <label class="field-label" for="reject-reason">
          驳回原因<span class="field-required">*</span>
        </label>
        <textarea
          id="reject-reason"
          v-model="rejectReason"
          class="textarea"
          maxlength="500"
          placeholder="请明确告知申请人驳回理由，例如：该时段设备安排校准"
        ></textarea>
      </div>
      <div v-if="rejectError" class="alert alert-error" style="margin-top: 12px">
        <AlertCircle :size="16" />
        <span>{{ rejectError }}</span>
      </div>
      <template #footer>
        <button type="button" class="btn btn-secondary" @click="rejectOpen = false">取消</button>
        <button type="button" class="btn btn-danger" :disabled="rejectSaving" @click="confirmRejectBooking">
          {{ rejectSaving ? '处理中...' : '确认驳回' }}
        </button>
      </template>
    </ModalDialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, nextTick } from 'vue'
import { Plus, Microscope, CheckCircle2, Clock, ClipboardCheck, AlertCircle } from 'lucide-vue-next'
import { instrumentApi, bookingApi, feedbackApi } from '@/api/services'
import { DEFAULT_PAGE_SIZE, normalizePage, normalizePageSize } from '@/utils/pagination'
import PaginationBar from '@/components/PaginationBar.vue'
import {
  CATEGORIES,
  CATEGORY_MAP,
  CAMPUSES,
  OPEN_HOURS,
  INSTRUMENT_STATUS_MAP,
  REVIEW_STATUS_MAP,
  BOOKING_STATUS_MAP,
  CATEGORY_TO_IMAGE_KEY,
  normalizeCategoryLabel,
  resolveImageKey
} from '@/constants/domain'
import { useAuth } from '@/stores/auth'
import { useToast } from '@/stores/toast'
import { formatDateTime } from '@/utils/format'
import StatusBadge from '@/components/StatusBadge.vue'
import LoadingState from '@/components/LoadingState.vue'
import EmptyState from '@/components/EmptyState.vue'
import ModalDialog from '@/components/ModalDialog.vue'

const auth = useAuth()
const toast = useToast()

const activeTab = ref('instruments')
const bookingFilter = ref('PENDING')

const instSectionRef = ref(null)
const instruments = ref([])
const instrumentsLoading = ref(true)
const instrumentsError = ref('')
const instPage = ref(1)
const instSize = ref(DEFAULT_PAGE_SIZE)
const instTotal = ref(0)
const instTotalPages = ref(0)
const approvedInstrumentCount = ref(0)
let instReqSeq = 0

const bookings = ref([])
const bookingsLoading = ref(true)
const bookingsError = ref('')

const feedbackList = ref([])
const feedbackLoading = ref(true)
const feedbackContent = ref('')
const feedbackSubmitting = ref(false)
const feedbackSubmitError = ref('')

const formOpen = ref(false)
const editingId = ref(null)
const formSaving = ref(false)
const formError = ref('')
const instForm = reactive({
  name: '',
  model: '',
  category: '显微成像',
  imageKey: 'microscope',
  campus: '北辰校区',
  lab: '',
  location: '',
  description: '',
  specs: '',
  status: 'AVAILABLE',
  openStart: '09:00',
  openEnd: '17:00'
})

const rejectOpen = ref(false)
const rejectTarget = ref(null)
const rejectReason = ref('')
const rejectError = ref('')
const rejectSaving = ref(false)

const bookingFilters = [
  { value: 'PENDING', label: '待审批' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'ALL', label: '全部' }
]

const pendingBookingCount = computed(() => bookings.value.filter((b) => b.status === 'PENDING').length)
const completedBookingCount = computed(() => bookings.value.filter((b) => b.status === 'COMPLETED').length)

const filteredBookings = computed(() => {
  if (bookingFilter.value === 'ALL') return bookings.value
  return bookings.value.filter((b) => b.status === bookingFilter.value)
})

function syncImageKey() {
  instForm.imageKey = CATEGORY_TO_IMAGE_KEY[instForm.category] || 'other'
}

function openCreateModal() {
  editingId.value = null
  formError.value = ''
  Object.assign(instForm, {
    name: '',
    model: '',
    category: '显微成像',
    imageKey: 'microscope',
    campus: '北辰校区',
    lab: '',
    location: '',
    description: '',
    specs: '',
    status: 'AVAILABLE',
    openStart: '09:00',
    openEnd: '17:00'
  })
  formOpen.value = true
}

function openEditModal(inst) {
  editingId.value = inst.id
  formError.value = ''
  const normalizedCategory = normalizeCategoryLabel(inst.category)
  Object.assign(instForm, {
    name: inst.name || '',
    model: inst.model || '',
    category: normalizedCategory,
    imageKey: resolveImageKey(inst.imageKey, normalizedCategory),
    campus: inst.campus || '北辰校区',
    lab: inst.lab || '',
    location: inst.location || '',
    description: inst.description || '',
    specs: inst.specs || '',
    status: inst.status || 'AVAILABLE',
    openStart: inst.openStart || '09:00',
    openEnd: inst.openEnd || '17:00'
  })
  formOpen.value = true
}

async function saveInstrument() {
  formError.value = ''
  if (!instForm.name.trim() || !instForm.model.trim() || !instForm.lab.trim() || !instForm.location.trim()) {
    formError.value = '请完整填写仪器名称、型号、实验室及具体位置'
    return
  }
  if (!instForm.description.trim()) {
    formError.value = '请填写设备简介'
    return
  }
  if (!instForm.specs.trim()) {
    formError.value = '请填写技术参数'
    return
  }
  if (instForm.openStart >= instForm.openEnd) {
    formError.value = '开放结束时间必须晚于开始时间'
    return
  }
  formSaving.value = true
  try {
    const normalizedCategory = normalizeCategoryLabel(instForm.category)
    const payload = {
      ...instForm,
      category: normalizedCategory,
      imageKey: resolveImageKey(instForm.imageKey, normalizedCategory)
    }
    if (editingId.value) {
      await instrumentApi.update(editingId.value, payload)
      toast.success('仪器信息已更新，已重新提交审核')
      formOpen.value = false
      await loadInstruments(instPage.value)
    } else {
      await instrumentApi.create(payload)
      toast.success('仪器已填报，等待主管部门审核')
      formOpen.value = false
      await loadInstruments(1)
    }
  } catch (err) {
    formError.value = err.message
  } finally {
    formSaving.value = false
  }
}

async function toggleStatus(inst) {
  const nextStatus = inst.status === 'AVAILABLE' ? 'MAINTENANCE' : 'AVAILABLE'
  try {
    await instrumentApi.setStatus(inst.id, nextStatus)
    toast.success(nextStatus === 'MAINTENANCE' ? '已切换为维护中状态' : '已恢复可预约状态')
    await loadInstruments()
  } catch (err) {
    toast.error(err.message)
  }
}

async function approveBooking(b) {
  try {
    await bookingApi.review(b.id, { approved: true, reason: '' })
    toast.success('预约已通过审批')
    await loadBookings()
  } catch (err) {
    toast.error(err.message)
  }
}

function openRejectBooking(b) {
  rejectTarget.value = b
  rejectReason.value = ''
  rejectError.value = ''
  rejectOpen.value = true
}

async function confirmRejectBooking() {
  if (!rejectTarget.value) return
  if (!rejectReason.value.trim()) {
    rejectError.value = '驳回预约必须填写理由'
    return
  }
  rejectSaving.value = true
  rejectError.value = ''
  try {
    await bookingApi.review(rejectTarget.value.id, {
      approved: false,
      reason: rejectReason.value.trim()
    })
    toast.success('已驳回该预约，时段已释放')
    rejectOpen.value = false
    await loadBookings()
  } catch (err) {
    rejectError.value = err.message
  } finally {
    rejectSaving.value = false
  }
}

async function completeBooking(b) {
  try {
    await bookingApi.complete(b.id)
    toast.success('已确认完成上机使用')
    await loadBookings()
  } catch (err) {
    toast.error(err.message)
  }
}

async function submitFeedback() {
  feedbackSubmitError.value = ''
  if (!feedbackContent.value.trim()) {
    feedbackSubmitError.value = '请输入建议内容'
    return
  }
  feedbackSubmitting.value = true
  try {
    await feedbackApi.create({ content: feedbackContent.value.trim() })
    toast.success('建议已提交')
    feedbackContent.value = ''
    await loadFeedback()
  } catch (err) {
    feedbackSubmitError.value = err.message
  } finally {
    feedbackSubmitting.value = false
  }
}

function onInstPageChange(nextPage) {
  const normalized = normalizePage(nextPage)
  if (normalized === instPage.value) return
  loadInstruments(normalized)
  nextTick(() => {
    instSectionRef.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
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
    const data = await instrumentApi.managePage({ page: reqPage, size: instSize.value })
    if (reqSeq !== instReqSeq) return
    const items = Array.isArray(data?.items) ? data.items : []
    const resTotal = Math.max(0, Number(data?.total ?? items.length) || 0)
    const resTotalPages = Math.max(0, Number(data?.totalPages ?? 0) || 0)
    approvedInstrumentCount.value = Math.max(0, Number(data?.approvedCount ?? 0) || 0)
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
  try {
    const data = await feedbackApi.list()
    feedbackList.value = Array.isArray(data) ? data : []
  } catch {
    feedbackList.value = []
  } finally {
    feedbackLoading.value = false
  }
}

onMounted(() => {
  loadInstruments()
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

.toolbar-note {
  font-size: 13px;
  color: var(--text-muted);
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

.nowrap {
  white-space: nowrap;
}

.purpose-cell {
  max-width: 220px;
  word-break: break-word;
}

.reason-text {
  margin-top: 4px;
  font-size: 12px;
  color: var(--danger);
  max-width: 200px;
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
</style>
