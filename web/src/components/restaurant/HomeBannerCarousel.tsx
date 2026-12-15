import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { useQueries } from '@tanstack/react-query'
import { ArrowRightOutlined, LeftOutlined, PauseOutlined, CaretRightOutlined, RightOutlined } from '@ant-design/icons'
import { fetchRestaurantMenu, type RestaurantSummaryDTO } from '../../api/restaurants'
import { restaurantArt } from './catalogArt'

type Slide = { title: string; caption: string; action: string; to: string; image: string; isCombo?: boolean }

export default function HomeBannerCarousel({ restaurants }: { restaurants: RestaurantSummaryDTO[] }) {
  const shops = restaurants.filter(r => r.openStatus === 'OPEN').slice(0, 2)
  const menus = useQueries({ queries: shops.map(({ id }) => ({
    queryKey: ['menu', id], queryFn: () => fetchRestaurantMenu(id), staleTime: 60_000, retry: false,
  })) })
  const slides: Slide[] = []
  let comboSlide: Slide | undefined
  for (const [index, shop] of shops.entries()) {
    const menu = menus[index].data
    const combo = menu?.combos?.find(c => c.enabled && c.isAvailable && !!c.imageUrl)
    const to = '/restaurants/' + shop.id
    const image = restaurantArt(shop.logoUrl).banner ||
      menu?.categories.flatMap(c => c.items).find(i => i.isAvailable && i.imageUrl)?.imageUrl
    if (image) slides.push({ title: shop.name, caption: shop.cuisineName || 'Khám phá thực đơn', action: 'Xem quán', to, image })
    if (combo?.imageUrl && !comboSlide) {
      comboSlide = { title: combo.name, caption: shop.name, action: 'Xem combo', to: to + '#combos', image: combo.imageUrl, isCombo: true }
    }
  }
  if (comboSlide) slides.unshift(comboSlide)
  return slides.length ? <Carousel key={slides.map(s => s.to).join('|')} slides={slides} /> : null
}

function Carousel({ slides }: { slides: Slide[] }) {
  const [index, setIndex] = useState(0)
  const [paused, setPaused] = useState(false)
  const [hover, setHover] = useState(false)
  const [focused, setFocused] = useState(false)
  const [touching, setTouching] = useState(false)
  const [hidden, setHidden] = useState(document.hidden)
  const [reduced, setReduced] = useState(() => window.matchMedia('(prefers-reduced-motion: reduce)').matches)
  const start = useRef({x: 0, y: 0})
  const count = slides.length
  const move = (delta: number) => setIndex(i => (i + delta + count) % count)
  useEffect(() => {
    const motion = window.matchMedia('(prefers-reduced-motion: reduce)')
    function onMotion() { setReduced(motion.matches) }
    function onVisibility() { setHidden(document.hidden) }
    motion.addEventListener('change', onMotion)
    document.addEventListener('visibilitychange', onVisibility)
    return () => {
      motion.removeEventListener('change', onMotion)
      document.removeEventListener('visibilitychange', onVisibility)
    }
  }, [])
  useEffect(() => {
    if (count < 2 || reduced || paused || focused || hover || touching || hidden) return
    const timer = setTimeout(() => setIndex(i => (i + 1) % count), 5000)
    return () => clearTimeout(timer)
  }, [index, count, reduced, paused, focused, hover, touching, hidden])

  return <section aria-label="Khám phá thực đơn" className="fe-carousel"
    onPointerEnter={e => setHover(e.pointerType === 'mouse')} onPointerLeave={() => setHover(false)}
    onFocus={e => setFocused(e.target.matches(':focus-visible'))} onBlur={e => { if (!e.currentTarget.contains(e.relatedTarget)) setFocused(false) }}
    onTouchStart={e => { start.current = {x: e.touches[0].clientX, y: e.touches[0].clientY}; setTouching(true) }}
    onTouchCancel={() => setTouching(false)}
    onTouchEnd={e => {
      const delta = e.changedTouches[0].clientX - start.current.x
      if (Math.abs(delta) > Math.max(45, Math.abs(e.changedTouches[0].clientY - start.current.y))) move(delta < 0 ? 1 : -1)
      setTouching(false)
    }}>
    <div className="fe-slides" style={{ transform: 'translateX(-' + index * 100 + '%)' }}>
      {slides.map((slide, i) => <div key={slide.to} className="fe-slide" inert={index !== i}>
        <img src={slide.image} alt="" className={slide.isCombo ? 'fe-combo-photo' : undefined} />
        <div>
          <h2>{slide.title}</h2>
          <p>{slide.caption}</p>
          <Link to={slide.to} className="fe-primary">{slide.action} <ArrowRightOutlined /></Link>
        </div>
      </div>)}
    </div>
    {count > 1 && <>
      <button className="fe-prev" onClick={() => move(-1)} aria-label="Ảnh trước"><LeftOutlined /></button>
      <button className="fe-next" onClick={() => move(1)} aria-label="Ảnh tiếp theo"><RightOutlined /></button>
      <div className="fe-dots">
        {slides.map((s, i) => <button key={s.to} aria-label={s.title} aria-current={i === index} onClick={() => setIndex(i)} />)}
        {!reduced && <button onClick={() => setPaused(!paused)} aria-label={paused ? 'Tiếp tục trình chiếu' : 'Tạm dừng trình chiếu'}>
          {paused ? <CaretRightOutlined /> : <PauseOutlined />}
        </button>}
      </div>
    </>}
  </section>
}
