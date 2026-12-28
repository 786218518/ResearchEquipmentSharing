export const MAX_PAGE = 2147483647
export const DEFAULT_PAGE_SIZE = 10
export const PAGE_SIZE_OPTIONS = [10, 20, 50]
export const DEFAULT_SORT = 'popular'
export const VALID_SORTS = ['popular', 'latest', 'rating']

export function normalizePage(raw) {
  const str = String(raw ?? '').trim()
  if (!/^\d+$/.test(str)) return 1
  const n = Number(str)
  return Number.isSafeInteger(n) && n >= 1 && n <= MAX_PAGE ? n : 1
}

export function normalizePageSize(raw) {
  const str = String(raw ?? '').trim()
  if (!/^\d+$/.test(str)) return DEFAULT_PAGE_SIZE
  const n = Number(str)
  return PAGE_SIZE_OPTIONS.includes(n) ? n : DEFAULT_PAGE_SIZE
}

export function normalizeSort(raw) {
  const val = String(raw ?? '').trim()
  return VALID_SORTS.includes(val) ? val : DEFAULT_SORT
}

export function clampPage(page, totalPages) {
  const total = Number(totalPages) || 0
  if (total <= 0) return 1
  const current = Math.max(1, Number.parseInt(String(page ?? 1), 10) || 1)
  return Math.min(current, total)
}

/**
 * Generates compact page items with ellipsis ('...') for pagination UI.
 * Example: current=5, totalPages=54 => [1, '...', 4, 5, 6, '...', 54]
 */
export function buildPageItems(current, totalPages) {
  const total = Number(totalPages) || 0
  if (total <= 0) return []
  if (total <= 7) {
    return Array.from({ length: total }, (_, i) => i + 1)
  }
  const cur = clampPage(current, total)
  const pages = new Set([1, total, cur - 1, cur, cur + 1])
  if (cur <= 3) {
    pages.add(2)
    pages.add(3)
    pages.add(4)
  }
  if (cur >= total - 2) {
    pages.add(total - 1)
    pages.add(total - 2)
    pages.add(total - 3)
  }
  const sorted = [...pages].filter((p) => p >= 1 && p <= total).sort((a, b) => a - b)
  const items = []
  for (let i = 0; i < sorted.length; i++) {
    if (i > 0 && sorted[i] - sorted[i - 1] > 1) {
      items.push('...')
    }
    items.push(sorted[i])
  }
  return items
}
