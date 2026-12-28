import { request } from './http'

export const authApi = {
  login: (payload) => request('/auth/login', { method: 'POST', body: payload, skipAuthRedirect: true }),
  register: (payload) => request('/auth/register', { method: 'POST', body: payload, skipAuthRedirect: true }),
  me: () => request('/auth/me', { skipAuthRedirect: true }),
  logout: () => request('/auth/logout', { method: 'POST', skipAuthRedirect: true })
}

export const userApi = {
  list: () => request('/users'),
  setEnabled: (id, enabled) => request(`/users/${id}/enabled`, { method: 'PATCH', body: { enabled } })
}

export const unitApi = {
  list: () => request('/units')
}

export const instrumentApi = {
  list: (params) => request('/instruments', { params }),
  page: (params) => request('/instruments/page', { params }),
  get: (id) => request(`/instruments/${id}`),
  slots: (id, date) => request(`/instruments/${id}/slots`, { params: { date } }),
  ratings: (id) => request(`/instruments/${id}/ratings`),
  manageList: () => request('/manage/instruments'),
  managePage: (params) => request('/manage/instruments/page', { params }),
  create: (payload) => request('/instruments', { method: 'POST', body: payload }),
  update: (id, payload) => request(`/instruments/${id}`, { method: 'PUT', body: payload }),
  review: (id, payload) => request(`/instruments/${id}/review`, { method: 'POST', body: payload }),
  setStatus: (id, status) => request(`/instruments/${id}/status`, { method: 'PATCH', body: { status } })
}

export const bookingApi = {
  list: () => request('/bookings'),
  create: (payload) => request('/bookings', { method: 'POST', body: payload }),
  review: (id, payload) => request(`/bookings/${id}/review`, { method: 'POST', body: payload }),
  cancel: (id) => request(`/bookings/${id}/cancel`, { method: 'POST' }),
  complete: (id) => request(`/bookings/${id}/complete`, { method: 'POST' }),
  rate: (id, payload) => request(`/bookings/${id}/rating`, { method: 'POST', body: payload })
}

export const newsApi = {
  list: () => request('/news'),
  create: (payload) => request('/news', { method: 'POST', body: payload })
}

export const feedbackApi = {
  list: () => request('/feedback'),
  create: (payload) => request('/feedback', { method: 'POST', body: payload }),
  reply: (id, payload) => request(`/feedback/${id}/reply`, { method: 'POST', body: payload })
}

export const statsApi = {
  get: () => request('/stats')
}
