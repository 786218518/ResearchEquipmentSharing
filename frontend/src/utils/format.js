export function getBeijingToday() {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).formatToParts(new Date())
  const map = Object.fromEntries(parts.map((p) => [p.type, p.value]))
  return `${map.year}-${map.month}-${map.day}`
}

export function addDays(dateStr, days) {
  const [y, m, d] = dateStr.split('-').map(Number)
  const dt = new Date(Date.UTC(y, m - 1, d + days))
  const yy = dt.getUTCFullYear()
  const mm = String(dt.getUTCMonth() + 1).padStart(2, '0')
  const dd = String(dt.getUTCDate()).padStart(2, '0')
  return `${yy}-${mm}-${dd}`
}

export function getMaxBookingDate() {
  return addDays(getBeijingToday(), 29)
}

export function formatDateTime(iso) {
  if (!iso) return '—'
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) {
    return String(iso).replace('T', ' ').slice(0, 16)
  }
  return new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  })
    .format(date)
    .replace(/\//g, '-')
}

export function formatDateOnly(iso) {
  if (!iso) return '—'
  const str = String(iso)
  if (/^\d{4}-\d{2}-\d{2}$/.test(str)) return str
  return formatDateTime(iso).slice(0, 10)
}

export function formatRating(rating, count) {
  if (!count || !rating) return '暂无评价'
  return `${Number(rating).toFixed(1)}`
}

export function parseSpecs(specsText) {
  if (!specsText) return []
  return String(specsText)
    .split(/[\n；;]+/)
    .map((line) => line.trim())
    .filter(Boolean)
    .map((line) => {
      const idx = line.indexOf('：') !== -1 ? line.indexOf('：') : line.indexOf(':')
      if (idx > 0 && idx < 24) {
        return { key: line.slice(0, idx).trim(), value: line.slice(idx + 1).trim() }
      }
      return { key: '参数', value: line }
    })
}
