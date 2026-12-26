import { api } from './client'

// Khop voi AddressRequest / AddressResponse o backend (package user)
export interface Address {
  id: number
  label: string | null // ten goi nho: "Nha rieng", "Cong ty"...
  receiverName: string
  receiverPhone: string
  addressLine: string
  lat: number
  lng: number
  isDefault: boolean
}

export interface AddressBody {
  label?: string
  receiverName: string
  receiverPhone: string
  addressLine: string
  lat: number
  lng: number
  isDefault: boolean
}

// Dung chung 1 key cho trang so dia chi va trang thanh toan
export const addressesQueryKey = ['addresses']

export async function fetchMyAddresses(): Promise<Address[]> {
  const res = await api.get<Address[]>('/users/me/addresses')
  return res.data
}

export async function createAddress(body: AddressBody): Promise<Address> {
  const res = await api.post<Address>('/users/me/addresses', body)
  return res.data
}

export async function updateAddress(id: number, body: AddressBody): Promise<Address> {
  const res = await api.put<Address>(`/users/me/addresses/${id}`, body)
  return res.data
}

export async function setDefaultAddress(id: number): Promise<Address> {
  const res = await api.patch<Address>(`/users/me/addresses/${id}/default`)
  return res.data
}

export async function deleteAddress(id: number): Promise<void> {
  await api.delete(`/users/me/addresses/${id}`)
}

export async function reverseAddress(point: Pick<Address, 'lat' | 'lng'>, signal: AbortSignal) {
  const { data } = await api.post<{ addressLine?: string }>(
    '/users/me/addresses/reverse-geocode', point, { signal, timeout: 4000 },
  )
  return typeof data?.addressLine === 'string' ? data.addressLine.trim() : ''
}

export type Place = { refId: string; name: string; addressLine: string }
type Pin = Pick<Address, 'lat' | 'lng' | 'addressLine'>

export async function searchPlaces(text: string, focus: Pick<Pin, 'lat' | 'lng'> | null, signal: AbortSignal) {
  const response = await api.post<Place[]>('/users/me/addresses/places', { text, focus }, { signal, timeout: 5000 })
  return response.data
}

export async function resolvePlace(refId: string, signal: AbortSignal) {
  const { data } = await api.post<Pin>('/users/me/addresses/place', { refId }, { signal, timeout: 5000 })
  if (!data.addressLine?.trim() || !Number.isFinite(data.lat) || !Number.isFinite(data.lng) ||
      Math.abs(data.lat) > 90 || Math.abs(data.lng) > 180) throw new Error('Invalid place')
  return data
}
