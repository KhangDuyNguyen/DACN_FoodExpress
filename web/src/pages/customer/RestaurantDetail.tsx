import { useEffect, useRef, useState } from 'react'
import { useParams, Link, useLocation, useSearchParams } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { trackInteraction } from '../../api/ai'
import { fetchRestaurantById, fetchRestaurantMenu } from '../../api/restaurants'
import type { MenuItemDTO } from '../../api/restaurants'
import { useAddToCart } from '../../hooks/useAddToCart'
import ProductDetailModal from '../../components/cart/ProductDetailModal'
import { useAuth } from '../../auth/useAuth'
import ComboSection from '../../components/restaurant/ComboSection'

// Tên ngày trong tuần (1=Thứ 2 ... 7=Chủ nhật)
const DAY_NAMES: Record<number, string> = {
  1: 'Thứ 2', 2: 'Thứ 3', 3: 'Thứ 4', 4: 'Thứ 5',
  5: 'Thứ 6', 6: 'Thứ 7', 7: 'Chủ nhật',
}

function buildDetailViewEventId(userId: number, menuItemId: number): string {
  return `detail-view-${userId}-${menuItemId}-${Math.floor(Date.now() / 10000)}`
}

export default function RestaurantDetail() {
  const { id } = useParams<{ id: string }>()
  const [searchParams] = useSearchParams()
  const highlightItemId = Number(searchParams.get('highlightItem')) || null
  const restaurantId = Number(id)
  const [activeCategory, setActiveCategory] = useState<number | null>(null)
  const viewedItemsRef = useRef<Set<number>>(new Set())

  const { data: restaurant, isLoading: loadingInfo, isError: errorInfo } = useQuery({
    queryKey: ['restaurant', restaurantId],
    queryFn: () => fetchRestaurantById(restaurantId),
    enabled: !!restaurantId,
  })

  const { data: menu, isLoading: loadingMenu, isError: menuError, refetch: reloadMenu } = useQuery({
    queryKey: ['menu', restaurantId],
    queryFn: () => fetchRestaurantMenu(restaurantId),
    enabled: !!restaurantId,
  })

  const { user } = useAuth()
  const location = useLocation()
  const [selection, setSelection] = useState<{ restaurantId: number; itemId: number } | null>(null)
  const { cart, submit, busy, error: cartError } = useAddToCart(restaurantId)

  useEffect(() => {
    if (menu && location.hash === '#combos') document.getElementById('combos')?.scrollIntoView({ block: 'start' })
  }, [location.hash, menu])

  function recordItemView(menuItemId: number) {
    if (!user || viewedItemsRef.current.has(menuItemId)) return
    viewedItemsRef.current.add(menuItemId)
    void trackInteraction({
      menuItemId,
      type: 'VIEW',
      eventId: buildDetailViewEventId(user.id, menuItemId),
    })
  }

  useEffect(() => {
    if (!menu || !highlightItemId || !user) return
    const exists = menu.categories.some((cat) =>
      cat.items.some((it) => it.id === highlightItemId),
    )
    if (exists && !viewedItemsRef.current.has(highlightItemId)) {
      viewedItemsRef.current.add(highlightItemId)
      void trackInteraction({
        menuItemId: highlightItemId,
        type: 'VIEW',
        eventId: buildDetailViewEventId(user.id, highlightItemId),
      })
    }
  }, [menu, highlightItemId, user])

  function openItem(itemId: number) {
    recordItemView(itemId)
    setSelection({ restaurantId, itemId })
  }

  if (loadingInfo) return <LoadingSkeleton />
  if (errorInfo || !restaurant) return (
    <div className="flex flex-col items-center py-20 text-gray-500">
      <p className="text-4xl">😕</p>
      <p className="mt-2 font-medium">Không tìm thấy quán</p>
      <Link to="/restaurants" className="mt-4 text-orange-500 hover:underline">← Quay lại danh sách</Link>
    </div>
  )

  const isOpen = restaurant.openStatus === 'OPEN'
  const { hours } = restaurant
  const sameHoursEveryDay = hours.length === 7 &&
    new Set(hours.map(h => h.dayOfWeek)).size === 7 &&
    hours.every(h => h.openTime === hours[0].openTime && h.closeTime === hours[0].closeTime)
  // Chuyển sang chi nhánh khác thì trang không bị tạo lại, activeCategory còn giữ id nhóm món của quán cũ.
  // Id đó không có trong menu quán mới thì ưu tiên nhóm chứa món được highlight hoặc nhóm đầu tiên.
  const highlightedCatId = highlightItemId
    ? menu?.categories.find(cat => cat.items.some(it => it.id === highlightItemId))?.id
    : undefined
  const currentCatId = menu?.categories.some(cat => cat.id === activeCategory)
    ? activeCategory
    : (highlightedCatId ?? menu?.categories[0]?.id ?? null)

  return (
    <div className={isOpen ? "mx-auto max-w-4xl" : "fe-closed mx-auto max-w-4xl"}>

      {/* Back */}
      <Link to="/restaurants" className="mb-4 inline-flex items-center gap-1 text-sm text-gray-500 hover:text-orange-500">
        ← Quay lại
      </Link>

      {/* Cover image */}
      <div className="relative h-52 w-full overflow-hidden rounded-2xl bg-gray-200">
        {restaurant.coverUrl ? (
          <img src={restaurant.coverUrl} alt={restaurant.name} className="h-full w-full object-cover" />
        ) : (
          <div className="flex h-full items-center justify-center text-6xl">🍽️</div>
        )}
      </div>

      {/* Info */}
      <div className="mt-4 flex gap-4">
        {/* Logo */}
        {restaurant.logoUrl && (
          <img
            src={restaurant.logoUrl}
            alt={restaurant.name}
            className="relative -mt-8 h-16 w-16 flex-shrink-0 rounded-xl border-2 border-white object-cover shadow"
          />
        )}
        <div className="flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-xl font-bold text-gray-900">{restaurant.name}</h1>
            <span className={`rounded-full px-2 py-0.5 text-xs font-semibold ${isOpen ? 'bg-green-100 text-green-700' : 'bg-gray-100 text-gray-600'}`}>
              {isOpen ? 'Đang mở' : restaurant.openStatus === 'TEMP_CLOSED' ? 'Tạm đóng cửa' : 'Quán đóng cửa'}
            </span>
          </div>

          {/* Cuisine tags */}
          <div className="mt-1 flex flex-wrap gap-1">
            {restaurant.cuisines.map(c => (
              <span key={c.id} className="rounded-full bg-orange-50 px-2 py-0.5 text-xs text-orange-600">{c.name}</span>
            ))}
          </div>

          {/* Stats */}
          <div className="mt-2 flex flex-wrap gap-4 text-sm text-gray-600">
            {restaurant.ratingCount > 0
              ? <span>⭐ {restaurant.avgRating.toFixed(1)} ({restaurant.ratingCount} đánh giá)</span>
              : <span>Chưa có đánh giá</span>}
            <span>🕐 {restaurant.prepTimeMinutes} phút</span>
            <span>💳 Tối thiểu {restaurant.minOrderAmount.toLocaleString('vi-VN')}đ</span>
          </div>

          <p className="mt-1 text-sm text-gray-500">📍 {restaurant.address}</p>
          {restaurant.phone && <p className="text-sm text-gray-500">📞 {restaurant.phone}</p>}
          <p className="text-sm text-gray-500">🏪 {restaurant.merchant.businessName}</p>
        </div>
      </div>

      {/* Mô tả */}
      {restaurant.description && (
        <p className="mt-3 text-sm text-gray-600">{restaurant.description}</p>
      )}

      {/* Giờ mở cửa */}
      {restaurant.hours.length > 0 && (
        <div className="mt-4 rounded-xl border border-gray-200 bg-gray-50 p-4">
          <p className="mb-2 font-medium text-gray-700">🕐 Giờ mở cửa</p>
          <div className="grid gap-x-6 gap-y-1 text-sm text-gray-600 sm:grid-cols-2 md:grid-cols-3">
            {(sameHoursEveryDay ? hours.slice(0, 1) : hours).map((h, i) => (
              <div key={i} className="flex flex-wrap justify-between gap-x-2 whitespace-nowrap">
                <span className="font-medium">{sameHoursEveryDay ? 'Thứ 2 – Chủ nhật' : DAY_NAMES[h.dayOfWeek]}</span>
                <span>{h.openTime.slice(0, 5)} – {h.closeTime.slice(0, 5)}</span>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Chi nhánh khác của cùng chủ quán */}
      {restaurant.otherBranches.length > 0 && (
        <div className="mt-4 rounded-xl border border-gray-200 bg-white p-4">
          <p className="mb-2 font-medium text-gray-700">🏪 Chi nhánh khác của {restaurant.merchant.businessName}</p>
          <ul className="space-y-2 text-sm">
            {restaurant.otherBranches.map(b => (
              <li key={b.id}>
                <Link to={`/restaurants/${b.id}`} className="font-medium text-orange-600 hover:underline">
                  {b.name}
                </Link>
                <span className="text-gray-500"> · {b.address}</span>
                {b.openStatus !== 'OPEN' && <span className="text-gray-400"> · Đã đóng</span>}
              </li>
            ))}
          </ul>
        </div>
      )}

      {/* Menu */}
      <div className="mt-6">
        <h2 className="text-lg font-bold text-gray-900">Thực đơn</h2>

        {menuError && <p role="alert">Không tải được thực đơn. <button className="underline" onClick={() => void reloadMenu()}>Thử lại</button></p>}
        {loadingMenu && (
          <div role="status" className="mt-4 space-y-3">
            <span className="sr-only">Đang tải thực đơn…</span>
            {Array.from({ length: 4 }).map((_, i) => (
              <div key={i} className="h-20 motion-safe:animate-pulse rounded-xl bg-gray-200" />
            ))}
          </div>
        )}

        {!loadingMenu && menu && (
          <ComboSection
            combos={menu.combos ?? []}
            menu={menu}
            adding={!isOpen || busy}
            onAdd={combo => submit({ comboId: combo.id, quantity: 1 })}
          />
        )}

        {!loadingMenu && menu && menu.categories.length === 0 && (
          <p className="mt-4 text-gray-500">Quán chưa có thực đơn.</p>
        )}

        {!loadingMenu && menu && menu.categories.length > 0 && (
          <>
            {/* Category tabs */}
            <div className="fe-menu-tabs mt-3 flex gap-2 overflow-x-auto bg-gray-50 py-2" role="group" aria-label="Nhóm món">
              {menu.categories.map(cat => (
                <button
                  key={cat.id}
                  aria-pressed={currentCatId === cat.id}
                  onClick={event => {
                    setActiveCategory(cat.id)
                    event.currentTarget.scrollIntoView({ block: 'nearest', inline: 'nearest' })
                  }}
                  className={`flex-shrink-0 rounded-full border px-4 py-1.5 text-sm font-medium transition ${
                    currentCatId === cat.id
                      ? 'border-orange-500 bg-orange-500 text-white'
                      : 'border-gray-300 bg-white text-gray-700 hover:border-orange-400'
                  }`}
                >
                  {cat.name} ({cat.items.length})
                </button>
              ))}
            </div>

            {/* Món ăn trong category đang chọn */}
            {menu.categories
              .filter(cat => cat.id === currentCatId)
              .map(cat => (
                <div key={cat.id} className="mt-4 space-y-3">
                  {cat.items.map(item => (
                    <MenuItemCard
                      key={item.id}
                      item={item}
                      adding={!isOpen || busy}
                      highlighted={item.id === highlightItemId}
                      onView={() => openItem(item.id)}
                    />
                  ))}
                </div>
              ))}
          </>
        )}
      </div>

      {/* Lỗi khi thêm món (món hết, quán đóng...) và thanh giỏ hàng của quán này */}
      {cartError && <p role="alert" className="mt-4 rounded bg-red-50 p-2 text-sm text-red-700">{cartError}</p>}
      {selection?.restaurantId === restaurantId && (
        <ProductDetailModal restaurantId={restaurantId} itemId={selection.itemId}
          onClose={() => setSelection(null)} onAdded={() => setSelection(null)} />
      )}
      {cart && cart.restaurantId === restaurantId && cart.itemCount > 0 && (
        <div className="mt-6 flex flex-wrap gap-2 items-center justify-between rounded-xl bg-orange-600 px-4 py-3 text-white shadow-lg">
          <span>
            🛒 {cart.itemCount} phần · {cart.subtotal.toLocaleString('vi-VN')}đ
          </span>
          <Link to="/cart" className="rounded-lg bg-white px-3 py-1 text-sm font-medium text-orange-600 hover:bg-orange-50">
            Xem giỏ hàng
          </Link>
        </div>
      )}
    </div>
  )
}

// ── MenuItemCard ──────────────────────────────────────────────────────────

function MenuItemCard({
  item,
  adding,
  highlighted,
  onView,
}: {
  item: MenuItemDTO
  adding: boolean
  highlighted: boolean
  onView: () => void
}) {
  return (
    <div
      className={`flex gap-3 rounded-xl border p-3 min-w-0 ${
        !item.isAvailable
          ? 'border-gray-100 bg-gray-50 opacity-60'
          : highlighted
            ? 'border-orange-400 bg-orange-50/40 ring-2 ring-orange-100'
            : 'border-gray-200 bg-white'
      }`}
    >
      {/* Ảnh món */}
      <button
        type="button"
        onClick={onView}
        className="size-16 min-[360px]:size-20 flex-shrink-0 overflow-hidden rounded-lg bg-gray-100 text-left"
      >
        {item.imageUrl ? (
          <img src={item.imageUrl} alt={item.name} className="h-full w-full object-cover" />
        ) : (
          <div className="flex h-full items-center justify-center text-3xl">🍴</div>
        )}
      </button>

      {/* Thông tin */}
      <div className="flex flex-1 flex-col justify-between">
        <div>
          <div className="flex items-start justify-between gap-2">
            <button
              type="button"
              onClick={onView}
              className="text-left font-medium text-gray-900 hover:text-orange-600"
            >
              {item.name}
            </button>
            {!item.isAvailable && (
              <span className="flex-shrink-0 rounded bg-gray-200 px-1.5 py-0.5 text-xs text-gray-500">Hết món</span>
            )}
          </div>
          {item.description && (
            <p className="mt-0.5 text-xs text-gray-500 line-clamp-2">{item.description}</p>
          )}
          <button type="button" onClick={onView} className="text-xs text-orange-700 hover:underline">
            {item.optionGroups.length ? 'Xem tùy chọn' : 'Xem chi tiết'}
          </button>
        </div>

        {/* Giá + nút thêm */}
        <div className="mt-2 flex flex-wrap gap-1 items-center justify-between">
          <span className="font-semibold text-orange-600">
            {item.price.toLocaleString('vi-VN')}đ
          </span>
          <button
            onClick={onView}
            disabled={!item.isAvailable || adding}
            className="rounded-full bg-orange-500 px-3 py-1 text-sm font-medium text-white hover:bg-orange-600 disabled:cursor-not-allowed disabled:opacity-40"
          >
            + Thêm
          </button>
        </div>
      </div>
    </div>
  )
}

// ── Loading skeleton ──────────────────────────────────────────────────────

function LoadingSkeleton() {
  return (
    <div role="status" className="mx-auto max-w-4xl motion-safe:animate-pulse px-4 py-6">
      <span className="sr-only">Đang tải thông tin quán…</span>
      <div className="h-52 rounded-2xl bg-gray-200" />
      <div className="mt-4 space-y-2">
        <div className="h-6 w-1/2 rounded bg-gray-200" />
        <div className="h-4 w-1/3 rounded bg-gray-200" />
        <div className="h-4 w-2/3 rounded bg-gray-200" />
      </div>
    </div>
  )
}
