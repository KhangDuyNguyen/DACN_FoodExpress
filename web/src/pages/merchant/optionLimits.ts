export function optionLimitsError(required: boolean, min: number, max: number, available: number) {
  if (!Number.isInteger(max) || max < 1 || max > 20) return 'Chọn tối đa từ 1 đến 20 mục.'
  if (!Number.isInteger(min) || min < 0 || min > max) return 'Số lượng tối thiểu phải nằm trong giới hạn của nhóm.'
  if (!required && min !== 0) return 'Nhóm không bắt buộc có số lượng tối thiểu bằng 0.'
  if (required && available < Math.max(min, 1)) return 'Chưa đủ lựa chọn đang bán cho số lượng tối thiểu.'
  return null
}
