export const AUTOPLAY_MS = 12_000

export function bannerSlides(discountShopId?: number) {
  return [
    { id: 'delivery', title: 'Giao hàng tiết kiệm', caption: 'Xem phí giao trước khi đặt món.', action: 'Khám phá quán' },
    discountShopId
      ? { id: 'combo', title: 'Combo tiết kiệm', caption: 'Chọn trọn bữa trong một lần đặt.', action: 'Xem combo', to: '/restaurants/' + discountShopId + '#combos' }
      : { id: 'combo', title: 'Khám phá thực đơn', caption: 'Chọn món ngon cho bữa ăn của bạn.', action: 'Khám phá quán' },
    { id: 'voucher', title: 'Voucher và ưu đãi', caption: 'Nhập mã hợp lệ khi thanh toán.', action: 'Mở giỏ hàng', to: '/cart' },
    { id: 'tracking', title: 'Đặt món, theo dõi đơn', caption: 'Xem từng bước giao hàng.', action: 'Đơn của tôi', to: '/orders' },
  ]
}

export function nextSlide(index: number, step: number, count: number) {
  return (index + step + count) % count
}

export function swipeStep(dx: number, dy: number) {
  return Math.abs(dx) > Math.max(45, Math.abs(dy)) ? (dx < 0 ? 1 : -1) : 0
}
