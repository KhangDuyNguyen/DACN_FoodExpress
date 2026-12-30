import { useAuth } from '../auth/useAuth'
import { tabSession } from '../api/client'
import { useQuery } from '@tanstack/react-query'
import { fetchActiveDeliveryOrder } from '../api/activeDelivery'

/**
 * Hook to fetch and poll for active delivery orders.
 * Polls every 15 seconds while order is DELIVERING.
 * Returns null if no active delivery order exists.
 */
export function useActiveDeliveryOrder() {
  const { user, token } = useAuth()
  const current = user?.role === 'CUSTOMER' && !!token && tabSession.owns('Bearer ' + token)
  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ['active-delivery-order', user?.id],
    enabled: current,
    queryFn: ({ signal }) => fetchActiveDeliveryOrder(signal),
    // Poll every 15 seconds
    refetchInterval: 15_000,
    // Keep polling even when window is not focused (user may be browsing on mobile)
    refetchIntervalInBackground: true,
    // Retry on error (but not on 404 which means no active order)
    retry: (failureCount, error: any) => {
      // Don't retry if it's a 404 (no active delivery)
      if (error?.response?.status === 404) return false
      // Retry up to 2 times for other errors
      return failureCount < 2
    },
    // Don't cache - always fetch fresh data
    gcTime: 0,
  })

  return {
    order: current ? data : null,
    loading: isLoading,
    error,
    refetch,
  }
}
