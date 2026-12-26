import React, { useMemo, useState } from 'react'
import {
  Alert,
  Breadcrumb,
  Button,
  Card,
  Col,
  Collapse,
  Descriptions,
  Drawer,
  Empty,
  Form,
  Input,
  Modal,
  Row,
  Select,
  Space,
  Statistic,
  Steps,
  Table,
  Tabs,
  Tag,
  Typography,
  message,
} from 'antd'
import {
  ArrowLeftOutlined,
  BookOutlined,
  CarOutlined,
  CheckCircleOutlined,
  ClockCircleOutlined,
  CloseCircleOutlined,
  CustomerServiceOutlined,
  ExclamationCircleOutlined,
  EyeOutlined,
  InboxOutlined,
  PlusOutlined,
  ReloadOutlined,
  SafetyCertificateOutlined,
  ShopOutlined,
  ShoppingOutlined,
  SyncOutlined,
  ToolOutlined,
  WalletOutlined,
} from '@ant-design/icons'
import type { ColumnsType } from 'antd/es/table'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router-dom'
import { getApiError } from '../../api/apiError'
import { fetchMerchantOrders } from '../../api/merchantOrders'
import { statusLabel, type MerchantOrderSummary } from '../../api/orders'
import {
  createSupportTicket,
  fetchMySupportTickets,
  type SupportTicket,
  type SupportTicketStatus,
} from '../../api/support'
import { vietnamTime } from '../../utils/vietnamTime'
import { useBranch } from './MerchantBranchContext'

const { Title, Text, Paragraph } = Typography
const { TextArea } = Input

const CARD_STYLE: React.CSSProperties = {
  borderRadius: 10,
  boxShadow: '0 1px 4px rgba(0,0,0,0.06)',
}

const STATUS_CONFIG: Record<
  SupportTicketStatus,
  { label: string; color: string; icon: React.ReactNode }
> = {
  OPEN: {
    label: 'Chờ tiếp nhận',
    color: 'processing',
    icon: <ClockCircleOutlined />,
  },
  IN_PROGRESS: {
    label: 'Đang xử lý',
    color: 'warning',
    icon: <SyncOutlined spin />,
  },
  RESOLVED: {
    label: 'Đã giải quyết',
    color: 'success',
    icon: <CheckCircleOutlined />,
  },
  CLOSED: {
    label: 'Đã đóng',
    color: 'default',
    icon: <CloseCircleOutlined />,
  },
}

const STATUS_TABS: { key: 'ALL' | SupportTicketStatus; label: string }[] = [
  { key: 'ALL', label: 'Tất cả' },
  { key: 'OPEN', label: 'Chờ tiếp nhận' },
  { key: 'IN_PROGRESS', label: 'Đang xử lý' },
  { key: 'RESOLVED', label: 'Đã giải quyết' },
  { key: 'CLOSED', label: 'Đã đóng' },
]

interface TicketCategory {
  key: string
  label: string
  prefix: string
  urgent: boolean
  color: string
  bg: string
  description: string
  subjectHint: string
  descriptionTemplate: string
  icon: React.ReactNode
}

const TICKET_CATEGORIES: TicketCategory[] = [
  {
    key: 'DRIVER_NO_SHOW',
    label: 'Tài xế không đến lấy món',
    prefix: '[KHẨN CẤP - Tài xế]',
    urgent: true,
    color: '#b91c1c',
    bg: '#fef2f2',
    description: 'Báo gấp khi món đã sẵn sàng nhưng quá 15 phút chưa có tài xế đến nhận.',
    subjectHint: 'Ví dụ: Đơn đã xong nhưng tài xế chưa đến nhận',
    descriptionTemplate:
      'Thời điểm món hoàn tất: ...\nSố phút đã chờ tài xế: ...\nTình trạng bảo quản món hiện tại: ...\nĐề xuất hỗ trợ: Điều phối tài xế thay thế.',
    icon: <CarOutlined style={{ fontSize: 18, color: '#b91c1c' }} />,
  },
  {
    key: 'CANCELLED_AFTER_COOKED',
    label: 'Khách hủy đơn đã chế biến',
    prefix: '[KHẨN CẤP - Bồi hoàn]',
    urgent: true,
    color: '#c2410c',
    bg: '#fff7ed',
    description: 'Yêu cầu xem xét bồi hoàn thiệt hại khi khách hủy sau lúc quán đã nấu xong.',
    subjectHint: 'Ví dụ: Khách hủy đơn khi quán đã chế biến và đóng gói xong',
    descriptionTemplate:
      'Thời điểm quán nhận đơn: ...\nThời điểm hoàn tất chế biến: ...\nCác món đã chuẩn bị xong: ...\nChi phí ước tính cần đối soát bồi hoàn: ...',
    icon: <ExclamationCircleOutlined style={{ fontSize: 18, color: '#c2410c' }} />,
  },
  {
    key: 'PAYMENT_RECONCILE',
    label: 'Đối soát thanh toán',
    prefix: '[Đối soát thanh toán]',
    urgent: false,
    color: '#1d4ed8',
    bg: '#eff6ff',
    description: 'Kiểm tra chênh lệch doanh thu, đơn VNPay/MoMo, voucher hoặc kỳ chuyển khoản.',
    subjectHint: 'Ví dụ: Cần đối soát chênh lệch doanh thu tuần này',
    descriptionTemplate:
      'Kỳ đối soát / ngày phát sinh: ...\nSố tiền hệ thống ghi nhận: ...\nSố tiền thực tế / dự kiến: ...\nGhi chú thêm: ...',
    icon: <WalletOutlined style={{ fontSize: 18, color: '#1d4ed8' }} />,
  },
  {
    key: 'DEVICE_APP',
    label: 'Sự cố thiết bị / ứng dụng',
    prefix: '[Thiết bị & Hệ thống]',
    urgent: false,
    color: '#15803d',
    bg: '#f0fdf4',
    description: 'Lỗi không nhận chuông đơn realtime, kẹt trạng thái menu hoặc lỗi đăng nhập.',
    subjectHint: 'Ví dụ: Không nhận được thông báo âm thanh khi có đơn mới',
    descriptionTemplate:
      'Thiết bị / trình duyệt đang dùng: ...\nThời điểm xảy ra lỗi: ...\nMô tả biểu hiện lỗi: ...\nĐã thử tải lại trang / đăng nhập lại chưa: ...',
    icon: <ToolOutlined style={{ fontSize: 18, color: '#15803d' }} />,
  },
]

const OTHER_CATEGORY_KEY = 'OTHER'

const OPERATION_GUIDES = [
  {
    key: 'packaging',
    label: (
      <Space>
        <InboxOutlined style={{ color: '#15803d' }} />
        <Text strong>Quy chuẩn đóng gói thực phẩm an toàn</Text>
      </Space>
    ),
    children: (
      <ul style={{ margin: 0, paddingLeft: 20, color: '#334155', lineHeight: 1.8 }}>
        <li>Tách riêng món nước và đồ khô; dán băng keo kín miệng hộp, túi súp để tránh tràn khi di chuyển.</li>
        <li>Đồ nóng và đồ lạnh/đá viên phải đóng ở hai túi riêng biệt để giữ nhiệt độ và chất lượng món.</li>
        <li>Kiểm tra đủ muỗng, đũa, nước chấm, khăn giấy theo ghi chú khách hàng trước khi niêm phong.</li>
        <li>Dán tem niêm phong và ghi rõ mã đơn hàng bên ngoài túi để tài xế không lấy nhầm đơn.</li>
      </ul>
    ),
  },
  {
    key: 'handover',
    label: (
      <Space>
        <CarOutlined style={{ color: '#1d4ed8' }} />
        <Text strong>Quy trình bàn giao đơn cho tài xế</Text>
      </Space>
    ),
    children: (
      <ul style={{ margin: 0, paddingLeft: 20, color: '#334155', lineHeight: 1.8 }}>
        <li>Chỉ chuyển trạng thái đơn sang <strong>Chờ lấy món</strong> khi toàn bộ món đã đóng gói hoàn tất.</li>
        <li>Đối chiếu 4 ký tự cuối của mã đơn với màn hình ứng dụng tài xế trước khi giao túi.</li>
        <li>Nếu tài xế chưa đến sau 15 phút kể từ lúc sẵn sàng, gửi ticket <strong>Tài xế không đến lấy món</strong> kèm mã đơn.</li>
      </ul>
    ),
  },
  {
    key: 'compensation',
    label: (
      <Space>
        <SafetyCertificateOutlined style={{ color: '#c2410c' }} />
        <Text strong>Điều kiện & theo dõi tiến độ bồi hoàn thiệt hại đơn hàng</Text>
      </Space>
    ),
    children: (
      <ul style={{ margin: 0, paddingLeft: 20, color: '#334155', lineHeight: 1.8 }}>
        <li>Chụp ảnh món đã chế biến xong và hóa đơn/phiếu bếp ngay khi phát hiện đơn bị hủy bất thường.</li>
        <li>Gửi ticket trong mục <strong>Khách hủy đơn đã chế biến</strong> và gắn đúng đơn hàng liên quan.</li>
        <li>Tiến độ xử lý được cập nhật trực tiếp qua trạng thái ticket: <strong>Chờ tiếp nhận</strong> → <strong>Đang xử lý</strong> → <strong>Đã giải quyết</strong>.</li>
        <li>Khi Ban quản trị hoàn tất đối soát và phản hồi, ticket sẽ chuyển sang trạng thái <strong>Đã giải quyết</strong> hoặc <strong>Đã đóng</strong>.</li>
      </ul>
    ),
  },
]

interface TicketFormValues {
  category: string
  subject: string
  orderId?: number
  description?: string
}

function getProgressStep(status: SupportTicketStatus): number {
  switch (status) {
    case 'OPEN':
      return 1
    case 'IN_PROGRESS':
      return 2
    case 'RESOLVED':
      return 3
    case 'CLOSED':
      return 3
    default:
      return 0
  }
}

function isUrgentTicket(subject: string): boolean {
  return subject.toUpperCase().includes('KHẨN CẤP')
}

function formatVnd(value: number): string {
  return `${Math.round(value).toLocaleString('vi-VN')} ₫`
}

export const MerchantSupportPage: React.FC = () => {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { selectedBranch } = useBranch()
  const restaurantId = selectedBranch?.id

  const [activeTab, setActiveTab] = useState<'ALL' | SupportTicketStatus>('ALL')
  const [page, setPage] = useState<number>(0)
  const [pageSize, setPageSize] = useState<number>(10)

  // Modal tạo ticket
  const [isCreateOpen, setIsCreateOpen] = useState<boolean>(false)
  const [submitError, setSubmitError] = useState<string | null>(null)
  const [form] = Form.useForm<TicketFormValues>()

  // Drawer xem chi tiết ticket
  const [selectedTicket, setSelectedTicket] = useState<SupportTicket | null>(null)

  const statusParam = activeTab === 'ALL' ? undefined : activeTab

  // Danh sách ticket của chủ quán đang đăng nhập
  const ticketsQuery = useQuery({
    queryKey: ['merchant-support', 'list', statusParam ?? 'ALL', page, pageSize],
    queryFn: () =>
      fetchMySupportTickets({
        status: statusParam,
        page,
        size: pageSize,
      }),
  })

  // Số lượng chính xác theo từng trạng thái từ server
  const allCountQuery = useQuery({
    queryKey: ['merchant-support', 'count', 'ALL'],
    queryFn: () => fetchMySupportTickets({ page: 0, size: 1 }),
  })
  const openCountQuery = useQuery({
    queryKey: ['merchant-support', 'count', 'OPEN'],
    queryFn: () => fetchMySupportTickets({ status: 'OPEN', page: 0, size: 1 }),
  })
  const inProgressCountQuery = useQuery({
    queryKey: ['merchant-support', 'count', 'IN_PROGRESS'],
    queryFn: () => fetchMySupportTickets({ status: 'IN_PROGRESS', page: 0, size: 1 }),
  })
  const resolvedCountQuery = useQuery({
    queryKey: ['merchant-support', 'count', 'RESOLVED'],
    queryFn: () => fetchMySupportTickets({ status: 'RESOLVED', page: 0, size: 1 }),
  })

  // Lấy đơn hàng gần đây của quán (nếu chưa chọn chi nhánh -> lấy tất cả chi nhánh của chủ quán)
  const ordersQuery = useQuery({
    queryKey: ['merchant-support', 'orders', restaurantId ?? 'ALL'],
    queryFn: () =>
      fetchMerchantOrders({
        restaurantId,
        page: 0,
        size: 50,
      }),
  })

  const orderMap = useMemo(() => {
    const map = new Map<number, MerchantOrderSummary>()
    for (const order of ordersQuery.data?.items ?? []) {
      map.set(order.id, order)
    }
    return map
  }, [ordersQuery.data?.items])

  const selectedCategoryKey = Form.useWatch('category', form)
  const selectedCategory = useMemo(
    () => TICKET_CATEGORIES.find((c) => c.key === selectedCategoryKey),
    [selectedCategoryKey],
  )

  const createMutation = useMutation({
    mutationFn: createSupportTicket,
    onSuccess: (created) => {
      message.success(`Đã gửi yêu cầu hỗ trợ #${created.id} tới Ban quản trị Food Express.`)
      setIsCreateOpen(false)
      setSubmitError(null)
      form.resetFields()
      setActiveTab('ALL')
      setPage(0)
      void queryClient.invalidateQueries({ queryKey: ['merchant-support'] })
    },
    onError: (err) => {
      // Giữ nguyên dữ liệu người dùng đã nhập khi gửi thất bại
      setSubmitError(getApiError(err).message || 'Không thể gửi yêu cầu hỗ trợ. Vui lòng thử lại.')
    },
  })

  const openCreateModal = (preset?: TicketCategory) => {
    setSubmitError(null)
    form.resetFields()
    if (preset) {
      form.setFieldsValue({
        category: preset.key,
        subject: '',
        description: preset.descriptionTemplate,
      })
    } else {
      form.setFieldsValue({
        category: OTHER_CATEGORY_KEY,
      })
    }
    setIsCreateOpen(true)
  }

  const handleCloseModal = () => {
    if (createMutation.isPending) return
    setIsCreateOpen(false)
    setSubmitError(null)
  }

  const handleCategoryChange = (nextKey: string) => {
    const preset = TICKET_CATEGORIES.find((c) => c.key === nextKey)
    const currentDesc = (form.getFieldValue('description') ?? '').trim()
    const isTemplateOrEmpty =
      !currentDesc || TICKET_CATEGORIES.some((c) => c.descriptionTemplate.trim() === currentDesc)
    if (isTemplateOrEmpty) {
      form.setFieldValue('description', preset ? preset.descriptionTemplate : '')
    }
  }

  const handleSubmit = (values: TicketFormValues) => {
    const preset = TICKET_CATEGORIES.find((c) => c.key === values.category)
    const rawSubject = values.subject.trim()
    if (!rawSubject) {
      setSubmitError('Vui lòng nhập tiêu đề yêu cầu hỗ trợ.')
      return
    }

    const prefix = preset?.prefix ?? ''
    const hasPrefix = prefix && rawSubject.toUpperCase().startsWith(prefix.toUpperCase())
    const fullSubject = (prefix && !hasPrefix ? `${prefix} ${rawSubject}` : rawSubject).slice(0, 200)

    const branchHeader = selectedBranch
      ? `Chi nhánh: ${selectedBranch.name} (ID: ${selectedBranch.id})`
      : undefined
    const cleanDescription = values.description?.trim() ?? ''
    const fullDescription = [branchHeader, cleanDescription].filter(Boolean).join('\n\n')

    setSubmitError(null)
    createMutation.mutate({
      subject: fullSubject,
      description: fullDescription || undefined,
      orderId: values.orderId ?? null,
    })
  }

  const handleRefreshAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['merchant-support'] })
  }

  const tickets = ticketsQuery.data?.items ?? []
  const totalItems = ticketsQuery.data?.totalItems ?? 0

  const renderStatusTag = (status: SupportTicketStatus) => {
    const config = STATUS_CONFIG[status] ?? {
      label: status,
      color: 'default',
      icon: null,
    }
    return (
      <Tag color={config.color} icon={config.icon}>
        {config.label}
      </Tag>
    )
  }

  const columns: ColumnsType<SupportTicket> = [
    {
      title: 'Mã',
      dataIndex: 'id',
      key: 'id',
      width: 82,
      render: (id: number) => (
        <Text code strong>
          #{id}
        </Text>
      ),
    },
    {
      title: 'Tiêu đề & Nội dung',
      key: 'subject',
      width: 320,
      render: (_, record) => (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
          <Space size={6} wrap>
            {isUrgentTicket(record.subject) && (
              <Tag color="error" style={{ marginInlineEnd: 0 }}>
                Khẩn cấp
              </Tag>
            )}
            <Text strong style={{ fontSize: 14, color: '#0f172a' }}>
              {record.subject}
            </Text>
          </Space>
          {record.description && (
            <Paragraph
              type="secondary"
              ellipsis={{ rows: 2 }}
              style={{ margin: 0, fontSize: 12 }}
            >
              {record.description}
            </Paragraph>
          )}
        </div>
      ),
    },
    {
      title: 'Đơn hàng',
      key: 'order',
      width: 150,
      render: (_, record) => {
        const orderId = record.orderId ?? record.order_id
        if (!orderId) return <Text type="secondary">—</Text>
        const linkedOrder = orderMap.get(orderId)
        return (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 2 }}>
            <Tag color="purple" icon={<ShoppingOutlined />} style={{ width: 'fit-content' }}>
              {linkedOrder ? linkedOrder.code : `Đơn #${orderId}`}
            </Tag>
            {linkedOrder && (
              <Text type="secondary" style={{ fontSize: 11 }}>
                {statusLabel(linkedOrder.status)} · {formatVnd(linkedOrder.totalAmount)}
              </Text>
            )}
          </div>
        )
      },
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      width: 140,
      align: 'center',
      render: (status: SupportTicketStatus) => renderStatusTag(status),
    },
    {
      title: 'Thời gian gửi',
      key: 'createdAt',
      width: 155,
      render: (_, record) => (
        <Text type="secondary" style={{ fontSize: 12 }}>
          {vietnamTime(record.createdAt ?? record.created_at ?? null)}
        </Text>
      ),
    },
    {
      title: 'Giải quyết lúc',
      key: 'resolvedAt',
      width: 155,
      render: (_, record) => {
        const resolvedAt = record.resolvedAt ?? record.resolved_at ?? null
        return resolvedAt ? (
          <Text style={{ fontSize: 12, color: '#15803d' }}>{vietnamTime(resolvedAt)}</Text>
        ) : (
          <Text type="secondary">—</Text>
        )
      },
    },
    {
      title: 'Thao tác',
      key: 'actions',
      width: 115,
      align: 'center',
      render: (_, record) => (
        <Button
          size="small"
          icon={<EyeOutlined />}
          onClick={() => setSelectedTicket(record)}
        >
          Chi tiết
        </Button>
      ),
    },
  ]

  const linkedOrderInDrawer = selectedTicket
    ? orderMap.get(selectedTicket.orderId ?? selectedTicket.order_id ?? -1)
    : undefined

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
      {/* Breadcrumb */}
      <Breadcrumb
        items={[
          { title: 'Dashboard Cửa hàng' },
          { title: 'Hỗ trợ cửa hàng' },
        ]}
      />

      {/* Header */}
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'flex-start',
          flexWrap: 'wrap',
          gap: 12,
        }}
      >
        <div>
          <Title level={3} style={{ margin: 0, color: '#0f172a' }}>
            <CustomerServiceOutlined style={{ marginRight: 8, color: '#1677ff' }} />
            Hỗ trợ &amp; Khiếu nại Cửa hàng
          </Title>
          <Paragraph type="secondary" style={{ margin: '4px 0 0' }}>
            Gửi ticket khiếu nại, báo sự cố khẩn cấp về tài xế/đơn hàng, theo dõi tiến độ xử lý bồi hoàn và xem quy chuẩn vận hành.
          </Paragraph>
        </div>

        <Space wrap>
          <Button icon={<ArrowLeftOutlined />} onClick={() => navigate('/merchant')}>
            Tổng quan quán
          </Button>
          <Button
            type="primary"
            icon={<PlusOutlined />}
            onClick={() => openCreateModal()}
          >
            Gửi yêu cầu hỗ trợ
          </Button>
        </Space>
      </div>

      {/* Ngữ cảnh chi nhánh */}
      <Alert
        type={selectedBranch ? 'success' : 'info'}
        showIcon
        icon={<ShopOutlined />}
        title={
          selectedBranch ? (
            <span>
              Đang gắn ngữ cảnh chi nhánh: <strong>{selectedBranch.name}</strong> — danh sách đơn hàng liên kết được lọc theo chi nhánh này.
            </span>
          ) : (
            <span>
              Bạn chưa chọn chi nhánh cụ thể — bạn vẫn có thể gửi ticket và liên kết đơn hàng từ tất cả chi nhánh của mình.{' '}
              <Button
                type="link"
                size="small"
                style={{ paddingInline: 4, height: 'auto' }}
                onClick={() => navigate('/merchant/branch')}
              >
                Chọn chi nhánh
              </Button>
            </span>
          )
        }
      />

      {/* 4 Thẻ thống kê ticket */}
      <Row gutter={[16, 16]}>
        <Col xs={24} sm={12} lg={6}>
          <Card variant="borderless" style={CARD_STYLE} loading={allCountQuery.isLoading}>
            <Statistic
              title={<Text style={{ color: '#475569' }}>Tổng yêu cầu đã gửi</Text>}
              value={allCountQuery.data?.totalItems ?? 0}
              prefix={<CustomerServiceOutlined style={{ color: '#1677ff', marginRight: 6 }} />}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card variant="borderless" style={CARD_STYLE} loading={openCountQuery.isLoading}>
            <Statistic
              title={<Text style={{ color: '#475569' }}>Chờ tiếp nhận</Text>}
              value={openCountQuery.data?.totalItems ?? 0}
              prefix={<ClockCircleOutlined style={{ color: '#1d4ed8', marginRight: 6 }} />}
              styles={{ content: { color: '#1d4ed8' } }}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card variant="borderless" style={CARD_STYLE} loading={inProgressCountQuery.isLoading}>
            <Statistic
              title={<Text style={{ color: '#475569' }}>Đang xử lý</Text>}
              value={inProgressCountQuery.data?.totalItems ?? 0}
              prefix={<SyncOutlined style={{ color: '#b45309', marginRight: 6 }} />}
              styles={{ content: { color: '#b45309' } }}
            />
          </Card>
        </Col>
        <Col xs={24} sm={12} lg={6}>
          <Card variant="borderless" style={CARD_STYLE} loading={resolvedCountQuery.isLoading}>
            <Statistic
              title={<Text style={{ color: '#475569' }}>Đã giải quyết</Text>}
              value={resolvedCountQuery.data?.totalItems ?? 0}
              prefix={<CheckCircleOutlined style={{ color: '#15803d', marginRight: 6 }} />}
              styles={{ content: { color: '#15803d' } }}
            />
          </Card>
        </Col>
      </Row>

      {/* Báo cáo sự cố khẩn cấp & gửi nhanh theo nhóm */}
      <Card
        title={<Text strong>Báo cáo sự cố khẩn cấp &amp; gửi nhanh</Text>}
        variant="borderless"
        style={CARD_STYLE}
      >
        <Row gutter={[12, 12]}>
          {TICKET_CATEGORIES.map((category) => (
            <Col xs={24} sm={12} xl={6} key={category.key}>
              <Card
                size="small"
                hoverable
                role="button"
                tabIndex={0}
                onClick={() => openCreateModal(category)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault()
                    openCreateModal(category)
                  }
                }}
                style={{
                  height: '100%',
                  borderRadius: 8,
                  borderLeft: `4px solid ${category.color}`,
                  background: category.bg,
                }}
              >
                <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                  <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
                    {category.icon}
                    {category.urgent && <Tag color="error" style={{ marginInlineEnd: 0 }}>Khẩn cấp</Tag>}
                  </div>
                  <Text strong style={{ color: '#0f172a', fontSize: 14 }}>
                    {category.label}
                  </Text>
                  <Text style={{ color: '#475569', fontSize: 12 }}>
                    {category.description}
                  </Text>
                </div>
              </Card>
            </Col>
          ))}
        </Row>
      </Card>

      {/* Lỗi tải danh sách */}
      {ticketsQuery.isError && (
        <Alert
          type="error"
          showIcon
          role="alert"
          title="Không thể tải danh sách yêu cầu hỗ trợ"
          description={getApiError(ticketsQuery.error).message}
          action={
            <Button size="small" danger onClick={() => void ticketsQuery.refetch()}>
              Thử lại
            </Button>
          }
        />
      )}

      {/* Bảng ticket hỗ trợ */}
      <Card variant="borderless" style={CARD_STYLE}>
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: 12,
            marginBottom: 8,
          }}
        >
          <Title level={5} style={{ margin: 0 }}>
            Danh sách yêu cầu hỗ trợ &amp; khiếu nại
          </Title>
          <Button
            icon={<ReloadOutlined />}
            loading={ticketsQuery.isFetching}
            onClick={handleRefreshAll}
          >
            Làm mới
          </Button>
        </div>

        <Tabs
          activeKey={activeTab}
          onChange={(key) => {
            setActiveTab(key as 'ALL' | SupportTicketStatus)
            setPage(0)
          }}
          items={STATUS_TABS.map((t) => ({ key: t.key, label: t.label }))}
        />

        <Table
          rowKey="id"
          columns={columns}
          dataSource={tickets}
          loading={ticketsQuery.isLoading}
          scroll={{ x: 960 }}
          locale={{
            emptyText: (
              <Empty
                image={Empty.PRESENTED_IMAGE_SIMPLE}
                description="Chưa có yêu cầu hỗ trợ nào trong mục này"
              >
                <Button type="primary" icon={<PlusOutlined />} onClick={() => openCreateModal()}>
                  Tạo yêu cầu đầu tiên
                </Button>
              </Empty>
            ),
          }}
          pagination={{
            current: page + 1,
            pageSize,
            total: totalItems,
            showSizeChanger: true,
            pageSizeOptions: ['10', '20', '50'],
            showTotal: (total) => `Tổng cộng ${total} yêu cầu`,
            onChange: (nextPage, nextPageSize) => {
              setPage(nextPage - 1)
              setPageSize(nextPageSize)
            },
          }}
        />
      </Card>

      {/* Hướng dẫn vận hành & quy chuẩn đóng gói */}
      <Card
        title={
          <Space>
            <BookOutlined style={{ color: '#1677ff' }} />
            <Text strong>Hướng dẫn vận hành &amp; quy chuẩn đóng gói thực phẩm an toàn</Text>
          </Space>
        }
        variant="borderless"
        style={CARD_STYLE}
      >
        <Collapse items={OPERATION_GUIDES} defaultActiveKey={['packaging']} />
      </Card>

      {/* Modal tạo yêu cầu hỗ trợ */}
      <Modal
        title={
          <Space>
            <CustomerServiceOutlined style={{ color: '#1677ff' }} />
            <span>Gửi yêu cầu hỗ trợ mới</span>
          </Space>
        }
        open={isCreateOpen}
        onCancel={handleCloseModal}
        onOk={() => form.submit()}
        okText="Gửi yêu cầu"
        cancelText="Hủy"
        confirmLoading={createMutation.isPending}
        width={600}
        destroyOnHidden={false}
      >
        {submitError && (
          <Alert
            type="error"
            showIcon
            role="alert"
            title={submitError}
            style={{ marginBottom: 16 }}
          />
        )}

        <Form
          form={form}
          layout="vertical"
          onFinish={handleSubmit}
          initialValues={{ category: OTHER_CATEGORY_KEY }}
          disabled={createMutation.isPending}
        >
          <Form.Item name="category" label="Loại yêu cầu">
            <Select onChange={handleCategoryChange}>
              {TICKET_CATEGORIES.map((category) => (
                <Select.Option key={category.key} value={category.key}>
                  {category.urgent ? `[Khẩn cấp] ${category.label}` : category.label}
                </Select.Option>
              ))}
              <Select.Option value={OTHER_CATEGORY_KEY}>Yêu cầu hỗ trợ khác</Select.Option>
            </Select>
          </Form.Item>

          <Form.Item
            name="subject"
            label="Tiêu đề ngắn gọn"
            rules={[
              { required: true, whitespace: true, message: 'Vui lòng nhập tiêu đề yêu cầu hỗ trợ.' },
              { max: 170, message: 'Tiêu đề tối đa 170 ký tự.' },
            ]}
            extra={
              selectedCategory
                ? `Hệ thống sẽ tự gắn tiền tố "${selectedCategory.prefix}" để Ban quản trị phân loại nhanh.`
                : undefined
            }
          >
            <Input
              maxLength={170}
              showCount
              placeholder={
                selectedCategory?.subjectHint ?? 'Ví dụ: Cần hỗ trợ cập nhật thông tin đối soát cửa hàng'
              }
            />
          </Form.Item>

          <Form.Item
            name="orderId"
            label="Đơn hàng liên quan (tùy chọn)"
            extra={
              ordersQuery.isError
                ? 'Chưa tải được danh sách đơn hàng — bạn vẫn có thể gửi yêu cầu không gắn đơn.'
                : selectedBranch
                  ? `Hiển thị tối đa 50 đơn gần nhất của chi nhánh ${selectedBranch.name}.`
                  : 'Hiển thị tối đa 50 đơn gần nhất từ các chi nhánh của bạn.'
            }
          >
            <Select
              allowClear
              showSearch
              optionFilterProp="label"
              loading={ordersQuery.isLoading}
              placeholder="-- Không gắn với đơn hàng cụ thể --"
              options={(ordersQuery.data?.items ?? []).map((order) => ({
                value: order.id,
                label: `#${order.code} — ${order.restaurantName} (${statusLabel(order.status)} · ${formatVnd(order.totalAmount)})`,
              }))}
            />
          </Form.Item>

          <Form.Item
            name="description"
            label="Mô tả chi tiết"
            rules={[{ max: 4500, message: 'Mô tả tối đa 4500 ký tự.' }]}
          >
            <TextArea
              rows={5}
              maxLength={4500}
              showCount
              placeholder="Mô tả chi tiết thời điểm, tình huống và đề xuất hỗ trợ để Admin kiểm tra nhanh..."
            />
          </Form.Item>
        </Form>
      </Modal>

      {/* Drawer xem chi tiết & tiến độ xử lý */}
      <Drawer
        title={
          <Space>
            <CustomerServiceOutlined style={{ color: '#1677ff' }} />
            <span>Chi tiết yêu cầu #{selectedTicket?.id}</span>
          </Space>
        }
        open={selectedTicket !== null}
        onClose={() => setSelectedTicket(null)}
        size="large"
      >
        {selectedTicket && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 20 }}>
            <Card size="small" title={<Text strong>Tiến độ xử lý &amp; bồi hoàn</Text>}>
              <Steps
                size="small"
                current={getProgressStep(selectedTicket.status)}
                items={[
                  { title: 'Đã gửi' },
                  { title: 'Chờ tiếp nhận' },
                  { title: 'Đang xử lý' },
                  { title: selectedTicket.status === 'CLOSED' ? 'Đã đóng' : 'Đã giải quyết' },
                ]}
              />
            </Card>

            <Descriptions bordered column={1} size="small">
              <Descriptions.Item label="Mã yêu cầu">
                <Text code strong>
                  #{selectedTicket.id}
                </Text>
              </Descriptions.Item>
              <Descriptions.Item label="Trạng thái">
                {renderStatusTag(selectedTicket.status)}
              </Descriptions.Item>
              <Descriptions.Item label="Tiêu đề">
                <Space size={6} wrap>
                  {isUrgentTicket(selectedTicket.subject) && <Tag color="error">Khẩn cấp</Tag>}
                  <Text strong>{selectedTicket.subject}</Text>
                </Space>
              </Descriptions.Item>
              <Descriptions.Item label="Đơn hàng liên quan">
                {selectedTicket.orderId ?? selectedTicket.order_id ? (
                  <Space orientation="vertical" size={2}>
                    <Tag color="purple" icon={<ShoppingOutlined />}>
                      {linkedOrderInDrawer
                        ? `#${linkedOrderInDrawer.code}`
                        : `Đơn #${selectedTicket.orderId ?? selectedTicket.order_id}`}
                    </Tag>
                    {linkedOrderInDrawer && (
                      <Text type="secondary" style={{ fontSize: 12 }}>
                        {linkedOrderInDrawer.restaurantName} · {statusLabel(linkedOrderInDrawer.status)} ·{' '}
                        {formatVnd(linkedOrderInDrawer.totalAmount)}
                      </Text>
                    )}
                    <Button
                      type="link"
                      size="small"
                      style={{ padding: 0, height: 'auto' }}
                      onClick={() => navigate('/merchant/orders')}
                    >
                      Mở bảng đơn hàng realtime
                    </Button>
                  </Space>
                ) : (
                  <Text type="secondary">Không gắn với đơn hàng cụ thể</Text>
                )}
              </Descriptions.Item>
              <Descriptions.Item label="Thời gian gửi">
                {vietnamTime(selectedTicket.createdAt ?? selectedTicket.created_at ?? null)}
              </Descriptions.Item>
              <Descriptions.Item label="Thời gian giải quyết">
                {selectedTicket.resolvedAt ?? selectedTicket.resolved_at ? (
                  <Text style={{ color: '#15803d' }}>
                    {vietnamTime(selectedTicket.resolvedAt ?? selectedTicket.resolved_at ?? null)}
                  </Text>
                ) : (
                  <Text type="secondary">Chưa giải quyết</Text>
                )}
              </Descriptions.Item>
            </Descriptions>

            <Card
              size="small"
              title={<Text strong>Nội dung phản ánh / khiếu nại</Text>}
              style={{ background: '#f8fafc', borderRadius: 8 }}
            >
              <Paragraph style={{ whiteSpace: 'pre-wrap', margin: 0, color: '#1e293b' }}>
                {selectedTicket.description || 'Không có mô tả chi tiết.'}
              </Paragraph>
            </Card>
          </div>
        )}
      </Drawer>
    </div>
  )
}

export default MerchantSupportPage
