import type { Role } from '../api/auth'

// Trang chuyen den sau khi dang nhap, theo vai tro. Tai xe dung app nen ve trang chu.
export function homePathForRole(role: Role): string {
  if (role === 'ADMIN') return '/admin'
  if (role === 'MERCHANT') return '/merchant'
  return '/'
}

// Origin gia chi de phan giai thu duong dan, khong goi toi.
const PROBE_ORIGIN = 'http://app.invalid'

// Chi chap nhan duong dan noi bo (bat dau bang "/", khong phai "//"),
// de tranh bi lua chuyen sang trang web khac qua ?redirect=
// Trinh duyet coi "\" nhu "/" va bo qua tab, xuong dong trong URL: "/\evil.com" hay "/\t/evil.com"
// thuc chat la "//evil.com". Nen phan giai thu, ra origin khac thi tu choi.
export function safeRedirect(redirect: string | null): string | null {
  if (!redirect || !redirect.startsWith('/') || redirect.startsWith('//')) return null
  try {
    if (new URL(redirect, PROBE_ORIGIN).origin !== PROBE_ORIGIN) return null
  } catch {
    return null
  }
  return redirect
}

// Only return to known routes belonging to the authenticated role.
export function loginDestination(role: Role, redirect: string | null): string {
  const fallback = homePathForRole(role)
  const path = safeRedirect(redirect)
  if (!path || /[\\\u0000-\u001f]/.test(path)) return fallback
  const route = path.split(/[?#]/)[0].replace(/\/$/, '') || '/'
  if (role === 'ADMIN' && /^\/admin(\/(vouchers|merchants-approval|driver-monitoring|drivers-approval|support|users|orders|delivery-fees))?$/.test(route)) return path
  if (role === 'MERCHANT' && /^\/merchant(\/(branch|orders|notifications|menu|settings|vouchers|revenue|top-dishes|support|reviews))?$/.test(route)) return path
  if (role === 'CUSTOMER' && /^\/(restaurants(\/\d+)?|cart|checkout|orders(\/\d+(\/(success|vietqr))?)?|notifications|payment\/(vnpay|momo)-return|profile(\/addresses)?|support)?$/.test(route)) return path
  return fallback
}
