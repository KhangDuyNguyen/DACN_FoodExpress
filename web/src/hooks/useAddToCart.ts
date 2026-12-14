import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocation, useNavigate } from 'react-router-dom'
import { addCartItem, addComboToCart, cartQueryKey, fetchCart, type AddCartItemBody, type AddComboBody } from '../api/cart'
import { getApiError } from '../api/apiError'
import { trackInteraction } from '../api/ai'
import { useAuth } from '../auth/useAuth'

type Line = Omit<AddCartItemBody, 'replaceCart'> | Omit<AddComboBody, 'replaceCart'>

export function useAddToCart(restaurantId: number, afterAdd?: () => void) {
  const { user } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const client = useQueryClient()
  const [error, setError] = useState<string | null>(null)
  const isCustomer = user?.role === 'CUSTOMER'
  const { data: cart } = useQuery({ queryKey: cartQueryKey, queryFn: fetchCart, enabled: isCustomer })
  const mutation = useMutation({
    mutationFn: ({ line, replaceCart }: { line: Line; replaceCart: boolean }) =>
      'comboId' in line ? addComboToCart({ ...line, replaceCart }) : addCartItem({ ...line, replaceCart }),
    onSuccess: async (updated, { line }) => {
      await client.cancelQueries({ queryKey: cartQueryKey })
      client.setQueryData(cartQueryKey, updated)
      setError(null)
      if ('menuItemId' in line) {
        void trackInteraction({ menuItemId: line.menuItemId, type: 'ADD_TO_CART', quantity: line.quantity })
        void client.invalidateQueries({ queryKey: ['ai-recommendations'] })
      }
      afterAdd?.()
    },
    onError: err => {
      setError(getApiError(err).message)
      void client.invalidateQueries({ queryKey: cartQueryKey })
    },
  })
  function submit(line: Line) {
    if (mutation.isPending) return
    if (!user) {
      navigate('/login?redirect=' + encodeURIComponent(location.pathname + location.search))
      return
    }
    if (!isCustomer) {
      setError('Chỉ tài khoản khách hàng mới đặt món được')
      return
    }
    const replaceCart = !!cart?.restaurantId && cart.itemCount > 0 && cart.restaurantId !== restaurantId
    if (replaceCart && !window.confirm(`Giỏ hàng đang có món của "${cart.restaurantName}". Xóa giỏ cũ để thêm món của quán này?`)) return
    mutation.mutate({ line, replaceCart })
  }
  return { cart, submit, busy: mutation.isPending, error }
}
