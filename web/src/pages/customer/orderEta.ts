import type { OrderEta, PriceBreakdown } from '../../api/orders'

// Thoi gian giao du kien do AI du doan (tuan 8): chu hien o trang thanh toan va trang theo doi don

export type EtaView = {
  tone: 'normal' | 'late' | 'done'
  headline: string
  detail: string
  note: string | null // cach du doan (mo hinh Ridge hay cong thuc), hien chu nho ben duoi
}

type PreviewEta = Pick<PriceBreakdown, 'estimatedMinutes' | 'estimatedMinutesLow' | 'estimatedMinutesHigh'>

// "26–38 phút"; null khi server khong gui (gio trong hoac backend cu)
export function previewEtaText(preview: PreviewEta): string | null {
  const { estimatedMinutesLow: low, estimatedMinutesHigh: high } = preview
  if (low == null || high == null) return null
  return `${low}–${high} phút`
}

// "2026-12-09T11:14:50" -> "11:14". Doc thang gio trong chuoi (gio cua he thong), khong doi mui gio.
function clockTime(value: string | null): string | null {
  const match = value?.match(/T(\d{2}):(\d{2})/)
  return match ? `${match[1]}:${match[2]}` : null
}

export function describeOrderEta(eta: OrderEta): EtaView | null {
  const { lowMinutes: low, highMinutes: high } = eta
  if (eta.estimatedMinutes == null || low == null || high == null) return null
  const range = `${low}–${high} phút`
  const note = eta.methodLabel

  if (eta.status === 'DELIVERED') {
    const actual = eta.actualMinutes
    if (actual == null) return null
    const verdict = actual < low ? 'Nhanh hơn dự kiến' : actual > high ? 'Chậm hơn dự kiến' : 'Đúng dự kiến'
    return { tone: 'done', headline: `Đã giao sau ${actual} phút`, detail: `${verdict} (${range})`, note }
  }

  const clock = clockTime(eta.estimatedDeliveryAt)
  if (!eta.active || clock == null) return null
  if (eta.late) {
    return {
      tone: 'late',
      headline: `Đơn đang trễ hơn dự kiến (${clock})`,
      detail: 'Quán và tài xế vẫn đang xử lý đơn của bạn.',
      note,
    }
  }
  const left = eta.remainingMinutes ? `Còn khoảng ${eta.remainingMinutes} phút` : 'Sắp giao tới'
  return { tone: 'normal', headline: `Dự kiến giao lúc ${clock}`, detail: `${left} (dự đoán ${range} từ lúc đặt)`, note }
}
