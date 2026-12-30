import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Button, Popconfirm, Table, Typography, message } from 'antd'
import type { ColumnsType } from 'antd/es/table'
import { useState } from 'react'
import { getApiError } from '../../api/apiError'
import {
  vietQrDemo,
  fetchVietQrTransfers,
  markVietQrTransferReturned,
  VIETQR_TRANSFER_PAGE_SIZE,
  vietQrTransfersQueryKey,
  type VietQrTransfer,
} from '../../api/payments'
import { vietnamTime } from '../../utils/vietnamTime.ts'

// Tab "Chuyen khoan can xu ly" trong Don toan san (Khang, tuan 11): tien VietQR khong khop don, va don da tra tien
// roi bi huy. SePay khong hoan tien ho va khong cho biet tai khoan nguoi chuyen, nen admin goi khach roi tu chuyen tra.

function vnd(amount: number) {
  return `${amount.toLocaleString('vi-VN')}đ`
}

export default function VietQrTransfers() {
  const queryClient = useQueryClient()
  const [page, setPage] = useState(0)
  const transfers = useQuery({
    queryKey: [...vietQrTransfersQueryKey, page],
    queryFn: () => fetchVietQrTransfers(page),
    placeholderData: keepPreviousData,
  })

  const returnMutation = useMutation({
    mutationFn: markVietQrTransferReturned,
    // Khong tra ve message.success(): no chi xong khi thong bao tat (3 giay), React Query se doi roi moi tai lai bang
    onSuccess: () => {
      message.success(vietQrDemo ? 'Đã mô phỏng hoàn tiền' : 'Đã ghi nhận trả lại tiền')
    },
    onError: (error) => {
      message.error(getApiError(error).message)
    },
    // Loi cung tai lai: thuong la admin khac vua xu ly khoan nay. Don da huy doi sang "da hoan tien"
    onSettled: () => {
      setPage(0)
      queryClient.invalidateQueries({ queryKey: vietQrTransfersQueryKey })
      queryClient.invalidateQueries({ queryKey: ['admin-order'] })
    },
  })

  const columns: ColumnsType<VietQrTransfer> = [
    { title: 'Tiền vào lúc', dataIndex: 'transferredAt', render: vietnamTime },
    { title: 'Số tiền', dataIndex: 'amount', align: 'right', render: vnd },
    {
      title: 'Nội dung chuyển khoản',
      key: 'content',
      render: (_, t) => (
        <span>
          {t.content || '(trống)'}
          {t.referenceCode && (
            <>
              <br />
              <Typography.Text type="secondary">Mã tham chiếu: {t.referenceCode}</Typography.Text>
            </>
          )}
        </span>
      ),
    },
    { title: 'Đơn', dataIndex: 'orderCode', render: (code: string | null) => code ?? '—' },
    {
      title: 'Khách',
      key: 'customer',
      render: (_, t) =>
        t.customerPhone ? (
          <span>
            {t.customerName}
            <br />
            <Typography.Text type="secondary" className="whitespace-nowrap">
              {t.customerPhone}
            </Typography.Text>
          </span>
        ) : (
          '—'
        ),
    },
    { title: 'Lý do', dataIndex: 'reason' },
    {
      title: '',
      key: 'action',
      // Ghim ben phai: man hinh hep thi bang cuon ngang, nut van phai thay duoc
      fixed: 'right',
      render: (_, t) => (
        <Popconfirm
          title={vietQrDemo ? `Mô phỏng hoàn ${vnd(t.amount)}?` : `Bạn đã chuyển trả ${vnd(t.amount)} cho khách?`}
          description={vietQrDemo ? 'Chỉ cập nhật giao dịch thử nghiệm. Không chuyển tiền thật.' : 'Hệ thống không tự chuyển tiền. Chỉ bấm khi ngân hàng báo chuyển xong.'}
          okText={vietQrDemo ? 'Xác nhận mô phỏng' : 'Đã chuyển trả'}
          cancelText="Chưa"
          onConfirm={() => returnMutation.mutate(t.id)}
        >
          <Button size="small" loading={returnMutation.isPending && returnMutation.variables === t.id}>
            {vietQrDemo ? 'Mô phỏng hoàn tiền' : 'Đã trả lại tiền'}
          </Button>
        </Popconfirm>
      ),
    },
  ]

  return (
    <>
      <Typography.Paragraph type="secondary">
        {vietQrDemo ? 'SePay Test Mode. Không liên hệ khách hoặc chuyển tiền thật.' :
          'Gọi khách để hỏi số tài khoản, chuyển trả bằng ứng dụng ngân hàng, rồi bấm Đã trả lại tiền. Khoản không có mã đơn thì tìm người chuyển theo mã tham chiếu trong sao kê.'}
      </Typography.Paragraph>
      {transfers.isError && <Typography.Text type="danger">{getApiError(transfers.error).message}</Typography.Text>}
      <Table
        rowKey="id"
        columns={columns}
        dataSource={transfers.data?.items ?? []}
        loading={transfers.isFetching}
        scroll={{ x: 960 }}
        tableLayout="auto"
        locale={{ emptyText: 'Không có khoản nào cần trả lại' }}
        pagination={{
          current: page + 1,
          pageSize: VIETQR_TRANSFER_PAGE_SIZE,
          total: transfers.data?.totalItems ?? 0,
          showSizeChanger: false,
          onChange: (next) => setPage(next - 1),
        }}
      />
    </>
  )
}
