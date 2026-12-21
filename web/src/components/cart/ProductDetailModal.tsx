import { useEffect, useRef, useState } from 'react'
import { CloseOutlined, MinusOutlined, PlusOutlined } from '@ant-design/icons'
import { useQuery } from '@tanstack/react-query'
import { fetchRestaurantById, fetchRestaurantMenu, type MenuItemDTO } from '../../api/restaurants'
import { useAddToCart } from '../../hooks/useAddToCart'
import OptionPicker from './OptionPicker'
import { selection } from './selection'

type Props = { restaurantId: number; itemId: number; onClose: () => void; onAdded: () => void }

export default function ProductDetailModal({ restaurantId, itemId, onClose, onAdded }: Props) {
  const dialog = useRef<HTMLDialogElement>(null)
  const { submit, busy, error } = useAddToCart(restaurantId, onAdded)
  const restaurant = useQuery({
    queryKey: ['restaurant', restaurantId], queryFn: () => fetchRestaurantById(restaurantId), staleTime: 15_000, retry: false,
  })
  const menu = useQuery({
    queryKey: ['menu', restaurantId], queryFn: () => fetchRestaurantMenu(restaurantId), staleTime: 15_000, retry: false,
  })
  const item = menu.data?.categories.flatMap(c => c.items).find(i => i.id === itemId)
  useEffect(() => {
    const node = dialog.current!
    const previous = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    node.showModal()
    return () => {
      node.close()
      document.body.style.overflow = previous
    }
  }, [])
  const info = restaurant.data
  return (
    <dialog ref={dialog} className="fe-product-dialog" aria-label="Chi tiết món"
      onCancel={event => { event.preventDefault(); if (!busy) onClose() }}
      onClick={event => { if (event.target === dialog.current && !busy) onClose() }}>
      <div className="relative">
        <button type="button" className="fe-close" disabled={busy} aria-label="Đóng" onClick={onClose}><CloseOutlined /></button>
        {restaurant.isError || menu.isError ? <div role="alert" className="p-8 pr-14">Không tải được thực đơn.
          <button className="ml-2 underline" onClick={() => { void restaurant.refetch(); void menu.refetch() }}>Thử lại</button>
        </div> : restaurant.isLoading || menu.isLoading ? <p role="status" className="p-8">Đang tải món…</p> :
          item && info && menu.data?.restaurantId === restaurantId ?
          <ProductForm item={item} name={info.name} busy={busy} error={error}
            unavailable={info.openStatus !== 'OPEN' ? (info.openStatus === 'TEMP_CLOSED' ? 'Tạm đóng cửa' : 'Quán đóng cửa') :
              !item.isAvailable ? 'Món đã hết' : null}
            onConfirm={(optionIds, quantity, note) => submit({ menuItemId: item.id, quantity, note, optionIds })} /> :
          <p role="alert" className="p-8 pr-14">Món này không còn trong thực đơn.</p>}
      </div>
    </dialog>
  )
}

function ProductForm({ item, name, busy, error, unavailable, onConfirm }: {
  item: MenuItemDTO; name: string; busy: boolean; error: string | null; unavailable: string | null
  onConfirm: (choices: number[], quantity: number, note: string) => void
}) {
  const [quantity, setQuantity] = useState(1)
  const [note, setNote] = useState('')
  const [chosen, setChosen] = useState<number[]>([])
  const summary = selection(item, chosen, quantity)
  return (
    <form onSubmit={event => {
      event.preventDefault()
      if (!busy && !summary.error && !unavailable) onConfirm(chosen, quantity, note.trim())
    }}>
      {item.imageUrl && <img src={item.imageUrl} alt="" className={'h-44 w-full object-cover ' + (unavailable ? 'opacity-50' : '')} />}
      <div className="p-5">
        <p className="mr-10 text-sm text-slate-600">{name}</p>
        <h2 className="mt-1 text-xl font-bold">{item.name}</h2>
        <p className="font-bold text-orange-700">{item.price.toLocaleString('vi-VN')}đ</p>
        <p className="mt-1 text-sm text-slate-600">{item.description}</p>
        <fieldset disabled={busy || !!unavailable}>
          <OptionPicker item={item} chosen={chosen} onChange={setChosen} />
          {chosen.length >= 20 && <p role="status">Đã chọn tối đa 20 tùy chọn.</p>}
          <label className="mt-4 block text-sm font-medium">Ghi chú cho quán
            <textarea rows={2} maxLength={255} value={note} onChange={e => setNote(e.target.value)}
              className="mt-2 block w-full rounded-xl border border-gray-300 p-3 font-normal" placeholder="Ví dụ: ít cay, không hành" />
          </label>
        </fieldset>
      </div>
      <footer className="sticky bottom-0 border-t border-gray-200 bg-white p-4">
        {(error || (!unavailable && summary.error)) && <p className="mb-2 text-sm text-orange-800" role="alert">{error || summary.error}</p>}
        <div className="flex flex-wrap items-center gap-3">
          <div className="flex items-center gap-3">
            <button type="button" className="fe-quantity" aria-label="Giảm số lượng" disabled={busy || quantity <= 1} onClick={() => setQuantity(quantity - 1)}><MinusOutlined /></button>
            <output aria-label="Số lượng">{quantity}</output>
            <button type="button" className="fe-quantity" aria-label="Tăng số lượng" disabled={busy || quantity >= 99} onClick={() => setQuantity(quantity + 1)}><PlusOutlined /></button>
          </div>
          <button className="fe-primary flex-1 basis-44" disabled={busy || !!summary.error || !!unavailable}>
            {unavailable || (busy ? 'Đang thêm…' : 'Thêm vào giỏ · ' + summary.total.toLocaleString('vi-VN') + 'đ')}
          </button>
        </div>
      </footer>
    </form>
  )
}
