export function getSafeSameOriginImageUrl(imageUrl, baseOrigin) {
  if (typeof imageUrl !== 'string') return ''
  const trimmed = imageUrl.trim()
  if (!trimmed || !trimmed.startsWith('/') || trimmed.startsWith('//')) return ''
  if (trimmed.includes('\\') || /[\u0000-\u001F\u007F]/.test(trimmed)) return ''
  const origin =
    baseOrigin ||
    (typeof window !== 'undefined' && window.location?.origin
      ? window.location.origin
      : 'http://localhost')
  try {
    const parsed = new URL(trimmed, origin)
    if (parsed.origin !== origin) return ''
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') return ''
    if (parsed.pathname.startsWith('//')) return ''
    return `${parsed.pathname}${parsed.search}${parsed.hash}`
  } catch {
    return ''
  }
}

export function getSafeRedirectPath(redirect, baseOrigin) {
  if (typeof redirect !== 'string') return ''
  const trimmed = redirect.trim()
  if (!trimmed || !trimmed.startsWith('/') || trimmed.startsWith('//')) return ''
  if (trimmed.includes('\\') || /[\u0000-\u001F\u007F]/.test(trimmed)) return ''
  const origin =
    baseOrigin ||
    (typeof window !== 'undefined' && window.location?.origin
      ? window.location.origin
      : 'http://localhost')
  try {
    const parsed = new URL(trimmed, origin)
    if (parsed.origin !== origin) return ''
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') return ''
    if (parsed.pathname.startsWith('//')) return ''
    if (parsed.pathname === '/login' || parsed.pathname === '/register') return ''
    return `${parsed.pathname}${parsed.search}${parsed.hash}`
  } catch {
    return ''
  }
}
