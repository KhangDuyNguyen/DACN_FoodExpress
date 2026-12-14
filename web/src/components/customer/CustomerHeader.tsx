import { useEffect, useRef, useState, type Ref } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { DownOutlined, CustomerServiceOutlined, FileTextOutlined, ShoppingCartOutlined,
  UserOutlined, LogoutOutlined, EnvironmentOutlined } from '@ant-design/icons'
import { useAuth } from '../../auth/useAuth'
import { cartQueryKey, fetchCart } from '../../api/cart'
import { NotificationBell } from '../notifications/NotificationCenter'
import CustomerChatWidget from '../chat/CustomerChatWidget'

function FoodExpressLogo() {
  return <Link className="fe-logo" aria-label="Food Express" to="/">
    <img src="/foodexpress-logo.svg" width="60" height="38" alt="" />
    <span>Food<b>Express</b></span>
  </Link>
}

function AccountDropdown({ name, customer }: { name: string; customer: boolean }) {
  const { logout } = useAuth()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!open) return
    function outside(e: PointerEvent) {
      if (!ref.current?.contains(e.target as Node)) setOpen(false)
    }
    document.addEventListener('pointerdown', outside)
    return () => document.removeEventListener('pointerdown', outside)
  }, [open])
  return <div className="fe-account" ref={ref}
    onBlur={e => { if (!e.currentTarget.contains(e.relatedTarget)) setOpen(false) }}
    onKeyDown={e => {
      if (e.key === 'Escape') {
        setOpen(false)
        ref.current?.querySelector('button')?.focus()
      }
    }}>
    <button type="button" aria-expanded={open} aria-label={'Tài khoản ' + name} onClick={() => setOpen(!open)}>
      <span className="fe-avatar">{name.trim().split(/\s+/).at(-1)?.charAt(0).toUpperCase()}</span>
      <span className="fe-name">{name}</span><DownOutlined />
    </button>
    {open && <div className="fe-dropdown" onClick={() => setOpen(false)}>
      <strong>{name}</strong>
      {customer && <>
        <Link to="/profile"><UserOutlined /> Hồ sơ của tôi</Link>
        <Link to="/profile/addresses"><EnvironmentOutlined /> Sổ địa chỉ</Link>
        <Link to="/orders"><FileTextOutlined /> Lịch sử đơn hàng</Link>
        <Link to="/support"><CustomerServiceOutlined /> Hỗ trợ</Link>
      </>}
      <button onClick={() => { logout(); navigate('/') }}><LogoutOutlined /> Đăng xuất</button>
    </div>}
  </div>
}

export default function CustomerHeader({ searchHost }: { searchHost?: Ref<HTMLDivElement> }) {
  const { user } = useAuth()
  const { pathname } = useLocation()
  const customer = user?.role === 'CUSTOMER'
  const { data } = useQuery({ queryKey: cartQueryKey, queryFn: fetchCart, enabled: customer })
  return <header className="fe-header">
    <div className="fe-header-row">
      <FoodExpressLogo />
      {searchHost && <div className="fe-search-host" ref={searchHost} />}
      <nav aria-label="Điều hướng khách hàng" className="fe-nav">
        {user?.role === 'MERCHANT' && <Link to="/merchant">Cửa hàng</Link>}
        {user?.role === 'ADMIN' && <Link to="/admin">Admin</Link>}
        {user?.role === 'DRIVER' && <small>Vui lòng dùng ứng dụng Tài xế</small>}
        {customer && <>
          <Link to="/orders" className="fe-wide-link" aria-label="Đơn hàng"><FileTextOutlined /> <span>Đơn hàng</span></Link>
          <Link to="/support" className="fe-wide-link" aria-label="Hỗ trợ"><CustomerServiceOutlined /> <span>Hỗ trợ</span></Link>
          <Link to="/cart" className="fe-cart" aria-label={'Giỏ hàng' + (data ? ', ' + data.itemCount + ' phần' : '')}>
            <ShoppingCartOutlined /><span>Giỏ hàng</span>
            {data && data.itemCount > 0 && <b>{data.itemCount > 99 ? '99+' : data.itemCount}</b>}
          </Link>
          <NotificationBell />
        </>}
        <CustomerChatWidget key={user?.id ?? 'guest'} customerName={user?.fullName} isCustomer={customer} />
        {user ? <AccountDropdown key={pathname} name={user.fullName} customer={customer} /> :
          <Link className="fe-primary" to="/login">Đăng nhập</Link>}
      </nav>
    </div>
  </header>
}
