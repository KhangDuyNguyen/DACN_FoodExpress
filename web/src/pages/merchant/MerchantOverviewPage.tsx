import React from 'react'
import { useQuery } from '@tanstack/react-query'
import { Card, Col, Row, Statistic, Typography, Tag, Button, Space, Table, Badge, Empty } from 'antd'
import {
  ShoppingOutlined,
  DollarOutlined,
  TagOutlined,
  ArrowRightOutlined,
  FireOutlined,
} from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import { useBranch } from './MerchantBranchContext'
import { fetchMerchantOrders } from '../../api/merchantOrders'
import { fetchRevenueReport, fetchTopItemsReport } from '../../api/reports'
import { fetchMerchantVouchers } from '../../api/voucher'
import { statusLabel, type MerchantOrderSummary, type OrderStatus } from '../../api/orders'

const { Title, Text, Paragraph } = Typography

const OPEN_STATUS_TAG: Record<string, { color: string; label: string }> = {
  OPEN: { color: 'success', label: 'Đang nhận đơn' },
  CLOSED: { color: 'default', label: 'Đã đóng cửa' },
  TEMP_CLOSED: { color: 'warning', label: 'Tạm đóng' },
}

const ORDER_STATUS_COLOR: Partial<Record<OrderStatus, string>> = {
  PLACED: 'orange',
  PREPARING: 'gold',
  READY_FOR_PICKUP: 'blue',
  DELIVERING: 'geekblue',
  DELIVERED: 'green',
  CANCELLED: 'default',
}

// Ngay theo gio may (YYYY-MM-DD), khop tham so from/to cua API bao cao
function localDate(offsetDays = 0): string {
  const d = new Date()
  d.setDate(d.getDate() + offsetDays)
  const mm = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${mm}-${dd}`
}

function formatVnd(value: number): string {
  return `${Math.round(value).toLocaleString('vi-VN')} ₫`
}

const cardStyle = { borderRadius: 10, boxShadow: '0 1px 4px rgba(0,0,0,0.06)' }

export const MerchantOverviewPage: React.FC = () => {
  const navigate = useNavigate()
  const { selectedBranch } = useBranch()
  const restaurantId = selectedBranch?.id
  const enabled = restaurantId !== undefined
  const today = localDate()

  // So lieu that cua chi nhanh dang chon (doanh thu, mon ban chay chi tinh don DELIVERED, giong trang Thong ke)
  const revenueToday = useQuery({
    queryKey: ['merchant-overview', 'revenue', restaurantId, today],
    queryFn: () => fetchRevenueReport({ restaurantId: restaurantId!, from: today, to: today }),
    enabled,
  })
  const waitingOrders = useQuery({
    queryKey: ['merchant-overview', 'placed', restaurantId],
    queryFn: () => fetchMerchantOrders({ restaurantId, status: 'PLACED', page: 0, size: 1 }),
    enabled,
    refetchInterval: 15000,
  })
  const recentOrders = useQuery({
    queryKey: ['merchant-overview', 'recent', restaurantId],
    queryFn: () => fetchMerchantOrders({ restaurantId, page: 0, size: 5 }),
    enabled,
    refetchInterval: 15000,
  })
  const topItem = useQuery({
    queryKey: ['merchant-overview', 'top', restaurantId, today],
    queryFn: () => fetchTopItemsReport({ restaurantId: restaurantId!, from: localDate(-6), to: today, limit: 1 }),
    enabled,
  })
  const vouchers = useQuery({
    queryKey: ['merchant-overview', 'vouchers'],
    queryFn: () => fetchMerchantVouchers({ status: 'ACTIVE', page: 0, size: 100 }),
    enabled,
  })

  if (!selectedBranch) {
    return (
      <div className="flex min-h-[60vh] flex-col items-center justify-center gap-4 text-gray-500">
        <p className="text-4xl">🏪</p>
        <p className="font-medium">Chưa chọn chi nhánh</p>
        <button
          onClick={() => navigate('/merchant/branch')}
          className="rounded-lg bg-orange-500 px-5 py-2 text-sm font-medium text-white hover:bg-orange-600"
        >
          Chọn chi nhánh
        </button>
      </div>
    )
  }

  const deliveredToday = revenueToday.data?.data.reduce((sum, d) => sum + d.orderCount, 0) ?? 0
  const revenueValue = revenueToday.data?.totalRevenue ?? 0
  const waitingCount = waitingOrders.data?.totalItems ?? 0
  const activeVouchers = (vouchers.data?.items ?? []).filter(
    (v) => v.restaurantId === null || v.restaurantId === restaurantId,
  ).length
  const best = topItem.data?.data?.[0]
  const bestName = best ? best.itemName ?? best.name ?? '—' : '—'
  const bestQty = best ? best.quantitySold ?? best.quantity ?? 0 : 0
  const openTag = OPEN_STATUS_TAG[selectedBranch.openStatus] ?? OPEN_STATUS_TAG.CLOSED

  const columns = [
    {
      title: 'Mã đơn',
      dataIndex: 'code',
      key: 'code',
      render: (code: string) => <Text strong code>{code}</Text>,
    },
    {
      title: 'Thời gian',
      dataIndex: 'createdAt',
      key: 'createdAt',
      render: (t: string) => (
        <Text type="secondary">
          {new Date(t).toLocaleString('vi-VN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit' })}
        </Text>
      ),
    },
    {
      title: 'Món ăn',
      key: 'items',
      render: (_: unknown, o: MerchantOrderSummary) =>
        o.items?.length ? o.items.map((i) => `${i.quantity}x ${i.name}`).join(', ') : `${o.itemCount} món`,
    },
    {
      title: 'Tổng tiền',
      dataIndex: 'totalAmount',
      key: 'totalAmount',
      render: (val: number) => <Text strong style={{ color: '#fa541c' }}>{formatVnd(val)}</Text>,
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      render: (st: OrderStatus) => <Tag color={ORDER_STATUS_COLOR[st] ?? 'default'}>{statusLabel(st)}</Tag>,
    },
  ]

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 20 }}>
      {/* Thông tin chi nhánh đang chọn */}
      <Card variant="borderless" style={{ borderRadius: 10, background: 'linear-gradient(135deg, #fff7ed 0%, #ffedd5 100%)' }}>
        <Row justify="space-between" align="middle" gutter={[12, 12]}>
          <Col>
            <Space align="center" size="middle">
              <Badge status={selectedBranch.openStatus === 'OPEN' ? 'processing' : 'default'} color={selectedBranch.openStatus === 'OPEN' ? '#52c41a' : undefined} />
              <div>
                <Title level={4} style={{ margin: 0, color: '#9a3412' }}>
                  {selectedBranch.name}
                </Title>
                <Text style={{ color: '#c2410c', fontSize: 13 }}>
                  {selectedBranch.address} | Trạng thái: <Tag color={openTag.color}>{openTag.label}</Tag>
                </Text>
              </div>
            </Space>
          </Col>
          <Col>
            <Button type="primary" style={{ background: '#ea580c', borderColor: '#ea580c' }} onClick={() => navigate('/merchant/orders')}>
              Xem bảng đơn hàng realtime
            </Button>
          </Col>
        </Row>
      </Card>

      {/* 4 Thẻ chỉ số kinh doanh */}
      <Row gutter={[16, 16]}>
        <Col xs={24} sm={12} lg={6}>
          <Card variant="borderless" style={cardStyle} loading={waitingOrders.isLoading || revenueToday.isLoading}>
            <Statistic
              title={<Text style={{ color: '#64748b' }}>Đơn chờ xác nhận</Text>}
              value={waitingCount}
              prefix={<ShoppingOutlined style={{ color: '#ea580c', marginRight: 8 }} />}
              suffix={<Text type="secondary" style={{ fontSize: 12 }}>({deliveredToday} đơn hoàn thành hôm nay)</Text>}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card variant="borderless" style={cardStyle} loading={revenueToday.isLoading}>
            <Statistic
              title={<Text style={{ color: '#64748b' }}>Doanh thu hôm nay</Text>}
              value={revenueValue}
              formatter={(v) => formatVnd(Number(v))}
              prefix={<DollarOutlined style={{ color: '#16a34a', marginRight: 8 }} />}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card variant="borderless" style={cardStyle} loading={vouchers.isLoading}>
            <Statistic
              title={<Text style={{ color: '#64748b' }}>Voucher quán đang chạy</Text>}
              value={activeVouchers}
              prefix={<TagOutlined style={{ color: '#2563eb', marginRight: 8 }} />}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card variant="borderless" style={cardStyle} loading={topItem.isLoading}>
            <Statistic
              title={<Text style={{ color: '#64748b' }}>Món bán chạy (7 ngày)</Text>}
              value={bestName}
              prefix={<FireOutlined style={{ color: '#dc2626', marginRight: 8 }} />}
              suffix={best ? <Text type="secondary" style={{ fontSize: 12 }}>({bestQty} phần)</Text> : undefined}
              styles={{ content: { fontSize: 18 } }}
            />
          </Card>
        </Col>
      </Row>

      {/* Lối tắt quản lý nhanh */}
      <Card title={<Text strong>Khu vực quản lý nghiệp vụ</Text>} variant="borderless" style={cardStyle}>
        <Row gutter={[16, 16]}>
          {[
            { path: '/merchant/orders', color: '#ea580c', title: 'Quản lý Đơn hàng', desc: 'Nhận đơn mới, từ chối, chuyển trạng thái chế biến, cập nhật realtime' },
            { path: '/merchant/vouchers', color: '#2563eb', title: 'Voucher riêng của quán', desc: 'Tạo mã ưu đãi dành riêng cho khách hàng đặt món tại quán' },
            { path: '/merchant/revenue', color: '#16a34a', title: 'Báo cáo Doanh thu', desc: 'Thống kê theo ngày/tuần và dự báo doanh thu 7 ngày tới' },
          ].map((s) => (
            <Col xs={24} sm={8} key={s.path}>
              <Card size="small" hoverable onClick={() => navigate(s.path)} style={{ borderLeft: `4px solid ${s.color}`, borderRadius: 8 }}>
                <Title level={5} style={{ margin: 0 }}>
                  {s.title}
                </Title>
                <Paragraph type="secondary" style={{ margin: '6px 0 0', fontSize: 13 }}>
                  {s.desc}
                </Paragraph>
                <Button type="link" size="small" style={{ padding: 0, marginTop: 8 }}>
                  Đi tới trang <ArrowRightOutlined />
                </Button>
              </Card>
            </Col>
          ))}
        </Row>
      </Card>

      {/* Đơn hàng gần nhất */}
      <Card title={<Text strong>Đơn hàng gần đây của quán</Text>} variant="borderless" style={cardStyle}>
        <Table
          rowKey="id"
          dataSource={recentOrders.data?.items ?? []}
          columns={columns}
          loading={recentOrders.isLoading}
          pagination={false}
          size="middle"
          scroll={{ x: 640 }}
          locale={{ emptyText: <Empty description="Chưa có đơn hàng nào" /> }}
          onRow={() => ({ onClick: () => navigate('/merchant/orders'), style: { cursor: 'pointer' } })}
        />
      </Card>
    </div>
  )
}

export default MerchantOverviewPage
