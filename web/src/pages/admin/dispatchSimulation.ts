export type Point = { lat: number; lng: number }
export type Driver = Point & {
  id: number
  active: boolean
  driverRole: boolean
  approved: boolean
  online: boolean
  busy: boolean
  pending: boolean
  gpsAge: number | null
  delivered: number
  accepted: number
  rejected: number
  rating: number | null
  invitation: 'never' | 'rejected' | 'expired' | 'unknownExpiry'
  expiredAgo: number
  recheckFails: boolean
}
export type Scene = {
  status: 'PLACED' | 'PREPARING' | 'READY_FOR_PICKUP' | 'CANCELLED'
  restaurant: Point
  destination: Point
  drivers: Driver[]
}
export type Weights = { distance: number; completion: number; acceptance: number; rating: number }
export const production: Weights = { distance: 50, completion: 20, acceptance: 20, rating: 10 }
export const weightKeys = ['distance', 'completion', 'acceptance', 'rating'] as const
export const validWeights = (weights: Weights) =>
  weightKeys.every(k => Number.isInteger(weights[k]) && weights[k] >= 0 && weights[k] <= 100)
  && weightKeys.reduce((sum, k) => sum + weights[k], 0) === 100

function valid(p: Point) {
  return Number.isFinite(p.lat) && Math.abs(p.lat) <= 90 &&
    Number.isFinite(p.lng) && Math.abs(p.lng) <= 180
}

function kmBetween(a: Point, b: Point) {
  const rad = Math.PI / 180
  const h = Math.sin((b.lat - a.lat) * rad / 2) ** 2 +
    Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin((b.lng - a.lng) * rad / 2) ** 2
  return 2 * 6371.0088 * Math.asin(Math.sqrt(h))
}

// DriverMonitorRepository.Row.reason, NearestDriverSelector and InvitationHistory.canInvite.
export function exclusion(d: Driver) {
  if (!d.active || !d.driverRole) return 'ACCOUNT'
  if (!d.approved) return 'APPROVAL'
  if (!d.online) return 'OFFLINE'
  if (d.busy) return 'BUSY'
  if (d.pending) return 'OFFER'
  if (!valid(d) || d.gpsAge === null || !Number.isFinite(d.gpsAge) || d.gpsAge < 0 || d.gpsAge > 60) return 'GPS'
  if (d.invitation === 'rejected') return 'REJECTED'
  if (d.invitation === 'unknownExpiry' || (d.invitation === 'expired' && d.expiredAgo < 60)) return 'COOLDOWN'
  return null
}

export type Reason = NonNullable<ReturnType<typeof exclusion>> | 'SELECTED' | 'LOWER_PRIORITY' | 'RECHECK_FAILED'
export type Entry = {
  driverId: number
  reason: Reason
  invited: boolean
  neutral: boolean
  rank: number | null
  km: number | null
  points: Weights | null
  total: number | null
}

export const reasons: Record<Reason, string> = {
  ACCOUNT: 'Tài khoản không hoạt động hoặc sai vai trò', APPROVAL: 'Hồ sơ chưa duyệt',
  OFFLINE: 'Ngoại tuyến', BUSY: 'Đang thực hiện đơn', OFFER: 'Có lời mời đang chờ',
  GPS: 'GPS cũ, thiếu hoặc không hợp lệ', REJECTED: 'Đã từ chối đơn này',
  COOLDOWN: 'Chưa đủ 60 giây sau khi hết hạn hoặc thiếu mốc hết hạn',
  SELECTED: 'Qua kiểm tra lại, được mời', LOWER_PRIORITY: 'Ưu tiên thấp hơn, chưa kiểm tra lại',
  RECHECK_FAILED: 'Không qua kiểm tra lại',
}

function score(d: Driver, km: number, w: Weights) {
  const neutral = d.delivered < 10
  const samples = d.accepted + d.rejected
  return {
    distance: w.distance / (1 + km / 5),
    completion: neutral ? w.completion * 0.8 : w.completion,
    acceptance: neutral || !samples ? w.acceptance * 0.8 : w.acceptance * d.accepted / samples,
    rating: neutral || d.rating === null ? w.rating * 0.8 : w.rating * d.rating / 5,
  }
}

export function simulate(scene: Scene, mode: 'nearest' | Weights = production) {
  if (mode !== 'nearest' && !validWeights(mode)) throw new Error('Trọng số không hợp lệ')
  if (!valid(scene.restaurant)) throw new Error('Vị trí quán không hợp lệ')
  const entries: Entry[] = []
  if (!['PLACED', 'PREPARING', 'READY_FOR_PICKUP'].includes(scene.status))
    return { assignable: false, entries, winner: null }
  const ranked = []
  for (const d of scene.drivers) {
    const reason = exclusion(d)
    const invited = d.invitation !== 'never'
    if (reason) {
      entries.push({driverId: d.id, reason, invited, neutral: false, rank: null, km: null, points: null, total: null})
      continue
    }
    const km = kmBetween(d, scene.restaurant)
    const points = score(d, km, mode === 'nearest' ? production : mode)
    const total = points.distance + points.completion + points.acceptance + points.rating
    ranked.push({d, invited, km, points, total})
  }
  ranked.sort((a, b) => Number(a.invited) - Number(b.invited) ||
    (mode === 'nearest' ? 0 : b.total - a.total) || a.km - b.km || a.d.id - b.d.id)
  let winner: number | null = null
  for (const [i, row] of ranked.entries()) {
    const {d, invited, km, points, total} = row
    const reason = winner !== null ? 'LOWER_PRIORITY' : d.recheckFails ? 'RECHECK_FAILED' : 'SELECTED'
    if (reason === 'SELECTED') winner = d.id
    entries.push({driverId: d.id, invited, km, points, total, rank: i + 1, reason, neutral: d.delivered < 10})
  }
  return { assignable: true, entries, winner }
}

// Synthetic coordinates are confined to the interactive diagram.
export function newDriver(id: number, position: Point): Driver {
  return { id, ...position, active: true, driverRole: true, approved: true, online: true, busy: false, pending: false,
    gpsAge: 5, delivered: 22, accepted: 20, rejected: 2, rating: 4.7, invitation: 'never', expiredAgo: 60, recheckFails: false }
}

const restaurant = {lat: 10.8, lng: 106.7}
const d1 = newDriver(1, {lat: 10.806, lng: 106.695})
const d2 = newDriver(2, {lat: 10.791, lng: 106.709})
const d3 = newDriver(3, {lat: 10.819, lng: 106.715})

function preset(name: string, drivers: Driver[], status: Scene['status'] = 'PREPARING') {
  return {name, scene: {status, restaurant, destination: {lat:10.784, lng:106.674}, drivers}}
}

export const scenarios = [
  preset('Gần nhất nhưng điểm thấp', [{...d1, accepted: 2, rejected: 18, rating: 2.1}, d2, d3]),
  preset('Đồng điểm, xét mã tài xế', [{...d2, lat: d1.lat, lng: d1.lng}, d1, d3]),
  preset('Tài xế mới dưới 10 đơn', [{...d1, delivered: 9}, {...d2, delivered: 10, accepted: 0, rejected: 0, rating: null}, d3]),
  preset('GPS cũ hoặc thiếu', [{...d1, gpsAge: 61}, {...d2, gpsAge: null}, {...d3, gpsAge: 60}]),
  preset('Đang bận và chờ phản hồi', [{...d1, busy: true}, {...d2, pending: true}, d3]),
  preset('Từ chối đơn', [{...d1, invitation: 'rejected'}, d2, d3]),
  preset('Chờ mời lại sau hết hạn', [{...d1, invitation: 'expired', expiredAgo: 59}, {...d2, invitation: 'expired'}, d3]),
  preset('Thay đổi khi kiểm tra lại', [{...d1, recheckFails: true}, {...d2, recheckFails: true}, d3]),
  preset('Không có ứng viên', [{...d1, active:false}, {...d2, approved:false}, {...d3, online:false}]),
  preset('Sai vai trò, GPS tương lai, thiếu hạn', [{...d1, driverRole:false}, {...d2, gpsAge:-1}, {...d3, invitation:'unknownExpiry'}]),
  preset('Đơn đã hủy', [d1,d2,d3], 'CANCELLED'),
]
