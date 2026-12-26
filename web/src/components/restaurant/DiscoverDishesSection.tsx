import { useState } from 'react'
import { useQueries } from '@tanstack/react-query'
import { fetchRestaurantMenu, type RestaurantSummaryDTO } from '../../api/restaurants'
import ProductDetailModal from '../cart/ProductDetailModal'
import ProductCard from './ProductCard'
import { discoveryRows } from './discovery'

const PAGE_SIZE = 12

export default function DiscoverDishesSection({ restaurants, search }: { restaurants: RestaurantSummaryDTO[]; search: string }) {
  // Reuse any cached menus from the banner. Fetch at most two
  // additional shops per click, keeping earlier cards in the same position.
  const [shopCount, setShopCount] = useState(2)
  const [limit, setLimit] = useState(PAGE_SIZE)
  const [selection, setSelection] = useState<{id:number; restaurantId:number; name:string} | null>(null)
  const [added, setAdded] = useState('')
  const shops = restaurants.filter(r => r.openStatus === 'OPEN')
  const visible = shops.slice(0, shopCount)
  const menus = useQueries({ queries: visible.map(({ id }) => ({
    queryKey: ['menu', id], queryFn: () => fetchRestaurantMenu(id), staleTime: 60_000, retry: false,
  })) })
  const loading = menus.some(menu => menu.isPending)
  const failed = menus.filter(menu => menu.isError)
  const items = discoveryRows(visible, menus.map(menu => menu.data), search)
  const more = items.length > limit || shopCount < shops.length
  function loadMore() {
    if (items.length < limit + PAGE_SIZE && shopCount < shops.length) setShopCount(shopCount + 2)
    setLimit(Math.min(limit, items.length) + PAGE_SIZE)
  }

  return <section className="fe-recommend" aria-label="Khám phá món ngon">
    <div className="fe-section-heading"><h2>Khám phá món ngon</h2>
      <small>Xem thực đơn các quán đang mở, kể cả món đã thêm vào giỏ.</small>
    </div>
    {added && <p className="mb-3 text-sm text-green-800" role="status">Đã thêm {added} vào giỏ hàng.</p>}
    <div className="fe-dishes">
      {items.slice(0, limit).map(item => <ProductCard key={item.id} item={item}
        open={() => { setSelection(item); setAdded('') }} />)}
    </div>
    {loading && <p role="status">Đang tải thực đơn…</p>}
    {!!failed.length && <p role="alert">Một số thực đơn chưa tải được.{' '}
      <button className="underline" onClick={() => failed.forEach(m => void m.refetch())}>Thử lại</button></p>}
    {!loading && !failed.length && !items.length && <p>Chưa có món phù hợp trong các thực đơn đã tải.</p>}
    {more && <div className="fe-pagination"><button disabled={loading} onClick={loadMore}>Xem thêm món</button></div>}
    {selection && <ProductDetailModal restaurantId={selection.restaurantId} itemId={selection.id}
      onClose={() => setSelection(null)} onAdded={() => { setAdded(selection.name); setSelection(null) }} />}
  </section>
}
