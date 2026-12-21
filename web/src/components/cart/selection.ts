import type { MenuItemDTO, OptionGroupDTO } from '../../api/restaurants'

export function minimum(group: OptionGroupDTO) {
  return !group.isRequired || !group.options.length ? 0 : Math.max(group.minSelect, 1)
}

export function toggleOption(group: OptionGroupDTO, chosen: number[], id: number) {
  const option = group.options.find(o => o.id === id)
  if (!option?.isAvailable) return chosen
  if (chosen.includes(id)) return chosen.filter(value => value !== id)
  const others = chosen.filter(value => !group.options.some(o => o.id === value))
  if (group.maxSelect === 1) return others.length < 20 ? [...others, id] : chosen
  return chosen.length < 20 && chosen.length - others.length < group.maxSelect ? [...chosen, id] : chosen
}

export function selection(item: MenuItemDTO, chosen: number[], quantity: number) {
  const selected = item.optionGroups.flatMap(g => g.options).filter(o => o.isAvailable && chosen.includes(o.id))
  const total = quantity * selected.reduce((sum, o) => sum + o.extraPrice, item.price)
  const invalid = item.optionGroups.find(g => {
    const count = g.options.filter(o => o.isAvailable && chosen.includes(o.id)).length
    return count < minimum(g) || count > g.maxSelect
  })
  const error = invalid ? 'Vui lòng chọn đúng số lượng cho ' + invalid.name :
    selected.length !== chosen.length ? 'Tùy chọn đã thay đổi. Vui lòng chọn lại.' :
    chosen.length > 20 ? 'Chỉ chọn tối đa 20 tùy chọn.' :
    !Number.isInteger(quantity) || quantity < 1 || quantity > 99 ? 'Số lượng từ 1 đến 99.' : null
  return { total, error }
}
