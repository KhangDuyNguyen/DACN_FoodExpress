import { createPortal } from 'react-dom'
import { useOutletContext } from 'react-router-dom'
import { AppstoreFilled, CoffeeOutlined, EnvironmentFilled, CloseOutlined, SearchOutlined, LoadingOutlined } from '@ant-design/icons'
import HomeBannerCarousel from '../../components/restaurant/HomeBannerCarousel'
import { useState } from 'react'
import { useDeviceLocation } from '../../hooks/useDeviceLocation'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { fetchRestaurants, fetchCuisines } from '../../api/restaurants'
import RecommendedDishesSection from '../../components/restaurant/RecommendedDishesSection'
import RestaurantCard from '../../components/restaurant/RestaurantCard'

// Số quán mỗi trang (backend cho tối đa 50)
const PAGE_SIZE = 12

function CuisineIcon({ name }: { name: string }) {
  if (/nước|uống|trà|cà phê/i.test(name)) return <CoffeeOutlined />
  const noodle = /bún|mì|phở|hủ tiếu/i.test(name)
  const snack = /nhanh|vặt|burger|bánh/i.test(name)
  return <svg viewBox="0 0 40 40" width="33" height="33" fill="none" stroke="currentColor" strokeWidth="2.1" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    {snack ? <path d="M5 15a15 11 0 0 1 30 0H5Zm0 6 9-2 9 4 12-3M5 26h30q0 7-6 7H11q-6 0-6-7ZM14 10h1m6-2h1m4 3h1" /> :
      <><path d="M4 17h32a16 15 0 0 1-32 0Zm10 15v2h12v-2M8 22h24"/>
        {noodle ? <path d="M14 10 36 3M14 10l23-2M14 10v7m4-8v8m4-8v8" /> :
          <path d="M7 17q0-7 6-6 1-5 7-3 5-3 8 3 6-1 6 6M15 6l6-3M6 11l12-8" />}</>}
  </svg>
}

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

  // Lấy 1 trang quán với filter. keepPreviousData: khi sang trang mới vẫn hiện trang cũ cho đến khi tải xong
  const { data, isLoading, isError, isPlaceholderData, refetch } = useQuery({
    queryKey: ['restaurants', search, selectedCuisine, userLocation, page],
    queryFn: () => fetchRestaurants({
      keyword: search || undefined,
      cuisineId: selectedCuisine,
      lat: userLocation?.lat,
      lng: userLocation?.lng,
      page,
      size: PAGE_SIZE,
    }),
    placeholderData: keepPreviousData,
  })
  const restaurants = data?.items ?? []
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
      {!filtered && !isPlaceholderData && !isError && <HomeBannerCarousel restaurants={restaurants} />}
      <div className="fe-cuisines" role="group" aria-label="Loại ẩm thực">
        <button onClick={() => changeCuisine(undefined)} aria-pressed={selectedCuisine == null}>
          <span><AppstoreFilled /></span>Tất cả
        </button>
        {cuisines.map(c => <button key={c.id} onClick={() => changeCuisine(c.id)} aria-pressed={selectedCuisine === c.id}>
          <span><CuisineIcon name={c.name} /></span>{c.name}
        </button>)}
      </div>
      <section aria-busy={isPlaceholderData}>
        <div className="fe-section-heading">
          <h2>{userLocation ? 'Quán gần bạn' : filtered ? 'Kết quả tìm kiếm' : 'Đề xuất quán ngon'}</h2>
          {userLocation && <span role="status" className="text-sm">Đang sắp xếp gần bạn · đường chim bay</span>}
          {filtered && <button className="ml-auto text-sm font-semibold text-orange-700" onClick={() => {
            setKeyword(''); setSearch(''); changeCuisine(undefined); handleClearLocation()
          }}>Xem tất cả quán →</button>}
        </div>
        {isLoading ? <p role="status">Đang tải quán…</p> : isError ?
          <p role="alert">Không tải được quán. <button onClick={() => void refetch()} className="underline">Thử lại</button></p> :
          !totalItems ? <p>Không tìm thấy quán phù hợp. Hãy thử từ khóa hoặc danh mục khác.</p> :
          <div className={'fe-restaurants' + (isPlaceholderData ? ' opacity-50' : '')}>
            {restaurants.map(r => <RestaurantCard key={r.id} restaurant={r} />)}
          </div>}
        {!isError && totalPages > 1 && <div className="fe-pagination">
          <button disabled={isPlaceholderData || page === 0} onClick={() => setPage(page - 1)}>← Trang trước</button>
          <span>{page + 1} / {totalPages}</span>
          <button disabled={isPlaceholderData || page + 1 >= totalPages} onClick={() => setPage(page + 1)}>Trang sau →</button>
        </div>}
      </section>
      <RecommendedDishesSection limit={8} />
    </>
  )
}
