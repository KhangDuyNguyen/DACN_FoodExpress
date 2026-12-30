import axios from 'axios'
import { api } from './client'

export interface ActiveDeliveryOrder {
  orderId: number
  code: string
  status: string
  driver: {
    name: string
    phone: string
    vehicleType: 'MOTORBIKE' | 'BICYCLE' | 'CAR'
    licensePlate: string | null
  } | null
  deliveryAddress: string
  restaurantName: string
  eta: {
    minutes: number
    distanceKm: number
  } | null
}

/**
 * Fetch customer's active delivery order (status = DELIVERING).
 * Returns null if no active delivery order exists (404).
 */
export async function fetchActiveDeliveryOrder(signal?: AbortSignal): Promise<ActiveDeliveryOrder | null> {
  try {
    const response = await api.get<ActiveDeliveryOrder>('/customer/active-delivery-order', { signal })
    return response.data
  } catch (error) {
    // 404 means no active delivery - this is normal, return null
    if (axios.isAxiosError(error) && error.response?.status === 404) {
      return null
    }
    // Other errors (401, 500, etc.) should propagate
    throw error
  }
}
