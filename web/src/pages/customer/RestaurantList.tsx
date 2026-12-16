import { createPortal } from 'react-dom'
import { useOutletContext } from 'react-router-dom'
import { EnvironmentFilled, CloseOutlined, SearchOutlined, LoadingOutlined } from '@ant-design/icons'
import CuisineIcon from '../../components/restaurant/CuisineIcon'
import DiscoverDishesSection from '../../components/restaurant/DiscoverDishesSection'
import HomeBannerCarousel from '../../components/restaurant/HomeBannerCarousel'
import { Fragment, useState } from 'react'
import { dishScope } from '../../components/restaurant/discovery'
import { useDeviceLocation } from '../../hooks/useDeviceLocation'
import { useQuery } from '@tanstack/react-query'
import { fetchRestaurants, fetchCuisines } from '../../api/restaurants'
import RecommendedDishesSection from '../../components/restaurant/RecommendedDishesSection'
import RestaurantCard from '../../components/restaurant/RestaurantCard'

// Số quán mỗi trang (backend cho tối đa 50)
const PAGE_SIZE = 12

export default function RestaurantList() {
  const host = useOutletContext<HTMLElement | null>()
  const [keyword, setKeyword] = useState('')
  const [selectedCuisine, setSelectedCuisine] = useState<number | undefined>()
  const [search, setSearch] = useState('')
  const [userLocation, setUserLocation] = useState<{ lat: number; lng: number } | null>(null)
  const [page, setPage] = useState(0)
  const { locating: gettingLocation, error: locationError, locate: handleNearMe, cancel: cancelLocation } = useDeviceLocation(point => { setUserLocation(point); setPage(0) })

  // Lấy danh sách cuisines cho filter
  const { data: cuisines = [] } = useQuery({
    queryKey: ['cuisines'],
    queryFn: fetchCuisines,
  })

  // No previous-page placeholder: restaurant IDs also control the visible dishes.
  const queryKey = ['restaurants', search, selectedCuisine, userLocation, page]
  const { data, isLoading, isError, isFetching, refetch } = useQuery({
    queryKey,
    queryFn: () => fetchRestaurants({
      keyword: search || undefined,
      cuisineId: selectedCuisine,
      lat: userLocation?.lat,
      lng: userLocation?.lng,
      page,
      size: PAGE_SIZE,
    }),
  })
  // The default catalogue stays active while search, cuisine and location change.
  const home = useQuery({
    queryKey: ['restaurants', '', undefined, null, 0],
    queryFn: () => fetchRestaurants({ page: 0, size: PAGE_SIZE }),
    staleTime: 60_000,
  })
  const restaurants = data?.items ?? []
  const scope = dishScope(restaurants, search, selectedCuisine)
  const totalItems = data?.totalItems ?? 0
  const totalPages = data?.totalPages ?? 0

  // Đổi bộ lọc thì quay về trang đầu
  const changeCuisine = (cuisineId: number | undefined) => {
    setSelectedCuisine(cuisineId)
    setPage(0)
  }

  // Xử lý tìm kiếm (nhấn Enter hoặc click Search)
  const handleSearch = () => {
    setSearch(keyword.trim())
    setPage(0)
  }

  // Xóa filter vị trí
  const handleClearLocation = () => {
    cancelLocation()
    setUserLocation(null)
    setPage(0)
  }

  const filtered = !!search || selectedCuisine != null || !!userLocation || page > 0
  const bar = <form role="search" className="fe-search" onSubmit={e => { e.preventDefault(); handleSearch() }}>
    <div>
      <SearchOutlined />
      <input type="search" aria-label="Tìm món ăn, quán ăn" placeholder="Tìm món ăn, quán ăn…"
        value={keyword} onChange={e => setKeyword(e.target.value)} />
      <button aria-label="Tìm kiếm" className="fe-primary"><SearchOutlined /><span>Tìm kiếm</span></button>
    </div>
    <button className="fe-near" type="button" onClick={userLocation ? handleClearLocation : handleNearMe}
      disabled={gettingLocation} aria-pressed={!!userLocation}>
      {userLocation ? <><CloseOutlined /> Bỏ vị trí</> : gettingLocation ? <><LoadingOutlined /> Đang lấy</> :
        <><EnvironmentFilled /> Gần tôi</>}
    </button>
  </form>

  return (
    <>
      {host ? createPortal(bar, host) : bar}
      <h1 className="sr-only">Food Express · Đặt đồ ăn</h1>
      {locationError && <p role="alert" className="mb-3 text-sm text-red-700">{locationError}</p>}
      <HomeBannerCarousel restaurants={home.data?.items ?? []} />
      <div className="fe-cuisines" role="group" aria-label="Loại ẩm thực">
        <button onClick={() => changeCuisine(undefined)} aria-pressed={selectedCuisine == null}>
          <span><CuisineIcon name="Tất cả" /></span>Tất cả
        </button>
        {cuisines.map(c => <button key={c.id} onClick={() => changeCuisine(c.id)} aria-pressed={selectedCuisine === c.id}>
          <span><CuisineIcon name={c.name} /></span>{c.name}
        </button>)}
      </div>
      <section id="restaurant-results" tabIndex={-1} aria-busy={isLoading}>
        <div className="fe-section-heading">
          <h2>{userLocation ? 'Quán gần bạn' : filtered ? 'Kết quả tìm kiếm' : 'Đề xuất quán ngon'}</h2>
          {userLocation && !isError && <span role="status" className="text-sm">
            {isFetching ? 'Đang sắp xếp gần bạn…' : totalItems > 0 ? 'Đã sắp xếp theo khoảng cách đường chim bay' : null}
          </span>}
          {filtered && <button className="ml-auto text-sm font-semibold text-orange-700" onClick={() => {
            setKeyword(''); setSearch(''); changeCuisine(undefined); handleClearLocation()
          }}>Xem tất cả quán →</button>}
        </div>
        {isLoading ? <p role="status">Đang tải quán…</p> : isError ?
          <p role="alert">Không tải được quán. <button onClick={() => void refetch()} className="underline">Thử lại</button></p> :
          !totalItems ? <p>Không tìm thấy quán phù hợp. Hãy thử từ khóa hoặc danh mục khác.</p> :
          <div className="fe-restaurants">
            {restaurants.map(r => <RestaurantCard key={r.id} restaurant={r} />)}
          </div>}
        {!isError && totalPages > 1 && <div className="fe-pagination">
          <button disabled={page === 0} onClick={() => setPage(page - 1)}>← Trang trước</button>
          <span>{page + 1} / {totalPages}</span>
          <button disabled={page + 1 >= totalPages} onClick={() => setPage(page + 1)}>Trang sau →</button>
        </div>}
      </section>
      {!!restaurants.length && !isError && <Fragment key={JSON.stringify(queryKey)}>
        <RecommendedDishesSection limit={8} scope={scope} />
        <DiscoverDishesSection restaurants={restaurants} search={search} />
      </Fragment>}
    </>
  )
}
