import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { InfoCircleOutlined, ThunderboltFilled } from '@ant-design/icons'
import { fetchRecommendations, trackInteraction, type RecommendedItemDTO } from '../../api/ai'
import { useAuth } from '../../auth/useAuth'
import ProductDetailModal from '../cart/ProductDetailModal'
import ProductCard from './ProductCard'
import { scopedRecommendations, type dishScope } from './discovery'

function recommendationViewId(userId: number, itemId: number) {
  return `rec-view-${userId}-${itemId}-${Math.floor(Date.now() / 10000)}`
}

export default function RecommendedDishesSection({ limit = 8, scope }: {
  limit?: number
  scope: ReturnType<typeof dishScope>
}) {
  const restaurantId = scope?.ids.size === 1 ? scope.ids.values().next().value : undefined
  const { user } = useAuth()
  const [selection, setSelection] = useState<RecommendedItemDTO | null>(null)
  const [added, setAdded] = useState('')
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ['ai-recommendations', user?.id ?? 'guest', restaurantId ?? 'all', limit],
    queryFn: () => fetchRecommendations({ limit, restaurantId }),
    staleTime: 60_000,
    retry: 1,
  })

  const items = scopedRecommendations(data?.items ?? [], scope)
  if (!isLoading && !isError && !items.length) return null

  function open(item: RecommendedItemDTO) {
    setSelection(item)
    setAdded('')
    if (user?.role === 'CUSTOMER') {
      void trackInteraction({
        menuItemId: item.id,
        type: 'VIEW',
        eventId: recommendationViewId(user.id, item.id),
      })
    }
  }

  return (
    <section className="fe-recommend">
      <div className="fe-section-heading">
        <h2>Gợi ý cho bạn</h2>
        {!!items.length && data && <span className="fe-strategy"><ThunderboltFilled />
          {data.strategy === 'PERSONALIZED' ? 'Cá nhân hóa cho bạn' : 'Món phổ biến'}
        </span>}
        {data?.message && <small>{data.message} <InfoCircleOutlined /></small>}
      </div>
      {added && <p className="mb-3 text-sm text-green-800" role="status">Đã thêm {added} vào giỏ hàng.</p>}
      {isLoading ? <p role="status">Đang tải món…</p> : isError ?
        <p role="alert">Không thể tải gợi ý. <button className="underline" onClick={() => void refetch()}>Thử lại</button></p> :
        <div className="fe-dishes">
          {items.map(item => <ProductCard key={item.id} item={item} open={() => open(item)} />)}
        </div>}
      {selection && <ProductDetailModal restaurantId={selection.restaurantId} itemId={selection.id}
        onClose={() => setSelection(null)} onAdded={() => { setAdded(selection.name); setSelection(null) }} />}
    </section>
  )
}
