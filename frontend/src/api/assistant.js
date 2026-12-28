import { getBeijingToday, getMaxBookingDate, addDays } from '../utils/format.js'

export const sources = {
  local: '本地实时查询',
  ai: 'AI 辅助回答',
  fallback: 'AI 未能判断 · 本地提示'
}

const publicPath = /^\/(?:guide|news|downloads|overview|instruments(?:\/[1-9]\d*)?)?$/
const validId = id => Number.isSafeInteger(id) && id > 0

export function parseAnswer(data) {
  if (!data || typeof data.answer !== 'string' || !data.answer.trim() ||
      !Object.hasOwn(sources, data.mode) || typeof data.mode !== 'string' ||
      !Array.isArray(data.links) || !Array.isArray(data.instruments)) {
    throw new Error('助手响应格式异常')
  }
  const links = data.links.filter(link =>
    typeof link?.label === 'string' && typeof link.path === 'string' &&
    (link.path === '/workspace/user' || publicPath.test(link.path))
  )
  const instruments = data.instruments.filter(item =>
    validId(item?.id) && typeof item.name === 'string' &&
    ['AVAILABLE', 'MAINTENANCE'].includes(item.status) && Array.isArray(item.availableStarts) &&
    (item.date === null || (typeof item.date === 'string' && /^\d{4}-\d\d-\d\d$/.test(item.date)
      && addDays(item.date, 0) === item.date))
  ).slice(0, 5).map(item => {
    const inRange = item.date && item.date >= getBeijingToday() && item.date <= getMaxBookingDate()
    const starts = item.status === 'AVAILABLE' && inRange
      ? item.availableStarts.filter(time => typeof time === 'string' && /^(?:[01]\d|2[0-3]):[0-5]\d$/.test(time))
      : []
    return { ...item, availableStarts: [...new Set(starts)] }
  })
  const aiModel = data.mode === 'ai' && data.aiModel === 'gpt-6.1-sol' ? data.aiModel : null
  return { answer: data.answer, mode: data.mode, aiModel, instruments, links }
}

const anonymous = { credentials: 'omit', referrerPolicy: 'no-referrer', redirect: 'error', cache: 'no-store' }

export async function assistantEnabled(signal) {
  try {
    const response = await fetch('/api/assistant/status', { ...anonymous, signal })
    return response.ok && (await response.json())?.enabled === true
  } catch {
    return false
  }
}

// 公开问答单独请求，避免通用客户端自动携带登录令牌。
export async function askAssistant(question, instrumentId, signal) {
  question = question.trim()
  if (!question || question.length > 300) throw new Error('请输入 1 至 300 字的问题')
  const body = { question }
  if (validId(instrumentId)) body.instrumentId = instrumentId
  const response = await fetch('/api/assistant/ask', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    ...anonymous,
    body: JSON.stringify(body),
    signal
  })
  const data = await response.json()
  if (!response.ok) {
    throw new Error(typeof data?.message === 'string' ? data.message : '助手暂时不可用')
  }
  return parseAnswer(data)
}
