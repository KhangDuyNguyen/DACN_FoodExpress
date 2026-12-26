import { api } from './client'

// 1 tuy chon da chon cua 1 dong trong gio (ten, gia, trang thai la gia tri HIEN TAI tren menu)
export interface CartItemOption {
  id: number
  name: string
  extraPrice: number
  isAvailable: boolean
}

// Khop voi CartResponse / CartItemResponse o backend (package cart)
export interface CartItem {
  id: number
  menuItemId: number | null // null voi dong combo
  name: string
  imageUrl: string | null
  unitPrice: number // gia mon + gia cac tuy chon da chon
  quantity: number
  note: string | null
  lineTotal: number
  isAvailable: boolean // false: mon (hoac 1 tuy chon) da het hoac nhom mon bi tat, phai xoa khoi gio moi dat duoc
  options: CartItemOption[]
  // Combo (tuan 8): id combo va cac mon ben trong dang "2x Com suon"; mon le thi comboId null
  comboId?: number | null
  comboItems?: string[]
}

export interface Cart {
  restaurantId: number | null // null khi gio trong
  restaurantName: string | null
  minOrderAmount: number
  items: CartItem[]
  itemCount: number // tong so phan, hien tren icon gio hang
  subtotal: number
}

export interface AddCartItemBody {
  menuItemId: number
  quantity: number
  note?: string
  replaceCart?: boolean // true: dong y xoa gio cua quan khac
  optionIds?: number[] // id tuy chon (size, topping...) khach chon; server kiem tra lai va tu tinh gia
}

// Dung chung 1 key de moi trang (header, chi tiet quan, gio, thanh toan) cung doc 1 ban gio
export const cartQueryKey = ['cart']

export async function fetchCart(): Promise<Cart> {
  const res = await api.get<Cart>('/cart')
  return res.data
}

export async function addCartItem(body: AddCartItemBody): Promise<Cart> {
  const res = await api.post<Cart>('/cart/items', body)
  return res.data
}

// Them combo (tuan 8): gui comboId thay cho menuItemId, combo khong co tuy chon
export interface AddComboBody {
  comboId: number
  quantity: number
  note?: string
  replaceCart?: boolean
}

export async function addComboToCart(body: AddComboBody): Promise<Cart> {
  const res = await api.post<Cart>('/cart/items', body)
  return res.data
}

export async function updateCartItem(id: number, body: { quantity: number; note: string | null }): Promise<Cart> {
  const res = await api.patch<Cart>(`/cart/items/${id}`, body)
  return res.data
}

export async function removeCartItem(id: number): Promise<Cart> {
  const res = await api.delete<Cart>(`/cart/items/${id}`)
  return res.data
}
