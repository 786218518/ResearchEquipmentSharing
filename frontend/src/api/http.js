const TOKEN_KEY = 'res_portal_token'

export class ApiError extends Error {
  constructor(message, status, data = null) {
    super(message || '请求失败，请稍后重试')
    this.name = 'ApiError'
    this.status = status
    this.data = data
  }
}

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token)
  } else {
    localStorage.removeItem(TOKEN_KEY)
  }
}

let unauthorizedHandler = null
export function onUnauthorized(handler) {
  unauthorizedHandler = handler
}

function buildQuery(params) {
  if (!params) return ''
  const sp = new URLSearchParams()
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && String(v).trim() !== '') {
      sp.set(k, String(v).trim())
    }
  })
  const qs = sp.toString()
  return qs ? `?${qs}` : ''
}

export async function request(path, options = {}) {
  const { method = 'GET', params, body, skipAuthRedirect = false } = options
  const url = `/api${path}${buildQuery(params)}`
  const headers = {
    Accept: 'application/json'
  }
  const token = getToken()
  if (token) {
    headers.Authorization = `Bearer ${token}`
  }
  let payload
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }

  let response
  try {
    response = await fetch(url, {
      method,
      headers,
      body: payload
    })
  } catch {
    throw new ApiError('无法连接后端服务，请确认服务已启动', 0)
  }

  if (response.status === 204) {
    return null
  }

  const contentType = response.headers.get('content-type') || ''
  let data = null
  const text = await response.text()
  if (text) {
    if (contentType.includes('application/json')) {
      try {
        data = JSON.parse(text)
      } catch {
        data = null
      }
    } else {
      try {
        data = JSON.parse(text)
      } catch {
        data = { message: text }
      }
    }
  }

  if (!response.ok) {
    const defaultMsg =
      response.status === 401
        ? '登录状态已失效，请重新登录'
        : response.status === 403
          ? '当前账号无权执行该操作'
          : response.status === 404
            ? '请求的资源不存在'
            : response.status >= 500
              ? '服务暂时不可用，请稍后再试'
              : '请求失败，请检查输入信息'
    const message = data && typeof data === 'object' && data.message ? data.message : defaultMsg
    if (response.status === 401 && !skipAuthRedirect && unauthorizedHandler) {
      unauthorizedHandler(message)
    }
    throw new ApiError(message, response.status, data)
  }

  return data
}
