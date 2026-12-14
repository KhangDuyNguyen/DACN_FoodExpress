import { useEffect, useRef, useState } from 'react'

/** Coordinates and reverse geocoding have independent outcomes. */
export function useDeviceLocation(onPoint: (point: { lat: number; lng: number }) => void) {
  const generation = useRef(0)
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const [locating, setLocating] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const invalidate = () => {
    generation.current++
    if (timer.current) clearTimeout(timer.current)
    timer.current = null
  }
  useEffect(() => () => invalidate(), [])
  const cancel = () => { invalidate(); setLocating(false) }
  const locate = async () => {
    invalidate()
    const own = generation.current
    setError(null)
    const fail = (message: string) => {
      if (own !== generation.current) return
      invalidate(); setLocating(false); setError(message)
    }
    if (!window.isSecureContext) {
      fail('Cần HTTPS hoặc localhost để lấy vị trí. Bạn vẫn có thể chọn điểm thủ công.')
      return
    }
    if (!navigator.geolocation) { fail('Trình duyệt không hỗ trợ vị trí.'); return }
    setLocating(true)
    timer.current = setTimeout(() => fail('Lấy vị trí quá thời gian. Hãy thử lại hoặc chọn điểm thủ công.'), 11000)
    try {
      if (navigator.permissions) {
        const permission = await navigator.permissions.query({ name: 'geolocation' })
        if (own !== generation.current) return
        if (permission.state === 'denied') { fail('Quyền vị trí bị từ chối. Kiểm tra quyền trình duyệt và Windows.'); return }
      }
    } catch { /* Permissions API may be unsupported; geolocation still has its own error. */ }
    if (own !== generation.current) return
    navigator.geolocation.getCurrentPosition(position => {
      if (own !== generation.current) return
      const { latitude: lat, longitude: lng, accuracy } = position.coords
      const age = Date.now() - position.timestamp
      // Reject stale fixes; approximate location may require manual selection.
      if (!Number.isFinite(lat) || !Number.isFinite(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180 ||
          !Number.isFinite(accuracy) || accuracy < 0 || accuracy > 200 || !Number.isFinite(age) || age < -5000 || age > 30000) {
        fail('Vị trí chưa đủ mới/chính xác. Hãy thử lại hoặc chọn điểm thủ công.'); return
      }
      invalidate(); setLocating(false); onPoint({ lat, lng })
    }, reason => {
      fail(reason.code === 1 ? 'Bạn chưa cấp quyền vị trí.' :
           reason.code === 2 ? 'Thiết bị chưa xác định được vị trí.' : 'Lấy vị trí quá thời gian.')
    }, { enableHighAccuracy: true, timeout: 10000, maximumAge: 0 })
  }
  return { locating, error, locate, cancel }
}
