import { useMemo, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { createCombo, deleteCombo, fetchItems, fetchMerchantCombos, updateCombo } from '../../api/merchant'
import type { ComboRequest, MenuItemRow } from '../../api/merchant'
import type { ComboDTO } from '../../api/restaurants'
import { getApiError } from '../../api/apiError'
import { comboItemsText } from '../../components/restaurant/combo'
import {
  MAX_ITEM_QUANTITY,
  comboFormFromDTO,
  emptyComboForm,
  partsSingleTotal,
  setPartQuantity,
  toComboRequest,
  validateComboForm,
  type ComboFormState,
} from './comboForm'

const vnd = (n: number) => `${n.toLocaleString('vi-VN')}đ`
const isOn = (v: boolean | number) => v === true || v === 1

// ── Quản lý combo (tuần 8): nhiều món của quán bán chung 1 giá ─────────────────

export default function CombosSection({ rid }: { rid: number }) {
  const qc = useQueryClient()
  // null: đang đóng form; 'new': thêm combo; ComboDTO: sửa combo đó
  const [editing, setEditing] = useState<ComboDTO | 'new' | null>(null)

  const { data: combos = [], isLoading } = useQuery({
    queryKey: ['merchantCombos', rid],
    queryFn: () => fetchMerchantCombos(rid),
  })
  const { data: items = [] } = useQuery({ queryKey: ['merchantItems', rid], queryFn: () => fetchItems(rid) })

  const refresh = () => {
    void qc.invalidateQueries({ queryKey: ['merchantCombos', rid] })
    void qc.invalidateQueries({ queryKey: ['menu', rid] })
  }
  const saveMut = useMutation({
    mutationFn: ({ id, data }: { id: number | null; data: ComboRequest }) =>
      id === null ? createCombo(rid, data) : updateCombo(rid, id, data),
    onSuccess: () => {
      refresh()
      setEditing(null)
    },
  })
  // Bật/tắt nhanh từ danh sách: gửi lại đúng combo đó, chỉ đổi isAvailable
  const toggleMut = useMutation({
    mutationFn: (combo: ComboDTO) =>
      updateCombo(rid, combo.id, { ...toComboRequest(comboFormFromDTO(combo)), isAvailable: !combo.enabled }),
    onSuccess: refresh,
  })
  const deleteMut = useMutation({ mutationFn: (id: number) => deleteCombo(rid, id), onSuccess: refresh })
  const listError = toggleMut.error ?? deleteMut.error

  return (
    <section>
      <div className="mb-3 flex items-center justify-between">
        <div>
          <h2 className="text-lg font-semibold text-gray-800">Combo</h2>
          <p className="text-xs text-gray-500">Gộp nhiều món thành 1 phần với giá ưu đãi; khách thấy ở đầu thực đơn.</p>
        </div>
        <button
          onClick={() => {
            saveMut.reset()
            setEditing('new')
          }}
          disabled={items.length === 0}
          title={items.length === 0 ? 'Thêm món ăn trước khi tạo combo' : undefined}
          className="rounded-lg bg-orange-500 px-4 py-1.5 text-sm font-medium text-white hover:bg-orange-600 disabled:opacity-50"
        >
          + Thêm combo
        </button>
      </div>

      {editing !== null && (
        <ComboForm
          // Đổi combo đang sửa thì tạo lại form với dữ liệu combo mới
          key={editing === 'new' ? 'new' : editing.id}
          initial={editing === 'new' ? null : editing}
          menuItems={items}
          saving={saveMut.isPending}
          error={saveMut.error ? getApiError(saveMut.error).message : null}
          onSubmit={(data) => saveMut.mutate({ id: editing === 'new' ? null : editing.id, data })}
          onCancel={() => setEditing(null)}
        />
      )}

      {listError && <p className="mb-2 rounded bg-red-50 p-2 text-sm text-red-700">{getApiError(listError).message}</p>}

      {isLoading ? (
        <div className="space-y-2">
          {[...Array(2)].map((_, i) => <div key={i} className="h-16 animate-pulse rounded-lg bg-gray-200" />)}
        </div>
      ) : combos.length === 0 ? (
        <p className="text-sm text-gray-400">Chưa có combo nào</p>
      ) : (
        <div className="overflow-x-auto rounded-xl border border-gray-200 bg-white">
          <table className="w-full text-sm">
            <thead className="bg-gray-50 text-left text-xs text-gray-500">
              <tr>
                <th className="px-4 py-3">Combo</th>
                <th className="px-4 py-3 text-right">Giá</th>
                <th className="px-4 py-3 text-center">Đang bán</th>
                <th className="px-4 py-3 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {combos.map((combo) => (
                <tr key={combo.id} className="hover:bg-gray-50">
                  <td className="px-4 py-3">
                    <div className="flex items-center gap-3">
                      {combo.imageUrl && <img src={combo.imageUrl} alt="" className="h-10 w-10 rounded-lg object-cover" />}
                      <div>
                        <p className="font-medium text-gray-800">{combo.name}</p>
                        <p className="text-xs text-gray-500">{comboItemsText(combo.items)}</p>
                        {combo.enabled && !combo.isAvailable && (
                          <p className="text-xs font-medium text-amber-600">Có món trong combo đang hết, khách chưa đặt được</p>
                        )}
                      </div>
                    </div>
                  </td>
                  <td className="px-4 py-3 text-right font-semibold text-orange-600">{vnd(combo.price)}</td>
                  <td className="px-4 py-3 text-center">
                    <button
                      onClick={() => toggleMut.mutate(combo)}
                      disabled={toggleMut.isPending}
                      aria-label={combo.enabled ? `Tắt combo ${combo.name}` : `Bật combo ${combo.name}`}
                      className={`relative inline-flex h-6 w-11 rounded-full transition-colors ${combo.enabled ? 'bg-green-500' : 'bg-gray-300'}`}
                    >
                      <span
                        className={`inline-block h-4 w-4 translate-y-1 rounded-full bg-white shadow transition-transform ${combo.enabled ? 'translate-x-6' : 'translate-x-1'}`}
                      />
                    </button>
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-right">
                    <button
                      onClick={() => {
                        saveMut.reset()
                        setEditing(combo)
                      }}
                      className="mr-2 text-blue-600 hover:underline"
                    >
                      Sửa
                    </button>
                    <button
                      onClick={() =>
                        confirm(`Xóa combo "${combo.name}"? Đơn đã đặt vẫn giữ tên và các món của combo.`) &&
                        deleteMut.mutate(combo.id)
                      }
                      className="text-red-500 hover:underline"
                    >
                      Xóa
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

// ── Form thêm/sửa combo ────────────────────────────────────────────────────────

function ComboForm({
  initial,
  menuItems,
  saving,
  error,
  onSubmit,
  onCancel,
}: {
  initial: ComboDTO | null
  menuItems: MenuItemRow[]
  saving: boolean
  error: string | null
  onSubmit: (data: ComboRequest) => void
  onCancel: () => void
}) {
  const [form, setForm] = useState<ComboFormState>(() => (initial ? comboFormFromDTO(initial) : emptyComboForm()))
  const [showErrors, setShowErrors] = useState(false)
  const set = <K extends keyof ComboFormState>(key: K, value: ComboFormState[K]) => setForm((f) => ({ ...f, [key]: value }))

  const priceOf = useMemo(() => {
    const prices = new Map(menuItems.map((i) => [i.id, i.price]))
    return (id: number) => prices.get(id)
  }, [menuItems])
  const quantityOf = (id: number) => form.items.find((p) => p.menuItemId === id)?.quantity ?? 0
  const singleTotal = partsSingleTotal(form.items, priceOf)
  const problem = validateComboForm(form)
  const chosenText = form.items
    .map((p) => `${p.quantity}x ${menuItems.find((i) => i.id === p.menuItemId)?.name ?? `Món #${p.menuItemId}`}`)
    .join(', ')

  function submit() {
    if (problem) {
      setShowErrors(true)
      return
    }
    onSubmit(toComboRequest(form))
  }

  const input = 'w-full rounded-lg border border-gray-300 px-3 py-2 text-sm outline-none focus:border-orange-400'
  return (
    <div className="mb-4 rounded-xl border border-orange-200 bg-orange-50 p-5">
      <p className="mb-4 font-semibold text-gray-700">{initial ? 'Sửa combo' : 'Thêm combo mới'}</p>
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
        <div>
          <label htmlFor="combo-name" className="mb-1 block text-xs font-medium text-gray-600">Tên combo *</label>
          <input id="combo-name" value={form.name} maxLength={150} onChange={(e) => set('name', e.target.value)} className={input} />
        </div>
        <div>
          <label htmlFor="combo-price" className="mb-1 block text-xs font-medium text-gray-600">Giá combo (₫) *</label>
          <input
            id="combo-price"
            type="number"
            min={0}
            step={1000}
            value={form.price || ''}
            onChange={(e) => set('price', Number(e.target.value))}
            className={input}
          />
        </div>
        <div>
          <label htmlFor="combo-image" className="mb-1 block text-xs font-medium text-gray-600">URL ảnh</label>
          <input
            id="combo-image"
            value={form.imageUrl}
            maxLength={500}
            placeholder="https://..."
            onChange={(e) => set('imageUrl', e.target.value)}
            className={input}
          />
        </div>
        <div className="flex items-center gap-3">
          <span className="text-sm text-gray-600">Đang bán:</span>
          <button
            type="button"
            aria-label="Bật/tắt bán combo"
            onClick={() => set('isAvailable', !form.isAvailable)}
            className={`relative inline-flex h-6 w-11 rounded-full transition-colors ${form.isAvailable ? 'bg-green-500' : 'bg-gray-300'}`}
          >
            <span
              className={`inline-block h-4 w-4 translate-y-1 rounded-full bg-white shadow transition-transform ${form.isAvailable ? 'translate-x-6' : 'translate-x-1'}`}
            />
          </button>
        </div>
        <div className="sm:col-span-2">
          <label htmlFor="combo-description" className="mb-1 block text-xs font-medium text-gray-600">Mô tả</label>
          <textarea
            id="combo-description"
            rows={2}
            maxLength={2000}
            value={form.description}
            onChange={(e) => set('description', e.target.value)}
            className={input}
          />
        </div>
      </div>

      <p className="mb-2 mt-4 text-xs font-medium text-gray-600">Món trong combo * (chọn số phần cho từng món)</p>
      <div className="max-h-72 divide-y divide-gray-100 overflow-y-auto rounded-lg border border-gray-200 bg-white">
        {menuItems.map((item) => {
          const quantity = quantityOf(item.id)
          return (
            <div key={item.id} className={`flex items-center justify-between gap-3 px-3 py-2 text-sm ${quantity > 0 ? 'bg-orange-50' : ''}`}>
              <div className="min-w-0">
                <p className="truncate font-medium text-gray-800">
                  {item.name}
                  {!isOn(item.is_available) && <span className="ml-1 text-xs font-normal text-gray-400">(đang hết)</span>}
                </p>
                <p className="text-xs text-gray-500">{item.category_name} · {vnd(item.price)}</p>
              </div>
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  aria-label={`Bớt ${item.name}`}
                  onClick={() => set('items', setPartQuantity(form.items, item.id, quantity - 1))}
                  disabled={quantity === 0}
                  className="h-7 w-7 rounded border hover:bg-gray-100 disabled:opacity-40"
                >
                  −
                </button>
                <span className="w-6 text-center">{quantity}</span>
                <button
                  type="button"
                  aria-label={`Thêm ${item.name}`}
                  onClick={() => set('items', setPartQuantity(form.items, item.id, quantity + 1))}
                  disabled={quantity >= MAX_ITEM_QUANTITY}
                  className="h-7 w-7 rounded border hover:bg-gray-100 disabled:opacity-40"
                >
                  +
                </button>
              </div>
            </div>
          )
        })}
      </div>

      {form.items.length > 0 && (
        <p className="mt-2 text-sm text-gray-700">
          Đã chọn: {chosenText}
          <span className="block text-xs text-gray-500">
            Giá gọi lẻ {vnd(singleTotal)}
            {form.price > 0 && form.price < singleTotal && ` · khách tiết kiệm ${vnd(singleTotal - form.price)}`}
            {form.price > singleTotal && ' · giá combo đang cao hơn gọi lẻ'}
          </span>
        </p>
      )}

      {showErrors && problem && <p className="mt-3 text-sm text-red-600">{problem}</p>}
      {error && <p className="mt-3 rounded bg-red-50 p-2 text-sm text-red-700">{error}</p>}

      <div className="mt-4 flex gap-3">
        <button
          onClick={submit}
          disabled={saving}
          className="rounded-lg bg-orange-500 px-5 py-2 text-sm font-medium text-white hover:bg-orange-600 disabled:opacity-50"
        >
          {saving ? 'Đang lưu...' : 'Lưu combo'}
        </button>
        <button onClick={onCancel} className="rounded-lg border border-gray-300 px-5 py-2 text-sm text-gray-600 hover:bg-gray-50">
          Hủy
        </button>
      </div>
    </div>
  )
}
