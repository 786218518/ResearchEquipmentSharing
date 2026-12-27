export const CATEGORIES = [
  { key: 'microscope', label: '显微成像', desc: '电子显微、共聚焦与纳米表面形貌表征' },
  { key: 'spectroscopy', label: '光谱分析', desc: '拉曼、红外、荧光及紫外可见分子结构解析' },
  { key: 'chromatography', label: '色谱质谱', desc: '高效液相、气相与高分辨联用成分分析' },
  { key: 'materials', label: '材料表征', desc: 'X 射线衍射、热分析与力学性能测试' },
  { key: 'biology', label: '生命科学', desc: '流式细胞、定量 PCR 与蛋白核酸分析' },
  { key: 'other', label: '其他仪器', desc: '真空镀膜、精密测量及跨学科专用装置' }
]

export const CATEGORY_TO_IMAGE_KEY = Object.fromEntries(CATEGORIES.map((c) => [c.label, c.key]))
export const IMAGE_KEY_TO_CATEGORY = Object.fromEntries(CATEGORIES.map((c) => [c.key, c.label]))

export const CATEGORY_MAP = {
  ...Object.fromEntries(CATEGORIES.map((c) => [c.label, c.label])),
  ...IMAGE_KEY_TO_CATEGORY
}

export function normalizeCategoryLabel(value) {
  if (!value) return '其他仪器'
  const v = String(value).trim()
  return CATEGORY_MAP[v] || v
}

export function resolveImageKey(imageKey, category) {
  if (imageKey && IMAGE_KEY_TO_CATEGORY[imageKey]) return imageKey
  if (category && CATEGORY_TO_IMAGE_KEY[category]) return CATEGORY_TO_IMAGE_KEY[category]
  if (category && IMAGE_KEY_TO_CATEGORY[category]) return category
  return 'other'
}

export const CAMPUSES = ['北辰校区', '红桥校区']

export const INSTRUMENT_STATUS_MAP = {
  AVAILABLE: { label: '可预约', tone: 'success' },
  MAINTENANCE: { label: '维护中', tone: 'warning' }
}

export const REVIEW_STATUS_MAP = {
  PENDING: { label: '待审核', tone: 'info' },
  APPROVED: { label: '已通过', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' }
}

export const BOOKING_STATUS_MAP = {
  PENDING: { label: '待审批', tone: 'info' },
  APPROVED: { label: '已通过', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  CANCELLED: { label: '已取消', tone: 'muted' },
  COMPLETED: { label: '已完成', tone: 'neutral' }
}

export const ROLE_MAP = {
  USER: { label: '普通用户', home: '/workspace/user' },
  UNIT: { label: '管理单位', home: '/workspace/unit' },
  ADMIN: { label: '主管部门', home: '/workspace/admin' }
}

export const HOT_SEARCHES = [
  '扫描电子显微镜',
  '拉曼光谱',
  '液相色谱',
  'X射线衍射',
  'PCR'
]

export const OPEN_HOURS = Array.from({ length: 17 }, (_, i) => {
  const hour = String(i + 6).padStart(2, '0')
  return `${hour}:00`
})

export const USAGE_GUIDE_STEPS = [
  {
    step: '01',
    title: '检索与筛选设备',
    desc: '按关键词、仪器分类、所属单位、校区或指定可约日期快速定位目标仪器，查看技术参数、开放时段与位置信息。'
  },
  {
    step: '02',
    title: '选择时段提交申请',
    desc: '登录普通用户账号后，在仪器详情页选择未来 30 天内（含当日）的整点空闲时段，填写实验用途并提交预约。'
  },
  {
    step: '03',
    title: '单位审批与确认',
    desc: '管理单位核验实验需求与机时安排后审批通过；若被驳回可查看原因并重新调整预约时间。'
  },
  {
    step: '04',
    title: '上机使用与评价',
    desc: '按约定时间前往对应校区楼室完成实验。管理单位确认完成后，可对服务质量进行 1-5 星评分与文字反馈。'
  }
]
