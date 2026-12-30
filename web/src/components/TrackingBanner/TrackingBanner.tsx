import { useEffect, useState, lazy, Suspense } from 'react'
import { Link } from 'react-router-dom'
import { useActiveDeliveryOrder } from '../../hooks/useActiveDeliveryOrder'
import { motion, AnimatePresence } from 'framer-motion'

// Lazy load mini map (only load when expanded)
const TrackingBannerMiniMap = lazy(() => import('./TrackingBannerMiniMap'))

// Feature flag - only render if enabled
const ENABLED = import.meta.env.VITE_TRACKING_BANNER_ENABLED === 'true'

const VEHICLE_ICON = {
  MOTORBIKE: '🏍️',
  BICYCLE: '🚴',
  CAR: '🚗',
}

function TrackingBannerImpl() {
  const { order, error } = useActiveDeliveryOrder()
  const [expanded, setExpanded] = useState(() => {
    // Mobile: collapsed by default, Desktop: remember last state
    if (typeof window !== 'undefined' && window.innerWidth < 640) return false
    try {
      return localStorage.getItem('trackingBannerExpanded') === 'true'
    } catch {
      return false
    }
  })

  // Save expanded state to localStorage
  useEffect(() => {
    try {
      localStorage.setItem('trackingBannerExpanded', String(expanded))
    } catch {
      // Ignore if localStorage is not available
    }
  }, [expanded])

  // Handle keyboard navigation (Escape to collapse)
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && expanded) {
        setExpanded(false)
      }
    }
    window.addEventListener('keydown', handleKeyDown)
    return () => window.removeEventListener('keydown', handleKeyDown)
  }, [expanded])

  // Don't render if no active delivery order
  if (!order) return null

  // Don't render if there's a persistent error (e.g., 401 unauthorized)
  if (error) return null

  const driverName = order.driver?.name || 'Quán tự giao'
  const eta = order.eta ? `${order.eta.minutes} phút` : 'Đang tính...'
  const vehicleIcon = order.driver?.vehicleType ? VEHICLE_ICON[order.driver.vehicleType] : '📦'

  return (
    <AnimatePresence>
      <motion.div
        key="tracking-banner"
        initial={{ y: -100, opacity: 0 }}
        animate={{ y: 0, opacity: 1 }}
        exit={{ y: -100, opacity: 0 }}
        transition={{ duration: 0.3, ease: 'easeOut' }}
        className="fixed left-0 right-0 top-0 z-[900] border-b-2 border-green-300 bg-gradient-to-r from-green-50 to-green-100 shadow-md"
        role="banner"
        aria-label="Theo dõi đơn hàng đang giao"
        aria-live="polite"
      >
        {/* Collapsed State */}
        {!expanded && (
          <div className="container mx-auto flex items-center justify-between gap-3 px-3 py-3 sm:px-4">
            <div className="flex min-w-0 items-center gap-3">
              <span className="text-2xl" aria-hidden="true">{vehicleIcon}</span>
              <div className="min-w-0 flex-1">
                <p className="font-semibold text-slate-900">Đơn hàng đang đến!</p>
                <p className="truncate text-xs text-slate-600 sm:text-sm">
                  ETA: {eta} • {driverName}
                </p>
              </div>
            </div>
            <div className="flex shrink-0 items-center gap-2">
              <Link
                to={`/orders/${order.orderId}`}
                className="rounded-lg border border-green-600 bg-white px-3 py-1.5 text-sm font-medium text-green-700 hover:bg-green-50 focus:outline-none focus:ring-2 focus:ring-green-500"
              >
                Xem chi tiết
              </Link>
              <button
                onClick={() => setExpanded(true)}
                aria-expanded={expanded}
                aria-controls="banner-content"
                aria-label="Mở rộng banner"
                className="rounded-lg border border-slate-300 bg-white p-2 text-slate-700 hover:bg-slate-50 focus:outline-none focus:ring-2 focus:ring-green-500"
              >
                ▼
              </button>
            </div>
          </div>
        )}

        {/* Expanded State */}
        {expanded && (
          <div id="banner-content" className="container mx-auto px-3 py-3 sm:px-4">
            <div className="mb-3 flex items-center justify-between">
              <div className="flex items-center gap-2">
                <span className="text-2xl" aria-hidden="true">{vehicleIcon}</span>
                <h2 className="text-lg font-semibold text-slate-900">Đơn hàng đang đến!</h2>
              </div>
              <button
                onClick={() => setExpanded(false)}
                aria-expanded={expanded}
                aria-controls="banner-content"
                aria-label="Thu gọn banner"
                className="rounded-lg border border-slate-300 bg-white p-2 text-slate-700 hover:bg-slate-50 focus:outline-none focus:ring-2 focus:ring-green-500"
              >
                ▲
              </button>
            </div>

            <div className="grid gap-4 sm:grid-cols-[200px_1fr]">
              {/* Mini Map (Lazy Loaded) */}
              <div className="h-[180px] overflow-hidden rounded-lg border border-slate-200 bg-slate-50">
                <Suspense fallback={
                  <div className="flex h-full items-center justify-center text-sm text-slate-600">
                    <div className="flex flex-col items-center gap-2">
                      <div className="h-6 w-6 animate-spin rounded-full border-2 border-green-600 border-t-transparent" />
                      <p>Đang tải bản đồ...</p>
                    </div>
                  </div>
                }>
                  <TrackingBannerMiniMap key={order.orderId} orderId={order.orderId} />
                </Suspense>
              </div>

              {/* Order Details */}
              <div className="space-y-2 text-sm">
                <div>
                  <p className="font-semibold text-slate-900">Tài xế: {driverName}</p>
                  {order.driver && (
                    <p className="text-slate-600">
                      {order.driver.vehicleType === 'MOTORBIKE' ? 'Xe máy' : 
                       order.driver.vehicleType === 'BICYCLE' ? 'Xe đạp' : 'Ô tô'}
                      {order.driver.licensePlate && ` • ${order.driver.licensePlate}`}
                    </p>
                  )}
                </div>
                <div>
                  <p className="font-semibold text-slate-900">
                    ETA: {eta}
                    {order.eta && <span className="font-normal text-slate-600"> ({order.eta.distanceKm} km)</span>}
                  </p>
                </div>
                <div>
                  <p className="text-slate-600">Mã đơn: <span className="font-medium text-slate-900">{order.code}</span></p>
                </div>
                <div>
                  <p className="text-slate-600">Giao đến:</p>
                  <p className="font-medium text-slate-900">{order.deliveryAddress}</p>
                </div>
                <div className="pt-2">
                  <Link
                    to={`/orders/${order.orderId}`}
                    className="inline-block rounded-lg bg-green-600 px-4 py-2 text-sm font-medium text-white hover:bg-green-700 focus:outline-none focus:ring-2 focus:ring-green-500 focus:ring-offset-2"
                  >
                    Xem chi tiết đơn hàng
                  </Link>
                </div>
              </div>
            </div>
          </div>
        )}
      </motion.div>
    </AnimatePresence>
  )
}

export default function TrackingBanner() {
  // Feature flag check - return early but don't conditionally call hooks
  if (!ENABLED) return null
  return <TrackingBannerImpl />
}
