import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { useQueries } from '@tanstack/react-query'
import { ArrowRightOutlined, LeftOutlined, RightOutlined } from '@ant-design/icons'
import { fetchRestaurantMenu, type RestaurantSummaryDTO } from '../../api/restaurants'
import { comboSaving } from './combo'
import { AUTOPLAY_MS, bannerSlides, nextSlide, swipeStep } from './banner'

export default function HomeBannerCarousel({ restaurants }: { restaurants: RestaurantSummaryDTO[] }) {
  // Share the two discovery queries. Changing slide never changes a query key.
  const shops = restaurants.filter(r => r.openStatus === 'OPEN').slice(0, 2)
  const menus = useQueries({ queries: shops.map(({ id }) => ({
    queryKey: ['menu', id], queryFn: () => fetchRestaurantMenu(id), staleTime: 60_000, retry: false,
  })) })
  const comboShop = shops.find((_, i) => {
    const menu = menus[i].data
    return menu?.combos?.some(c => c.enabled && c.isAvailable && comboSaving(c, menu) > 0)
  })
  const slides = bannerSlides(comboShop?.id)
  const [index, setIndex] = useState(0)
  const [paused, setPaused] = useState(false)
  const [hover, setHover] = useState(false)
  const [focused, setFocused] = useState(false)
  const [touching, setTouching] = useState(false)
  const [hidden, setHidden] = useState(document.hidden)
  const [reduced, setReduced] = useState(() => window.matchMedia('(prefers-reduced-motion: reduce)').matches)
  // An explicit opt-in can resume slides without restoring motion effects.
  const [optedIn, setOptedIn] = useState(false)
  const stopped = paused || (reduced && !optedIn)
  const motionAction = stopped ? 'Bật tự chuyển' : 'Dừng tự chuyển'
  function toggleAutoplay() {
    setOptedIn(reduced && stopped)
    setPaused(!stopped)
  }
  const start = useRef<{x: number; y: number} | null>(null)
  const count = slides.length
  const move = (delta: number) => setIndex(i => nextSlide(i, delta, count))

  useEffect(() => {
    const motion = window.matchMedia('(prefers-reduced-motion: reduce)')
    function onMotion() { setReduced(motion.matches); setOptedIn(false) }
    function onVisibility() { setHidden(document.hidden) }
    motion.addEventListener('change', onMotion)
    document.addEventListener('visibilitychange', onVisibility)
    return () => {
      motion.removeEventListener('change', onMotion)
      document.removeEventListener('visibilitychange', onVisibility)
    }
  }, [])
  useEffect(() => {
    if (stopped || focused || hover || touching || hidden) return
    const timer = setTimeout(() => setIndex(i => nextSlide(i, 1, count)), AUTOPLAY_MS)
    return () => clearTimeout(timer)
  }, [index, count, stopped, focused, hover, touching, hidden])

  return <section aria-label="Khám phá Food Express" aria-roledescription="Trình chiếu" className="fe-carousel"
    onPointerEnter={e => setHover(e.pointerType === 'mouse')} onPointerLeave={() => setHover(false)}
    onFocus={e => setFocused(e.target.matches(':focus-visible'))} onBlur={() => setFocused(false)}
    onTouchStart={e => {
      start.current = e.touches.length === 1 ? { x: e.touches[0].clientX, y: e.touches[0].clientY } : null
      setTouching(true)
    }}
    onTouchCancel={() => { start.current = null; setTouching(false) }}
    onTouchEnd={e => {
      if (start.current) {
        const touch = e.changedTouches[0]
        const step = swipeStep(touch.clientX - start.current.x, touch.clientY - start.current.y)
        if (step) move(step)
      }
      start.current = null
      setTouching(e.touches.length > 0)
    }}>
    <div className="fe-slides" style={{ transform: 'translateX(-' + index * 100 + '%)' }}>
      {slides.map((slide, i) => <div key={slide.id} className={'fe-slide fe-promo-' + slide.id} inert={index !== i}>
        <picture>
          <source media="(max-width: 767px)" srcSet={'/promos/v1/' + slide.id + '-mobile.webp'} />
          <img src={'/promos/v1/' + slide.id + '.webp'} alt="" draggable={false} fetchPriority={i ? 'low' : 'high'} />
        </picture>
        <div>
          <span className="fe-logo" aria-hidden="true"><img src="/foodexpress-logo.svg" alt="" /><span>Food<b>Express</b></span></span>
          <h2>{slide.title}</h2>
          <p>{slide.caption}</p>
          {slide.to ? <Link to={slide.to} className="fe-primary">{slide.action} <ArrowRightOutlined /></Link> :
            <button className="fe-primary" onClick={() => {
              const list = document.getElementById('restaurant-results')
              list?.focus({ preventScroll: true })
              list?.scrollIntoView({ block: 'start' })
            }}>{slide.action} <ArrowRightOutlined /></button>}
        </div>
      </div>)}
    </div>
    <button className="fe-prev" onClick={() => move(-1)} aria-label="Ảnh trước"><LeftOutlined /></button>
    <button className="fe-next" onClick={() => move(1)} aria-label="Ảnh tiếp theo"><RightOutlined /></button>
    <div className="fe-dots">
      {slides.map((s, i) => <button key={s.id}
        aria-label={i === index ? s.title + ' · ' + motionAction : s.title}
        title={i === index ? motionAction : s.title}
        aria-current={i === index}
        onClick={() => i === index ? toggleAutoplay() : setIndex(i)} />)}
      {(stopped || reduced || focused) && <button className="fe-motion-choice" onClick={toggleAutoplay}>
        {motionAction}
      </button>}
    </div>
  </section>
}
