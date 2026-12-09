import { request, getAuthToken, setAuthToken } from './client'

export const authApi = {
  getToken: getAuthToken,
  setToken: setAuthToken,
  clearToken() {
    setAuthToken('')
  },
  getMode() {
    return request('/api/auth/mode')
  },
  login(data) {
    return request('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  register(data) {
    return request('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  me() {
    return request('/api/auth/me')
  },
  changePassword(data) {
    return request('/api/auth/password', {
      method: 'PUT',
      body: JSON.stringify(data),
    })
  },
  listUsers() {
    return request('/api/admin/users')
  },
  createUser(data) {
    return request('/api/admin/users', {
      method: 'POST',
      body: JSON.stringify(data),
    })
  },
  updateUser(id, data) {
    return request(`/api/admin/users/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(data),
    })
  },
}
