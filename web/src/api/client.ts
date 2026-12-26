import axios from 'axios'
import { createTabSession } from '../auth/tabSession'

export const tabSession = createTabSession(localStorage)

// Dev: Vite proxy chuyen /api sang http://localhost:8080
// Production: dat VITE_API_URL (vi du https://api.example.com/api)
export const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? '/api',
})

// Gan JWT vao moi request (token luu o localStorage key "token", xem src/auth/AuthProvider.tsx).
api.interceptors.request.use((config) => {
  // Storage events can arrive after a click. Never borrow another tab's session.
  if (!tabSession.isCurrent()) throw new axios.CanceledError('Session changed')
  const token = tabSession.token()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

// Gap 401 (token het han / sai): xoa token, chuyen ve /login kem duong dan cu de dang nhap xong quay lai.
// Bo qua /auth/login va /auth/register: sai mat khau cung la 401, loi do hien tren form.
api.interceptors.response.use(
  (response) => {
    if (!tabSession.owns(response.config.headers.Authorization)) throw new axios.CanceledError('Session changed')
    return response
  },
  (error) => {
    const url: string = error.config?.url ?? ''
    if (error.response?.status === 401 && !url.startsWith('/auth/')) {
      const sent = error.config?.headers?.Authorization
      if (!tabSession.owns(sent) || !tabSession.replace(null)) return Promise.reject(error)
      localStorage.removeItem('selectedBranch')
      if (window.location.pathname !== '/login') {
        const current = window.location.pathname + window.location.search
        window.location.href = `/login?redirect=${encodeURIComponent(current)}`
      }
    }
    return Promise.reject(error)
  },
)
