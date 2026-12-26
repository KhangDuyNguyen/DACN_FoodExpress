import { useMemo, Suspense, useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import PageLoader from '../components/PageLoader'
import { useAuth } from '../auth/useAuth'
import { NotificationProvider } from '../components/notifications/NotificationCenter'
import CustomerHeader from '../components/customer/CustomerHeader'
import TrackingBanner from '../components/TrackingBanner'
import '../components/customer/customer.css'

export default function CustomerLayout() {
  const { user, token } = useAuth()
  const customerId = user?.role === 'CUSTOMER' ? user.id : null
  const session = useMemo(() => customerId !== null && token ? {
    userId: customerId, token, sessionId: crypto.getRandomValues(new Uint32Array(4)).join('-'),
  } : null, [customerId, token])
  if (session) {
    return <NotificationProvider key={session.sessionId} {...session}><CustomerContent /></NotificationProvider>
  }
  return <CustomerContent />
}

function CustomerContent() {
  const { user } = useAuth()
  const [searchHost, setSearchHost] = useState<HTMLDivElement | null>(null)
  const { pathname } = useLocation()
  const home = /^\/restaurants\/?$/.test(pathname)
  
  return (
    <div className="fe-customer min-h-screen bg-gray-50">
      {/* Tracking Banner - shows for authenticated customers only */}
      {user?.role === 'CUSTOMER' && <TrackingBanner />}
      
      <CustomerHeader searchHost={home ? setSearchHost : undefined} />
      <main className={home ? 'fe-home' : 'mx-auto max-w-6xl px-4 py-6'}>
        {(home || /^\/restaurants\/\d+\/?$/.test(pathname)) &&
          <p role="note" className="mb-3 text-center text-xs text-slate-600">Đồ án Food Express · Dữ liệu quán chỉ để minh họa.</p>}
        <Suspense fallback={<PageLoader />}>
          <Outlet context={searchHost} />
        </Suspense>
      </main>
    </div>
  )
}
