import type { ComboDTO, ComboItemDTO, MenuDTO } from '../../api/restaurants'

// "1x Cơm sườn, 2x Canh chua": các món trong combo, theo thứ tự backend trả về (thứ tự trên menu)
export function comboItemsText(items: Pick<ComboItemDTO, 'name' | 'quantity'>[]): string {
  return items.map((i) => `${i.quantity}x ${i.name}`).join(', ')
}

// Keep custom notes, but show the catalog's generated ingredient list only once.
export function comboNote(combo: Pick<ComboDTO, 'items' | 'description'>) {
  const ingredients = combo.items.map(item => `${item.quantity} × ${item.name}`).join(' và ')
  return combo.description?.trim() === `Gồm ${ingredients}.` ? null : combo.description
}

// Tổng giá nếu gọi lẻ từng món trong combo. null khi có món không còn trên menu công khai
// (nhóm món bị tắt...) vì khi đó không tính được giá lẻ.
export function comboOriginalPrice(combo: Pick<ComboDTO, 'items'>, menu: Pick<MenuDTO, 'categories'>): number | null {
  const prices = new Map<number, number>()
  for (const category of menu.categories) {
    for (const item of category.items) prices.set(item.id, item.price)
  }
  let total = 0
  for (const part of combo.items) {
    const price = prices.get(part.menuItemId)
    if (price === undefined) return null
    total += price * part.quantity
  }
  return total
}

// Số tiền tiết kiệm so với gọi lẻ; 0 khi combo không rẻ hơn hoặc không tính được giá lẻ
export function comboSaving(combo: Pick<ComboDTO, 'items' | 'price'>, menu: Pick<MenuDTO, 'categories'>): number {
  const original = comboOriginalPrice(combo, menu)
  return original === null ? 0 : Math.max(0, original - combo.price)
}
