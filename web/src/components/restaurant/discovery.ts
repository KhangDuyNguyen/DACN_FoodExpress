import type { MenuDTO, RestaurantSummaryDTO } from '../../api/restaurants'

type Shop = Pick<RestaurantSummaryDTO, 'id' | 'name' | 'openStatus'>

// Pair adjacent menus so that expanding the list cannot change an earlier pair.
export function discoveryRows(shops: Shop[], menus: (MenuDTO | undefined)[]) {
  const seen = new Set<number>()
  const lists = shops.map((shop, index) => {
    const menu = menus[index]
    if (shop.openStatus !== 'OPEN' || menu?.restaurantId !== shop.id) return []
    return menu.categories.flatMap(c => c.items).filter(item => {
      if (!item.isAvailable || seen.has(item.id)) return false
      seen.add(item.id)
      return true
    }).map(item => ({
      id: item.id, name: item.name, price: item.price, imageUrl: item.imageUrl,
      isAvailable: item.isAvailable, restaurantId: shop.id, restaurantName: shop.name,
      restaurantOpenStatus: shop.openStatus,
    }))
  })
  const result = []
  for (let i = 0; i < lists.length; i += 2) {
    const a = lists[i], b = lists[i + 1] ?? []
    for (let j = 0; j < Math.max(a.length, b.length); j++) {
      if (a[j]) result.push(a[j])
      if (b[j]) result.push(b[j])
    }
  }
  return result
}
