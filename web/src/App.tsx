import { lazy, Suspense } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import ProtectedRoute from './auth/ProtectedRoute'
import PageLoader from './components/PageLoader'
import CustomerLayout from './layouts/CustomerLayout'
import { BranchProvider } from './pages/merchant/MerchantBranchContext'

// Moi trang tai code rieng khi mo toi (React.lazy): khach khong phai tai code admin/cua hang va
// Ant Design. Layout boc <Outlet /> trong <Suspense> nen doi trang khong lam mat layout/WebSocket.
const AdminLayout = lazy(() => import('./layouts/AdminLayout'))
const MerchantLayout = lazy(() => import('./layouts/MerchantLayout'))

// Khách hàng
const Addresses = lazy(() => import('./pages/customer/Addresses'))
const Cart = lazy(() => import('./pages/customer/Cart'))
const Checkout = lazy(() => import('./pages/customer/Checkout'))
const CustomerHome = lazy(() => import('./pages/customer/CustomerHome'))
const Login = lazy(() => import('./pages/customer/Login'))
const MyOrders = lazy(() => import('./pages/customer/MyOrders'))
const NotificationsPage = lazy(() => import('./pages/customer/NotificationsPage'))
const OrderSuccess = lazy(() => import('./pages/customer/OrderSuccess'))
const OrderTracking = lazy(() => import('./pages/customer/OrderTracking'))
const Profile = lazy(() => import('./pages/customer/Profile'))
const CustomerSupport = lazy(() => import('./pages/customer/CustomerSupport'))
const Register = lazy(() => import('./pages/customer/Register'))
const RestaurantDetail = lazy(() => import('./pages/customer/RestaurantDetail'))
const RestaurantList = lazy(() => import('./pages/customer/RestaurantList'))
const PaymentReturn = lazy(() => import('./pages/customer/PaymentReturn'))
const VietQrPayment = lazy(() => import('./pages/customer/VietQrPayment'))

// Quản trị viên (Admin - Sầm Xuân Điệp)
import MonitorRoute from './pages/admin/MonitorRoute'
const DriverMonitor = lazy(() => import('./pages/admin/DriverMonitor'))
const AdminDriverApprovalPage = lazy(() => import('./pages/admin/AdminDriverApprovalPage'))
const AdminMerchantApprovalPage = lazy(() => import('./pages/admin/AdminMerchantApprovalPage'))
const AdminOverviewPage = lazy(() => import('./pages/admin/AdminOverviewPage'))
const AdminSupportPage = lazy(() => import('./pages/admin/AdminSupportPage'))
const AdminVoucherPage = lazy(() => import('./pages/admin/AdminVoucherPage'))
// Quản trị viên (phần của Khang: người dùng, đơn toàn sàn, phí ship)
const AdminDeliveryFeesPage = lazy(() => import('./pages/admin/AdminDeliveryFeesPage'))
const AdminOrdersPage = lazy(() => import('./pages/admin/AdminOrdersPage'))
const AdminUsersPage = lazy(() => import('./pages/admin/AdminUsersPage'))

// Cửa hàng (Merchant)
const MenuManagement = lazy(() => import('./pages/merchant/MenuManagement'))
const MerchantOrdersPage = lazy(() => import('./pages/merchant/MerchantOrdersPage'))
const MerchantNotificationsPage = lazy(() => import('./pages/merchant/MerchantNotificationsPage'))
const MerchantOverviewPage = lazy(() => import('./pages/merchant/MerchantOverviewPage'))
const MerchantRevenuePage = lazy(() => import('./pages/merchant/MerchantRevenuePage'))
const MerchantSupportPage = lazy(() => import('./pages/merchant/MerchantSupportPage'))
const MerchantTopDishesPage = lazy(() => import('./pages/merchant/MerchantTopDishesPage'))
const MerchantVouchersPage = lazy(() => import('./pages/merchant/MerchantVouchersPage'))
const MerchantReviewsPage = lazy(() => import('./pages/merchant/MerchantReviewsPage'))
// Tuần 4 - Dưỡng
const BranchSelector = lazy(() => import('./pages/merchant/BranchSelector'))
const RestaurantSettings = lazy(() => import('./pages/merchant/RestaurantSettings'))

export default function App() {
  return (
    <Suspense fallback={<PageLoader />}>
    <Routes>
      {/* Khu vực Khách hàng */}
      <Route element={<CustomerLayout />}>
        <Route index element={<CustomerHome />} />
        <Route path="login" element={<Login />} />
        <Route path="register" element={<Register />} />
        <Route path="restaurants" element={<RestaurantList />} />
        <Route path="restaurants/:id" element={<RestaurantDetail />} />
        {/* Giỏ hàng, thanh toán: chỉ khách hàng (Khang) */}
        <Route element={<ProtectedRoute roles={['CUSTOMER']} />}>
          <Route path="cart" element={<Cart />} />
          <Route path="checkout" element={<Checkout />} />
          <Route path="orders" element={<MyOrders />} />
          <Route path="notifications" element={<NotificationsPage />} />
          <Route path="orders/:id" element={<OrderTracking />} />
          <Route path="orders/:id/success" element={<OrderSuccess />} />
          <Route path="orders/:id/vietqr" element={<VietQrPayment />} />
          <Route path="payment/vnpay-return" element={<PaymentReturn gateway="vnpay" />} />
          <Route path="payment/momo-return" element={<PaymentReturn gateway="momo" />} />
          <Route path="profile" element={<Profile />} />
          <Route path="profile/addresses" element={<Addresses />} />
          <Route path="support" element={<CustomerSupport />} />
        </Route>
      </Route>

      {/* Điều hướng đăng nhập cũ về trang đăng nhập chung */}
      <Route path="merchant/login" element={<Navigate to="/login" replace />} />

      {/* Khu vực Dashboard Cửa hàng (Chỉ MERCHANT) */}
      <Route element={<ProtectedRoute roles={['MERCHANT']} />}>
        {/* BranchProvider bọc toàn bộ merchant để chia sẻ chi nhánh đang chọn */}
        <Route element={<BranchProvider><MerchantLayout /></BranchProvider>}>
          <Route path="merchant" element={<MerchantOverviewPage />} />
          <Route path="merchant/branch" element={<BranchSelector />} />
          <Route path="merchant/orders" element={<MerchantOrdersPage />} />
          <Route path="merchant/notifications" element={<MerchantNotificationsPage />} />
          <Route path="merchant/menu" element={<MenuManagement />} />
          <Route path="merchant/settings" element={<RestaurantSettings />} />
          <Route path="merchant/vouchers" element={<MerchantVouchersPage />} />
          <Route path="merchant/revenue" element={<MerchantRevenuePage />} />
          <Route path="merchant/top-dishes" element={<MerchantTopDishesPage />} />
          <Route path="merchant/support" element={<MerchantSupportPage />} />
          <Route path="merchant/reviews" element={<MerchantReviewsPage />} />
        </Route>
      </Route>

      {/* Khu vực Quản trị Admin (Chỉ ADMIN) */}
      <Route element={<ProtectedRoute roles={['ADMIN']} />}>
        <Route path="admin" element={<AdminLayout />}>
          <Route index element={<AdminOverviewPage />} />
          <Route path="vouchers" element={<AdminVoucherPage />} />
          <Route path="merchants-approval" element={<AdminMerchantApprovalPage />} />
          <Route path="driver-monitoring" element={<MonitorRoute><DriverMonitor /></MonitorRoute>} />
          <Route path="drivers-approval" element={<AdminDriverApprovalPage />} />
          <Route path="support" element={<AdminSupportPage />} />
          <Route path="users" element={<AdminUsersPage />} />
          <Route path="orders" element={<AdminOrdersPage />} />
          <Route path="delivery-fees" element={<AdminDeliveryFeesPage />} />
        </Route>
      </Route>
    </Routes>
    </Suspense>
  )
}
