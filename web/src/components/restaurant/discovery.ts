import type { MenuDTO, RestaurantSummaryDTO } from '../../api/restaurants'

type Shop = Pick<RestaurantSummaryDTO, 'id' | 'name' | 'openStatus'>

// The search endpoint checks ALL cuisines, but each summary names only the first.
// The IDs returned for the current query are authoritative, even for an empty page.
export function dishScope(shops: Pick<Shop, 'id'>[], search: string, cuisineId?: number) {
  if (!search && cuisineId == null) return undefined
  return { ids: new Set(shops.map(shop => shop.id)), search }
}

function fold(text: string) {
  return text.toLowerCase().normalize('NFD').replace(/\p{M}/gu, '').replaceAll('đ', 'd')
}

function matchesSearch(search: string, shop: string, dish: string) {
  if (!search) return true
  const term = fold(search)
  return fold(shop).includes(term) || fold(dish).includes(term)
}

export function scopedRecommendations<T extends { restaurantId: number; restaurantName: string; name: string }>(
  items: T[], scope: ReturnType<typeof dishScope>,
) {
  if (!scope) return items
  return items.filter(item => scope.ids.has(item.restaurantId) &&
    matchesSearch(scope.search, item.restaurantName, item.name))
}

// Pair adjacent menus so that expanding the list cannot change an earlier pair.
export function discoveryRows(shops: Shop[], menus: (MenuDTO | undefined)[], search = '') {
  const seen = new Set<number>()
  const lists = shops.map((shop, index) => {
    const menu = menus[index]
    if (shop.openStatus !== 'OPEN' || menu?.restaurantId !== shop.id) return []
    return menu.categories.flatMap(c => c.items).filter(item => {
      if (!item.isAvailable || seen.has(item.id) || !matchesSearch(search, shop.name, item.name)) return false
      seen.add(item.id)
      return true
    }).map(item => ({
      id: item.id, name: item.name, price: item.price, imageUrl: item.imageUrl, description: item.description,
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
