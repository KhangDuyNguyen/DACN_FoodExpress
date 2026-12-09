import type { ComboRequest } from '../../api/merchant'
import type { ComboDTO } from '../../api/restaurants'

// Giới hạn giống backend (ComboRequest, ComboItemRequest)
export const MAX_COMBO_ITEMS = 20
export const MAX_ITEM_QUANTITY = 20

export interface ComboPart {
  menuItemId: number
  quantity: number
}

// Dữ liệu form thêm/sửa combo của chủ quán
export interface ComboFormState {
  name: string
  description: string
  price: number
  imageUrl: string
  isAvailable: boolean
  items: ComboPart[]
}

export function emptyComboForm(): ComboFormState {
  return { name: '', description: '', price: 0, imageUrl: '', isAvailable: true, items: [] }
}

export function comboFormFromDTO(combo: ComboDTO): ComboFormState {
  return {
    name: combo.name,
    description: combo.description ?? '',
    price: combo.price,
    imageUrl: combo.imageUrl ?? '',
    isAvailable: combo.enabled,
    items: combo.items.map((i) => ({ menuItemId: i.menuItemId, quantity: i.quantity })),
  }
}

// Đặt số phần của 1 món trong combo: 0 thì bỏ món, món mới thêm vào cuối. Giữ trong giới hạn của backend.
export function setPartQuantity(parts: ComboPart[], menuItemId: number, quantity: number): ComboPart[] {
  const q = Math.min(MAX_ITEM_QUANTITY, Math.max(0, Math.floor(quantity)))
  const exists = parts.some((p) => p.menuItemId === menuItemId)
  if (q === 0) return parts.filter((p) => p.menuItemId !== menuItemId)
  if (exists) return parts.map((p) => (p.menuItemId === menuItemId ? { ...p, quantity: q } : p))
  if (parts.length >= MAX_COMBO_ITEMS) return parts
  return [...parts, { menuItemId, quantity: q }]
}

// Lỗi đầu tiên cần sửa trước khi lưu, null khi hợp lệ
export function validateComboForm(form: ComboFormState): string | null {
  if (!form.name.trim()) return 'Nhập tên combo'
  if (form.name.trim().length > 150) return 'Tên combo tối đa 150 ký tự'
  if (!Number.isFinite(form.price) || form.price <= 0) return 'Nhập giá combo lớn hơn 0'
  if (form.items.length === 0) return 'Chọn ít nhất 1 món cho combo'
  return null
}

export function toComboRequest(form: ComboFormState): ComboRequest {
  return {
    name: form.name.trim(),
    description: form.description.trim() || null,
    price: Math.round(form.price),
    imageUrl: form.imageUrl.trim() || null,
    isAvailable: form.isAvailable,
    items: form.items.map((p) => ({ menuItemId: p.menuItemId, quantity: p.quantity })),
  }
}

// Tổng giá gọi lẻ các món đã chọn, để chủ quán so với giá combo
export function partsSingleTotal(parts: ComboPart[], priceOf: (menuItemId: number) => number | undefined): number {
  return parts.reduce((sum, p) => sum + (priceOf(p.menuItemId) ?? 0) * p.quantity, 0)
}
