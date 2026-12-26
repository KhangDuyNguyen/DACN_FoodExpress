import React, { useMemo, useState, Suspense } from 'react'
import {
  Layout,
  Menu,
  Button,
  Avatar,
  Dropdown,
  Space,
  Typography,
  Badge,
  Modal,
  Switch,
  message,
  type MenuProps,
} from 'antd'
import {
  DashboardOutlined,
  ShoppingOutlined,
  TagOutlined,
  LineChartOutlined,
  FireOutlined,
  CustomerServiceOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  ShopOutlined,
  UserOutlined,
  BranchesOutlined,
  UnorderedListOutlined,
  SettingOutlined,
  StarOutlined,
} from '@ant-design/icons'
import PageLoader from '../components/PageLoader'
import { Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useAuth } from '../auth/useAuth'
import { updateOpenStatus } from '../api/merchant'
import { useBranch } from '../pages/merchant/MerchantBranchContext'
import { NotificationBell, NotificationProvider } from '../components/notifications/NotificationCenter'

const { Header, Sider, Content, Footer } = Layout
const { Text } = Typography

export const MerchantLayout: React.FC = () => {
  const { user, token } = useAuth()
  const userId = user?.role === 'MERCHANT' ? user.id : null
  const session = useMemo(() => userId !== null && token ? {
    userId, token, sessionId: crypto.getRandomValues(new Uint32Array(4)).join('-'),
  } : null, [userId, token])
  return session ? <NotificationProvider key={session.sessionId} {...session} role="MERCHANT">
    <MerchantContent />
  </NotificationProvider> : <MerchantContent />
}

function MerchantContent() {
  const [collapsed, setCollapsed] = useState(false)
  const location = useLocation()
  const navigate = useNavigate()
  const { user, logout } = useAuth()
  const qc = useQueryClient()
  // Ten quan va trang thai nhan don lay tu chi nhanh dang chon (MerchantBranchContext), khong viet cung
  const { selectedBranch, setSelectedBranch } = useBranch()
  const statusKnown = selectedBranch?.openStatus === 'OPEN' || selectedBranch?.openStatus === 'CLOSED' ||
    selectedBranch?.openStatus === 'TEMP_CLOSED'
  const isOpenStore = selectedBranch?.openStatus === 'OPEN'
  const storeName = selectedBranch?.name ?? 'Chưa chọn chi nhánh'

  // Xác định active menu key
  const getSelectedKey = () => {
    const path = location.pathname
    if (path.startsWith('/merchant/orders')) return '/merchant/orders'
    if (path.startsWith('/merchant/vouchers')) return '/merchant/vouchers'
    if (path.startsWith('/merchant/revenue')) return '/merchant/revenue'
    if (path.startsWith('/merchant/top-dishes')) return '/merchant/top-dishes'
    if (path.startsWith('/merchant/support')) return '/merchant/support'
    if (path.startsWith('/merchant/menu')) return '/merchant/menu'
    if (path.startsWith('/merchant/settings')) return '/merchant/settings'
    if (path.startsWith('/merchant/branch')) return '/merchant/branch'
    if (path.startsWith('/merchant/reviews')) return '/merchant/reviews'
    return '/merchant'
  }

  // Danh mục điều hướng Dashboard Cửa hàng
  const menuItems: MenuProps['items'] = [
    {
      key: '/merchant',
      icon: <DashboardOutlined />,
      label: 'Tổng quan quán',
      onClick: () => navigate('/merchant'),
    },
    {
      key: '/merchant/branch',
      icon: <BranchesOutlined />,
      label: 'Chọn chi nhánh',
      onClick: () => navigate('/merchant/branch'),
    },
    {
      key: '/merchant/menu',
      icon: <UnorderedListOutlined />,
      label: 'Quản lý Menu',
      onClick: () => navigate('/merchant/menu'),
    },
    {
      key: '/merchant/settings',
      icon: <SettingOutlined />,
      label: 'Thông tin quán',
      onClick: () => navigate('/merchant/settings'),
    },
    {
      key: '/merchant/orders',
      icon: <ShoppingOutlined />,
      label: (
        <Space>
          <span>Đơn hàng</span>
          <Badge count="Realtime" style={{ backgroundColor: '#52c41a', fontSize: 10 }} />
        </Space>
      ),
      onClick: () => navigate('/merchant/orders'),
    },
    {
      key: '/merchant/vouchers',
      icon: <TagOutlined />,
      label: 'Voucher của quán',
      onClick: () => navigate('/merchant/vouchers'),
    },
    {
      key: '/merchant/revenue',
      icon: <LineChartOutlined />,
      label: 'Thống kê doanh thu',
      onClick: () => navigate('/merchant/revenue'),
    },
    {
      key: '/merchant/top-dishes',
      icon: <FireOutlined />,
      label: 'Món bán chạy',
      onClick: () => navigate('/merchant/top-dishes'),
    },
    {
      key: '/merchant/reviews',
      icon: <StarOutlined />,
      label: 'Đánh giá',
      onClick: () => navigate('/merchant/reviews'),
    },
    {
      key: '/merchant/support',
      icon: <CustomerServiceOutlined />,
      label: 'Hỗ trợ cửa hàng',
      onClick: () => navigate('/merchant/support'),
    },
  ]

  // Xử lý chuyển trạng thái mở cửa của quán
  // Cong tac "Nhan don" goi API that (PATCH /merchant/restaurants/{id}/open-status): tat thi khach khong dat duoc
  const toggleStore = useMutation({
    mutationFn: ({ id, open }: { id: number; open: boolean }) => updateOpenStatus(id, open ? 'OPEN' : 'CLOSED'),
    onSuccess: (_, { id, open }) => {
      if (selectedBranch?.id === id) setSelectedBranch({ ...selectedBranch, openStatus: open ? 'OPEN' : 'CLOSED' })
      qc.invalidateQueries({ queryKey: ['restaurantDetail', id] })
      if (open) {
        message.success('Quán đã bật trạng thái NHẬN ĐƠN HÀNG')
      } else {
        message.warning('Quán đã tạm ngưng nhận đơn mới')
      }
    },
    onError: () => message.error('Không đổi được trạng thái quán, vui lòng thử lại'),
  })

  const handleToggleStore = (checked: boolean) => {
    if (!selectedBranch) {
      message.info('Chọn chi nhánh trước khi bật/tắt nhận đơn')
      navigate('/merchant/branch')
      return
    }
    toggleStore.mutate({ id: selectedBranch.id, open: checked })
  }

  // Xử lý đăng xuất
  const handleLogout = () => {
    Modal.confirm({
      title: 'Xác nhận đăng xuất',
      content: 'Bạn có chắc chắn muốn rời khỏi trang quản lý cửa hàng?',
      okText: 'Đăng xuất',
      cancelText: 'Hủy',
      okType: 'danger',
      onOk: () => {
        // logout() xoa ca token lan thong tin user dang giu trong AuthProvider
        logout()
        message.success('Đã đăng xuất khỏi tài khoản Cửa hàng')
        navigate('/')
      },
    })
  }

  // Menu tài khoản quán
  const userMenuItems: MenuProps['items'] = [
    {
      key: 'store-info',
      icon: <ShopOutlined />,
      label: 'Thông tin chi nhánh quán',
      onClick: () => message.info('Trang thông tin quán đang hoàn thiện'),
    },
    {
      type: 'divider',
    },
    {
      key: 'logout',
      icon: <LogoutOutlined />,
      label: 'Đăng xuất',
      danger: true,
      onClick: handleLogout,
    },
  ]

  return (
    <Layout style={{ minHeight: '100vh' }}>
      {/* Sidebar bên trái */}
      <Sider
        trigger={null}
        collapsible
        collapsed={collapsed}
        breakpoint="lg"
        onBreakpoint={(broken) => {
          if (broken) setCollapsed(true)
        }}
        width={250}
        style={{
          background: '#141414',
          boxShadow: '2px 0 8px rgba(0,0,0,0.15)',
          zIndex: 10,
        }}
      >
        {/* Logo Cửa hàng */}
        <div
          style={{
            height: 64,
            display: 'flex',
            alignItems: 'center',
            justifyContent: collapsed ? 'center' : 'flex-start',
            padding: collapsed ? 0 : '0 20px',
            background: '#1f1f1f',
            gap: 10,
            overflow: 'hidden',
            cursor: 'pointer',
          }}
          onClick={() => navigate('/merchant')}
        >
          <div
            style={{
              width: 34,
              height: 34,
              borderRadius: 8,
              background: 'linear-gradient(135deg, #16a34a 0%, #52c41a 100%)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: '#fff',
              fontSize: 18,
              flexShrink: 0,
            }}
          >
            <ShopOutlined />
          </div>
          {!collapsed && (
            <div style={{ display: 'flex', flexDirection: 'column' }}>
              <Text strong ellipsis style={{ color: '#fff', fontSize: 15, lineHeight: 1.2, maxWidth: 160 }}>
                {storeName}
              </Text>
              <Text style={{ color: '#52c41a', fontSize: 11, fontWeight: 600 }}>
                MERCHANT DASHBOARD
              </Text>
            </div>
          )}
        </div>

        {/* Menu chính */}
        <Menu
          theme="dark"
          mode="inline"
          selectedKeys={[getSelectedKey()]}
          items={menuItems}
          style={{ borderRight: 0, marginTop: 8, background: '#141414' }}
        />
      </Sider>

      {/* Vùng nội dung chính */}
      <Layout style={{ background: '#f8fafc', minWidth: 0 }}>
        {/* Header phía trên */}
        <Header
          style={{
            padding: '0 clamp(6px, 2vw, 24px)',
            background: '#ffffff',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            boxShadow: '0 1px 4px rgba(0,0,0,0.06)',
            position: 'sticky',
            top: 0,
            zIndex: 9,
            height: 64,
          }}
        >
          {/* Nút thu gọn và Tên quán */}
          <div className="flex min-w-0 items-center gap-1 sm:gap-3">
            <Button
              type="text"
              icon={collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />}
              onClick={() => setCollapsed(!collapsed)}
              style={{ fontSize: 16, width: 40, height: 40 }}
            />
            <div className="flex min-w-0 items-center gap-2">
              <Text strong className="truncate" style={{ fontSize: 15, color: '#1e293b' }}>
                Quán: {storeName}
              </Text>
              {statusKnown ? <Badge
                status={isOpenStore ? 'success' : 'default'}
                className="hidden md:inline-flex"
                text={
                  <Text style={{ fontSize: 12, color: isOpenStore ? '#16a34a' : '#64748b' }}>
                    {isOpenStore ? 'Đang mở cửa' : selectedBranch?.openStatus === 'TEMP_CLOSED' ? 'Tạm đóng cửa' : 'Đã đóng cửa'}
                  </Text>
                }
              /> : <Text type="secondary" className="hidden md:inline">
                {selectedBranch ? 'Chưa có trạng thái hoạt động' : 'Vui lòng chọn chi nhánh để xem trạng thái hoạt động.'}
              </Text>}
            </div>
          </div>

          {/* Phía phải: Switch nhận đơn, Chuông thông báo & Hồ sơ */}
          <div className="flex shrink-0 items-center gap-1 sm:gap-3">
            {statusKnown && <Space align="center">
              <Text className="hidden lg:inline" style={{ fontSize: 12 }} type="secondary">
                Nhận đơn:
              </Text>
              <Switch
                checked={isOpenStore}
                loading={toggleStore.isPending}
                onChange={handleToggleStore}
                checkedChildren="Mở"
                unCheckedChildren="Tắt"
                style={{ backgroundColor: isOpenStore ? '#52c41a' : undefined }}
              />
            </Space>}

            <NotificationBell />

            <Dropdown menu={{ items: userMenuItems }} placement="bottomRight" arrow>
              <Space style={{ cursor: 'pointer', padding: '4px 8px', borderRadius: 6 }}>
                <Avatar
                  style={{ backgroundColor: '#16a34a', verticalAlign: 'middle' }}
                  icon={<UserOutlined />}
                />
                <div className="hidden flex-col md:flex" style={{ lineHeight: 1.2 }}>
                  <Text strong style={{ fontSize: 14 }}>
                    {user?.fullName ?? 'Chủ quán'}
                  </Text>
                  <Text type="secondary" style={{ fontSize: 11 }}>
                    Đối tác Cửa hàng
                  </Text>
                </div>
              </Space>
            </Dropdown>
          </div>
        </Header>

        {/* Nội dung trang */}
        <Content
          style={{
            margin: '24px',
            minHeight: 'calc(100vh - 64px - 70px - 48px)',
          }}
        >
          <Suspense fallback={<PageLoader />}>
            <Outlet />
          </Suspense>
        </Content>

        {/* Footer */}
        <Footer style={{ textAlign: 'center', color: '#94a3b8', fontSize: 13, padding: '16px 24px' }}>
          Food Express ©2026 — Kênh dành riêng cho Đối tác Cửa hàng | Phụ trách: Sầm Xuân Điệp
        </Footer>
      </Layout>
    </Layout>
  )
}

export default MerchantLayout
