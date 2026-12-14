import type { MenuItemDTO, OptionGroupDTO } from '../../api/restaurants'
import { minimum as minOf, toggleOption } from './selection'

function vnd(amount: number) {
  return `${amount.toLocaleString('vi-VN')}đ`
}

function hintOf(group: OptionGroupDTO): string {
  const min = minOf(group)
  if (min === group.maxSelect) return `Chọn ${min}`
  if (min === 0) return `Chọn tối đa ${group.maxSelect}`
  return `Chọn từ ${min} đến ${group.maxSelect}`
}

export default function OptionPicker({ item, chosen, onChange }: {
  item: MenuItemDTO
  chosen: number[]
  onChange: (chosen: number[]) => void
}) {
  const countIn = (group: OptionGroupDTO) => group.options.filter((o) => chosen.includes(o.id)).length
  return (
    <div className="mt-4 space-y-4">
      {item.optionGroups.map((group) => {
        const full = countIn(group) >= group.maxSelect
        // Bắt buộc chọn đúng 1 thì dùng nút tròn (radio), còn lại dùng ô vuông (checkbox)
        const asRadio = group.maxSelect === 1 && minOf(group) === 1
        return (
          <fieldset key={group.id}>
            <legend className="text-sm font-medium text-gray-800">
              {group.name}
              {minOf(group) > 0 && <span className="ml-1 text-red-500">*</span>}
              <span className="ml-2 text-xs font-normal text-gray-500">{hintOf(group)}</span>
            </legend>
            <div className="mt-2 space-y-1">
              {group.options.map((option) => {
                const checked = chosen.includes(option.id)
                // Hết thì không chọn được; nhóm chọn nhiều đã đủ tối đa thì khóa các ô chưa chọn
                const disabled = !option.isAvailable || (!checked && ((full && group.maxSelect > 1) || (chosen.length >= 20 && !(full && group.maxSelect === 1))))
                return (
                  <label
                    key={option.id}
                    className={`flex items-center gap-2 rounded-lg border px-3 py-2 text-sm ${
                      checked ? 'border-orange-500 bg-orange-50' : 'border-gray-200'
                    } ${disabled ? 'cursor-not-allowed text-gray-400' : 'cursor-pointer hover:border-orange-400'}`}
                  >
                    <input
                      type={asRadio ? 'radio' : 'checkbox'}
                      name={`option-group-${group.id}`}
                      checked={checked}
                      disabled={disabled}
                      onChange={() => onChange(toggleOption(group, chosen, option.id))}
                      className="accent-orange-600"
                    />
                    <span className="flex-1">
                      {option.name}
                      {!option.isAvailable && ' (hết)'}
                    </span>
                    {option.extraPrice > 0 && <span>+{vnd(option.extraPrice)}</span>}
                  </label>
                )
              })}
            </div>
          </fieldset>
        )
      })}
    </div>
  )
}
