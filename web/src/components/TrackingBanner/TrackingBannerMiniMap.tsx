import { useEffect, useRef, useMemo } from 'react'
import { useAuth } from '../../auth/useAuth'
import { createTrackingRequests } from '../../pages/customer/tracking/trackingRequests'
import { useOrderTrackingRealtime } from '../../pages/customer/tracking/useOrderTrackingRealtime'
import type { Map, Marker } from '@vietmap/vietmap-gl-js'

interface Props {
  orderId: number
}

const tilemapKey = import.meta.env.VITE_VIETMAP_TILEMAP_KEY?.trim() || ''

/**
 * Simplified mini map for tracking banner.
 * Shows driver location and delivery point without route.
 */
export default function TrackingBannerMiniMap({ orderId }: Props) {
  const { token } = useAuth()
  const mapRef = useRef<Map | null>(null)
  const containerRef = useRef<HTMLDivElement>(null)
  const driverMarkerRef = useRef<Marker | null>(null)
  const deliveryMarkerRef = useRef<Marker | null>(null)

  // Reuse existing tracking infrastructure
  const requests = useMemo(() => {
    if (!token) return null
    return createTrackingRequests(import.meta.env.VITE_API_URL ?? '/api', token)
  }, [token])

  const { state } = useOrderTrackingRealtime(orderId, 'DELIVERING', token || '', requests!)

  // Initialize map
  useEffect(() => {
    if (!containerRef.current || !tilemapKey || mapRef.current) return

    // Dynamically import vietmap-gl (avoid SSR issues)
    import('@vietmap/vietmap-gl-js').then(({ default: vietmapgl }) => {
      if (!containerRef.current || mapRef.current) return

      const map = new vietmapgl.Map({
        container: containerRef.current,
        style: `https://maps.vietmap.vn/api/tm/style/Default?apikey=${tilemapKey}`,
        center: [106.7, 10.77], // Default: Ho Chi Minh City
        zoom: 13,
        attributionControl: false,
      })

      map.on('load', () => {
        mapRef.current = map
      })

      return () => {
        map.remove()
        mapRef.current = null
      }
    })
  }, [])

  // Update driver marker
  useEffect(() => {
    if (!mapRef.current || !state.location) return

    import('@vietmap/vietmap-gl-js').then(({ default: vietmapgl }) => {
      const map = mapRef.current!
      const { lat, lng } = state.location!

      if (!driverMarkerRef.current) {
        // Create driver marker
        const el = document.createElement('div')
        el.className = 'w-8 h-8 bg-blue-600 border-2 border-white rounded-full shadow-lg flex items-center justify-center text-white font-bold text-xs'
        el.textContent = '🏍️'
        
        driverMarkerRef.current = new vietmapgl.Marker({ element: el, anchor: 'center' })
          .setLngLat([lng, lat])
          .addTo(map)
      } else {
        // Update position
        driverMarkerRef.current.setLngLat([lng, lat])
      }

      // Pan to driver location
      map.flyTo({ center: [lng, lat], zoom: 14, duration: 1000 })
    })
  }, [state.location])

  // Update delivery marker
  useEffect(() => {
    if (!mapRef.current || !state.deliveryPoint) return

    import('@vietmap/vietmap-gl-js').then(({ default: vietmapgl }) => {
      const map = mapRef.current!
      const { lat, lng } = state.deliveryPoint!

      if (!deliveryMarkerRef.current) {
        // Create delivery marker
        const el = document.createElement('div')
        el.className = 'w-6 h-6 bg-green-600 border-2 border-white rounded-full shadow-lg'
        
        deliveryMarkerRef.current = new vietmapgl.Marker({ element: el, anchor: 'center' })
          .setLngLat([lng, lat])
          .addTo(map)
      }
    })
  }, [state.deliveryPoint])

  // Cleanup
  useEffect(() => {
    return () => {
      driverMarkerRef.current?.remove()
      deliveryMarkerRef.current?.remove()
    }
  }, [])

  if (!tilemapKey || tilemapKey === 'your_tilemap_key') {
    return (
      <div className="flex h-full items-center justify-center bg-slate-100 p-4 text-center text-xs text-slate-600">
        Bản đồ chưa được cấu hình. Vui lòng thêm VITE_VIETMAP_TILEMAP_KEY.
      </div>
    )
  }

  return (
    <div className="relative h-full w-full">
      <div ref={containerRef} className="h-full w-full" />
      
      {/* Connection status indicator */}
      {state.connection === 'live' && (
        <div className="absolute left-2 top-2 flex items-center gap-1 rounded-full bg-green-600 px-2 py-1 text-xs font-medium text-white shadow">
          <span className="h-2 w-2 animate-pulse rounded-full bg-white" />
          Live
        </div>
      )}
      
      {state.connection === 'offline' && (
        <div className="absolute left-2 top-2 rounded-full bg-amber-600 px-2 py-1 text-xs font-medium text-white shadow">
          Offline
        </div>
      )}
    </div>
  )
}
