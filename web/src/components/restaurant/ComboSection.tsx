import type { ComboDTO, MenuDTO } from '../../api/restaurants'
import { comboItemsText, comboNote, comboSaving } from './combo'

// Combo của quán trên trang chi tiết quán (tuần 8): ảnh, các món bên trong, giá và số tiền tiết kiệm
export default function ComboSection({
  combos,
  menu,
  adding,
  onAdd,
}: {
  combos: ComboDTO[]
  menu: MenuDTO
  adding: boolean
  onAdd: (combo: ComboDTO) => void
}) {
  if (combos.length === 0) return null
  return (
    <section id="combos" className="mt-4 scroll-mt-28" aria-label="Combo">
      <h3 className="text-base font-semibold text-gray-900">Combo</h3>
      <div className="mt-2 grid gap-3 sm:grid-cols-2">
        {combos.map((combo) => (
          <ComboCard key={combo.id} combo={combo} saving={comboSaving(combo, menu)} adding={adding} onAdd={() => onAdd(combo)} />
        ))}
      </div>
    </section>
  )
}

function ComboCard({ combo, saving, adding, onAdd }: { combo: ComboDTO; saving: number; adding: boolean; onAdd: () => void }) {
  const note = comboNote(combo)
  return (
    <div
      className={`flex gap-3 rounded-xl border p-3 ${
        combo.isAvailable ? 'border-orange-200 bg-orange-50/40' : 'border-gray-100 bg-gray-50 opacity-60'
      }`}
    >
      <div className="size-16 min-[360px]:size-20 flex-shrink-0 overflow-hidden rounded-lg bg-white">
        {combo.imageUrl ? (
          <img src={combo.imageUrl} alt={combo.name} className="h-full w-full object-cover" />
        ) : (
          <div className="flex h-full items-center justify-center text-3xl">🍱</div>
        )}
      </div>
      <div className="flex min-w-0 flex-1 flex-col justify-between">
        <div>
          <div className="flex items-start justify-between gap-2">
            <p className="text-balance font-medium text-gray-900">{combo.name}</p>
            {!combo.isAvailable && (
              <span className="flex-shrink-0 rounded bg-gray-200 px-1.5 py-0.5 text-xs text-gray-500">Tạm hết</span>
            )}
          </div>
          <p className="mt-0.5 text-xs text-gray-600">{comboItemsText(combo.items)}</p>
          {note && <p className="mt-0.5 line-clamp-2 text-xs text-gray-500">{note}</p>}
          {saving > 0 && (
            <span className="mt-1 inline-block rounded bg-green-100 px-1.5 py-0.5 text-xs font-medium text-green-700">
              Tiết kiệm {saving.toLocaleString('vi-VN')}đ
            </span>
          )}
        </div>
        <div className="mt-2 flex flex-wrap gap-1 items-center justify-between">
          <span className="font-semibold text-orange-600">{combo.price.toLocaleString('vi-VN')}đ</span>
          <button
            onClick={onAdd}
            disabled={!combo.isAvailable || adding}
            className="rounded-full bg-orange-500 px-3 py-1 text-sm font-medium text-white hover:bg-orange-600 disabled:cursor-not-allowed disabled:opacity-40"
          >
            + Thêm
          </button>
        </div>
      </div>
    </div>
  )
}
