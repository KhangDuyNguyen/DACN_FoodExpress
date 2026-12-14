import { useQuery } from '@tanstack/react-query'
import { useMemo, Suspense } from 'react'
import { Link, Outlet, useNavigate } from 'react-router-dom'
import PageLoader from '../components/PageLoader'
import { cartQueryKey, fetchCart } from '../api/cart'
import { useAuth } from '../auth/useAuth'
import { NotificationBell, NotificationProvider } from '../components/notifications/NotificationCenter'
import CustomerChatWidget from '../components/chat/CustomerChatWidget'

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
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  // Chi khach hang moi co gio (backend chan vai tro khac o /api/cart)
  const isCustomer = user?.role === 'CUSTOMER'
  const { data: cart } = useQuery({ queryKey: cartQueryKey, queryFn: fetchCart, enabled: isCustomer })

  function handleLogout() {
    logout()
    navigate('/')
  }

  return (
    <div className="min-h-screen bg-gray-50">
      <header className="border-b bg-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-2 px-4 py-3">
          <Link to="/" className="text-lg font-bold text-orange-600">
            Food Express
          </Link>
          <nav className={`flex items-center text-sm text-gray-600 ${isCustomer
            ? 'min-w-0 flex-wrap justify-end gap-x-2 gap-y-1 pl-2 sm:gap-4'
            : 'gap-4'}`}>
            {user?.role === 'MERCHANT' && <Link to="/merchant">Cửa hàng</Link>}
            {user?.role === 'ADMIN' && <Link to="/admin">Admin</Link>}
            {user?.role === 'DRIVER' && <span>Vui lòng dùng ứng dụng Tài xế</span>}
            {isCustomer && (
              <>
                <Link to="/orders" className="font-medium text-gray-800 hover:text-orange-600">
                  🧾 Đơn hàng
                </Link>
                <Link to="/support" className="font-medium text-gray-800 hover:text-orange-600">
                  🛟 Hỗ trợ
                </Link>
                <Link to="/cart" className="font-medium text-gray-800 hover:text-orange-600">
                  🛒 Giỏ hàng{cart && cart.itemCount > 0 ? ` (${cart.itemCount})` : ''}
                </Link>
                <NotificationBell />
              </>
            )}
            {user ? (
              <>
                {/* Khach bam vao ten de vao so dia chi */}
                {isCustomer ? (
                  <Link to="/profile" className="min-w-0 break-words font-medium text-gray-800 hover:text-orange-600">
                    👤 {user.fullName}
                  </Link>
                ) : (
                  <span className="font-medium text-gray-800">{user.fullName}</span>
                )}
                <button onClick={handleLogout} className="rounded border px-3 py-1 hover:bg-gray-100">
                  Đăng xuất
                </button>
              </>
            ) : (
              <Link to="/login" className="rounded bg-orange-600 px-3 py-1 text-white hover:bg-orange-700">
                Đăng nhập
              </Link>
            )}
          </nav>
        </div>
      </header>
      <CustomerChatWidget
        key={user?.id ?? 'guest'}
        customerName={user?.fullName}
        isCustomer={isCustomer}
      />
      <main className="mx-auto max-w-6xl px-4 py-6">
        <Suspense fallback={<PageLoader />}>
          <Outlet />
        </Suspense>
      </main>
    </div>
  )
}
